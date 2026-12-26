using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;

public class IfcExportResult {
    public string filePath, schema = "IFC4";
    public int entityCount, storeyCount, wallCount, slabCount, doorCount, windowCount, furnishingCount;
    public long fileSizeBytes;
}

public class IfcInspection {
    public string filePath, fileName, schema = "DESCONHECIDO", application = "", projectName = "";
    public int totalEntities, storeys, walls, slabs, doors, windows, openings, spaces, furnishings;
    public long fileSizeBytes;
}

public static class IfcEngine {
    const string B64 = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz_$";

    static string Fmt(double v) {
        double clean = Math.Abs(v) < 1e-9 ? 0.0 : v;
        return clean.ToString("0.0000", CultureInfo.InvariantCulture);
    }

    static string Fmt2(double v) {
        return v.ToString("0.00", CultureInfo.InvariantCulture);
    }

    static string Esc(string raw) {
        if (string.IsNullOrEmpty(raw)) return "";
        string norm = raw.Replace("\r", " ").Replace("\n", " ").Replace("'", "''");
        var sb = new StringBuilder(norm.Length);
        foreach (char ch in norm) {
            int code = (int)ch;
            if (code >= 32 && code <= 126) sb.Append(ch);
            else if (code >= 160 && code <= 255) sb.Append("\\S\\").Append((char)(code - 128));
            else sb.Append("\\X2\\").Append(code.ToString("X4", CultureInfo.InvariantCulture)).Append("\\X0\\");
        }
        return sb.ToString();
    }

    public static string GenerateIfcGuid(string seed) {
        byte[] hash;
        using (MD5 md5 = MD5.Create()) {
            hash = md5.ComputeHash(Encoding.UTF8.GetBytes(seed ?? ""));
        }
        char[] chars = new char[22];
        int num = hash[0];
        chars[0] = B64[(num >> 6) & 0x03];
        chars[1] = B64[num & 0x3F];
        int ci = 2, bi = 1;
        while (bi < 16) {
            int triplet = (hash[bi] << 16) | (hash[bi + 1] << 8) | hash[bi + 2];
            chars[ci++] = B64[(triplet >> 18) & 0x3F];
            chars[ci++] = B64[(triplet >> 12) & 0x3F];
            chars[ci++] = B64[(triplet >> 6) & 0x3F];
            chars[ci++] = B64[triplet & 0x3F];
            bi += 3;
        }
        return new string(chars);
    }

    class StepBuilder {
        int nextId = 1;
        public StringBuilder Lines = new StringBuilder(16384);
        public int Count { get { return nextId - 1; } }
        public int Add(string entity) {
            int id = nextId++;
            Lines.Append('#').Append(id).Append('=').Append(entity).Append(";\n");
            return id;
        }
    }

    static string RefList(IEnumerable<int> ids) {
        return string.Join(",", ids.Select(i => "#" + i).ToArray());
    }

    public static string BuildIfcContent(Plan plan, DesktopSettings cfg, string fileName, out IfcExportResult summary) {
        var sb = new StepBuilder();
        string schema = string.Equals(cfg.defaultIfcSchema, "IFC2X3", StringComparison.OrdinalIgnoreCase) ? "IFC2X3" : "IFC4";
        string nowIso = DateTime.UtcNow.ToString("yyyy-MM-dd'T'HH:mm:ss", CultureInfo.InvariantCulture);
        long epoch = JsonUtil.EpochMs() / 1000L;
        string author = cfg.AuthorDisplay();
        string orgName = cfg.OrganizationDisplay();
        TakeoffResult takeoff = Takeoff.Calculate(plan, cfg.defaultBdiPercent);

        int person = sb.Add("IFCPERSON('KH','" + Esc(author) + "',$,$,$,$,$,$)");
        int org = sb.Add("IFCORGANIZATION('KH-ENG','" + Esc(orgName) + "','Engenharia Civil e BIM',$,$)");
        int personAndOrg = sb.Add("IFCPERSONANDORGANIZATION(#" + person + ",#" + org + ",$)");
        int app = sb.Add("IFCAPPLICATION(#" + org + ",'2.6.0','KH Engenharia BIM Desktop','KHBuilder-IFC4')");
        int ownerHistory = sb.Add("IFCOWNERHISTORY(#" + personAndOrg + ",#" + app + ",$,.ADDED.," + epoch + ",#" + personAndOrg + ",#" + app + "," + epoch + ")");

        int origin = sb.Add("IFCCARTESIANPOINT((0.,0.,0.))");
        int dirZ = sb.Add("IFCDIRECTION((0.,0.,1.))");
        int dirX = sb.Add("IFCDIRECTION((1.,0.,0.))");
        double northRad = plan.compassAngleDeg * Math.PI / 180.0;
        int trueNorth = sb.Add("IFCDIRECTION((" + Fmt(Math.Sin(northRad)) + "," + Fmt(Math.Cos(northRad)) + "))");

        int worldPlacement = sb.Add("IFCAXIS2PLACEMENT3D(#" + origin + ",#" + dirZ + ",#" + dirX + ")");
        int modelContext = sb.Add("IFCGEOMETRICREPRESENTATIONCONTEXT($,'Model',3,1.E-05,#" + worldPlacement + ",#" + trueNorth + ")");
        int bodySubCtx = sb.Add("IFCGEOMETRICREPRESENTATIONSUBCONTEXT('Body','Model',*,*,*,*,#" + modelContext + ",$,.MODEL_VIEW.,$)");

        int unitLen = sb.Add("IFCSIUNIT(*,.LENGTHUNIT.,$,.METRE.)");
        int unitArea = sb.Add("IFCSIUNIT(*,.AREAUNIT.,$,.SQUARE_METRE.)");
        int unitVol = sb.Add("IFCSIUNIT(*,.VOLUMEUNIT.,$,.CUBIC_METRE.)");
        int unitAngle = sb.Add("IFCSIUNIT(*,.PLANEANGLEUNIT.,$,.RADIAN.)");
        int unitMass = sb.Add("IFCSIUNIT(*,.MASSUNIT.,.KILO.,.GRAM.)");
        int unitTime = sb.Add("IFCSIUNIT(*,.TIMEUNIT.,$,.SECOND.)");
        int unitAssign = sb.Add("IFCUNITASSIGNMENT((#" + unitLen + ",#" + unitArea + ",#" + unitVol + ",#" + unitAngle + ",#" + unitMass + ",#" + unitTime + "))");

        string projDesc = string.IsNullOrWhiteSpace(plan.notes) ? "Modelo BIM exportado pelo KH Engenharia Desktop" : plan.notes;
        int projectId = sb.Add("IFCPROJECT('" + GenerateIfcGuid("proj_" + plan.id) + "',#" + ownerHistory + ",'" + Esc(plan.name) + "','" + Esc(projDesc) + "',$,$,$,(#" + modelContext + "),#" + unitAssign + ")");
        int sitePlacement = sb.Add("IFCLOCALPLACEMENT($,#" + worldPlacement + ")");
        int siteId = sb.Add("IFCSITE('" + GenerateIfcGuid("site_" + plan.id) + "',#" + ownerHistory + ",'Terreno KH','" + Esc(cfg.cityState) + "',$,#" + sitePlacement + ",$,$,.ELEMENT.,$,$,$,$,$)");
        int bldgPlacement = sb.Add("IFCLOCALPLACEMENT(#" + sitePlacement + ",#" + worldPlacement + ")");
        string bldgDesc = "Cliente: " + (string.IsNullOrWhiteSpace(plan.clientName) ? "Nao informado" : plan.clientName) +
            " | " + Fmt2(plan.widthM) + " x " + Fmt2(plan.depthM) + " m (" + Fmt2(plan.Area()) + " m2)";
        int bldgId = sb.Add("IFCBUILDING('" + GenerateIfcGuid("bldg_" + plan.id) + "',#" + ownerHistory + ",'" + Esc(plan.name) + "','" + Esc(bldgDesc) + "',$,#" + bldgPlacement + ",$,$,.ELEMENT.,$,$,$)");

        sb.Add("IFCRELAGGREGATES('" + GenerateIfcGuid("rel_proj_site_" + plan.id) + "',#" + ownerHistory + ",$,$,#" + projectId + ",(#" + siteId + "))");
        sb.Add("IFCRELAGGREGATES('" + GenerateIfcGuid("rel_site_bldg_" + plan.id) + "',#" + ownerHistory + ",$,$,#" + siteId + ",(#" + bldgId + "))");

        int matFloor = sb.Add("IFCMATERIAL('Piso - " + Esc(Styles.FloorByCode(plan.floorStyle).labelPt) + "',$,'Revestimento de Piso')");
        int matWall = sb.Add("IFCMATERIAL('Parede - " + Esc(Styles.WallByCode(plan.wallStyle).labelPt) + "',$,'Alvenaria e Pintura')");
        int matDoor = sb.Add("IFCMATERIAL('Madeira / Esquadria Porta',$,'Esquadria')");
        int matGlass = sb.Add("IFCMATERIAL('Vidro / Aluminio Janela',$,'Esquadria')");
        int matFurn = sb.Add("IFCMATERIAL('Mobiliario KHBuilder',$,'Mobiliario')");

        Func<double, double, double, int> addBox = delegate(double w, double d, double h) {
            int pt2d = sb.Add("IFCCARTESIANPOINT((0.,0.))");
            int dir2d = sb.Add("IFCDIRECTION((1.,0.))");
            int profPlace = sb.Add("IFCAXIS2PLACEMENT2D(#" + pt2d + ",#" + dir2d + ")");
            int profile = sb.Add("IFCRECTANGLEPROFILEDEF(.AREA.,$,#" + profPlace + "," + Fmt(w) + "," + Fmt(d) + ")");
            int solid = sb.Add("IFCEXTRUDEDAREASOLID(#" + profile + ",#" + worldPlacement + ",#" + dirZ + "," + Fmt(h) + ")");
            int rep = sb.Add("IFCSHAPEREPRESENTATION(#" + bodySubCtx + ",'Body','SweptSolid',(#" + solid + "))");
            return sb.Add("IFCPRODUCTDEFINITIONSHAPE($,$,(#" + rep + "))");
        };

        Func<double, int> floorShape = delegate(double h) {
            if (plan.outline.Count < 3) return addBox(Math.Max(1.0, plan.widthM), Math.Max(1.0, plan.depthM), h);
            var verts = new List<int>();
            foreach (XY p in plan.outline) {
                verts.Add(sb.Add("IFCCARTESIANPOINT((" + Fmt(p.x) + "," + Fmt(-p.z) + "))"));
            }
            verts.Add(verts[0]);
            int path = sb.Add("IFCPOLYLINE((" + RefList(verts) + "))");
            int profile = sb.Add("IFCARBITRARYCLOSEDPROFILEDEF(.AREA.,$,#" + path + ")");
            int solid = sb.Add("IFCEXTRUDEDAREASOLID(#" + profile + ",#" + worldPlacement + ",#" + dirZ + "," + Fmt(h) + ")");
            int rep = sb.Add("IFCSHAPEREPRESENTATION(#" + bodySubCtx + ",'Body','SweptSolid',(#" + solid + "))");
            return sb.Add("IFCPRODUCTDEFINITIONSHAPE($,$,(#" + rep + "))");
        };

        Func<int, double, double, double, double, int> addPlace = delegate(int parent, double x, double y, double z, double rad) {
            int pt = sb.Add("IFCCARTESIANPOINT((" + Fmt(x) + "," + Fmt(y) + "," + Fmt(z) + "))");
            int refDir = sb.Add("IFCDIRECTION((" + Fmt(Math.Cos(rad)) + "," + Fmt(Math.Sin(rad)) + ",0.))");
            int axis = sb.Add("IFCAXIS2PLACEMENT3D(#" + pt + ",#" + dirZ + ",#" + refDir + ")");
            return sb.Add("IFCLOCALPLACEMENT(#" + parent + ",#" + axis + ")");
        };

        Action<int, string, string, List<string>> addQto = delegate(int target, string seed, string qtoName, List<string> qLines) {
            var qIds = new List<int>();
            foreach (string ql in qLines) qIds.Add(sb.Add(ql));
            int qtoId = sb.Add("IFCELEMENTQUANTITY('" + GenerateIfcGuid("qto_" + seed) + "',#" + ownerHistory + ",'" + Esc(qtoName) + "',$,'KH Engenharia',(" + RefList(qIds) + "))");
            sb.Add("IFCRELDEFINESBYPROPERTIES('" + GenerateIfcGuid("rel_qto_" + seed) + "',#" + ownerHistory + ",$,$,(#" + target + "),#" + qtoId + ")");
        };

        Action<int, string, string, List<KeyValuePair<string, string>>> addPset = delegate(int target, string seed, string psetName, List<KeyValuePair<string, string>> props) {
            var pIds = new List<int>();
            foreach (var kv in props) {
                pIds.Add(sb.Add("IFCPROPERTYSINGLEVALUE('" + Esc(kv.Key) + "',$, " + kv.Value + ",$)"));
            }
            int psetId = sb.Add("IFCPROPERTYSET('" + GenerateIfcGuid("pset_" + seed) + "',#" + ownerHistory + ",'" + Esc(psetName) + "',$,(" + RefList(pIds) + "))");
            sb.Add("IFCRELDEFINESBYPROPERTIES('" + GenerateIfcGuid("rel_pset_" + seed) + "',#" + ownerHistory + ",$,$,(#" + target + "),#" + psetId + ")");
        };

        addPset(bldgId, "bldg_kh_" + plan.id, "Pset_KH_Engenharia_Resumo", new List<KeyValuePair<string, string>> {
            new KeyValuePair<string, string>("ResponsavelTecnico", "IFCTEXT('" + Esc(author) + "')"),
            new KeyValuePair<string, string>("Empresa", "IFCTEXT('" + Esc(orgName) + "')"),
            new KeyValuePair<string, string>("Cliente", "IFCTEXT('" + Esc(string.IsNullOrWhiteSpace(plan.clientName) ? "Nao informado" : plan.clientName) + "')"),
            new KeyValuePair<string, string>("AreaPisoTotal_m2", "IFCAREAMEASURE(" + Fmt(takeoff.floorAreaSqM) + ")"),
            new KeyValuePair<string, string>("AreaPisoComPerda_m2", "IFCAREAMEASURE(" + Fmt(takeoff.floorAreaWithWasteSqM) + ")"),
            new KeyValuePair<string, string>("AreaParedesLiquida_m2", "IFCAREAMEASURE(" + Fmt(takeoff.netWallAreaSqM) + ")"),
            new KeyValuePair<string, string>("TintaNecessaria_L", "IFCREAL(" + Fmt2(takeoff.paintLitersNeeded) + ")"),
            new KeyValuePair<string, string>("Galoes3_6L", "IFCINTEGER(" + takeoff.paintCans36L + ")"),
            new KeyValuePair<string, string>("OrcamentoEstimado_BRL", "IFCREAL(" + Fmt2(takeoff.grandTotal) + ")"),
            new KeyValuePair<string, string>("NorteMagnetico_Deg", "IFCREAL(" + Fmt2(plan.compassAngleDeg) + ")")
        });

        var storeyIds = new List<int>();
        var wallIds = new List<int>();
        var slabIds = new List<int>();
        var doorIds = new List<int>();
        var winIds = new List<int>();
        var furnIds = new List<int>();

        for (int li = 0; li < plan.levels.Count; li++) {
            Level lvl = plan.levels[li];
            int stPlace = addPlace(bldgPlacement, 0.0, 0.0, lvl.elevationM, 0.0);
            int stId = sb.Add("IFCBUILDINGSTOREY('" + GenerateIfcGuid("lvl_" + plan.id + "_" + lvl.id) + "',#" + ownerHistory + ",'" + Esc(lvl.name) + "','Pavimento " + (li + 1) + "',$,#" + stPlace + ",$,$,.ELEMENT.," + Fmt(lvl.elevationM) + ")");
            storeyIds.Add(stId);

            var contained = new List<int>();
            int spPlace = addPlace(stPlace, 0.0, 0.0, 0.0, 0.0);
            int spShape = floorShape(Math.Max(1.0, lvl.heightM));
            int spId = sb.Add("IFCSPACE('" + GenerateIfcGuid("space_" + plan.id + "_" + lvl.id) + "',#" + ownerHistory + ",'" + Esc(plan.name + " - " + lvl.name) + "','Ambiente interno',$,#" + spPlace + ",#" + spShape + ",$,.ELEMENT.,.INTERNAL.," + Fmt(lvl.elevationM) + ")");
            sb.Add("IFCRELAGGREGATES('" + GenerateIfcGuid("rel_st_sp_" + lvl.id) + "',#" + ownerHistory + ",$,$,#" + stId + ",(#" + spId + "))");
            addQto(spId, "sp_" + lvl.id, "Qto_SpaceBaseQuantities", new List<string> {
                "IFCQUANTITYLENGTH('Height',$,$," + Fmt(lvl.heightM) + ",$)",
                "IFCQUANTITYLENGTH('GrossPerimeter',$,$," + Fmt(plan.Perimeter()) + ",$)",
                "IFCQUANTITYAREA('GrossFloorArea',$,$," + Fmt(plan.Area()) + ",$)",
                "IFCQUANTITYAREA('NetFloorArea',$,$," + Fmt(plan.Area()) + ",$)"
            });

            double slabT = 0.15;
            int slabPlace = addPlace(stPlace, 0.0, 0.0, -slabT, 0.0);
            int slabShape = floorShape(slabT);
            int slabId = sb.Add("IFCSLAB('" + GenerateIfcGuid("slab_" + plan.id + "_" + lvl.id) + "',#" + ownerHistory + ",'Laje/Piso - " + Esc(lvl.name) + "','Acabamento: " + Esc(Styles.FloorByCode(plan.floorStyle).labelPt) + "',$,#" + slabPlace + ",#" + slabShape + ",$,.FLOOR.)");
            contained.Add(slabId);
            slabIds.Add(slabId);
            addQto(slabId, "slab_" + lvl.id, "Qto_SlabBaseQuantities", new List<string> {
                "IFCQUANTITYLENGTH('Depth',$,$," + Fmt(slabT) + ",$)",
                "IFCQUANTITYAREA('GrossArea',$,$," + Fmt(plan.Area()) + ",$)",
                "IFCQUANTITYVOLUME('GrossVolume',$,$," + Fmt(plan.Area() * slabT) + ",$)"
            });

            for (int wi = 0; wi < lvl.walls.Count; wi++) {
                Wall w = lvl.walls[wi];
                double len = Math.Max(0.05, w.Length());
                double thick = Math.Max(0.05, w.thickness);
                double h = Math.Max(0.2, w.height);
                double cx = (w.x1 + w.x2) * 0.5;
                double cy = -(w.z1 + w.z2) * 0.5;
                double angleIfc = Math.Atan2(-(w.z2 - w.z1), w.x2 - w.x1);

                int wPlace = addPlace(stPlace, cx, cy, 0.0, angleIfc);
                int wShape = addBox(len, thick, h);
                string tag = "W-" + (li + 1) + "-" + (wi + 1);
                string wallEntity = schema == "IFC2X3" ? "IFCWALLSTANDARDCASE" : "IFCWALL";
                int wId = sb.Add(wallEntity + "('" + GenerateIfcGuid("wall_" + plan.id + "_" + w.id) + "',#" + ownerHistory + ",'Parede " + (wi + 1) + "','Acabamento: " + Esc(Styles.WallByCode(plan.wallStyle).labelPt) + "',$,#" + wPlace + ",#" + wShape + ",'" + tag + "'" + (schema == "IFC2X3" ? ")" : ",.SOLIDWALL.)"));
                contained.Add(wId);
                wallIds.Add(wId);

                var wOps = lvl.openings.Where(o => o.wallId == w.id).ToList();
                double opsArea = wOps.Sum(o => o.widthM * o.heightM);
                double gross = len * h;
                double net = Math.Max(0.0, gross - opsArea);

                addPset(wId, "w_p_" + w.id, "Pset_WallCommon", new List<KeyValuePair<string, string>> {
                    new KeyValuePair<string, string>("Reference", "IFCLABEL('" + tag + "')"),
                    new KeyValuePair<string, string>("LoadBearing", "IFCBOOLEAN(.T.)"),
                    new KeyValuePair<string, string>("IsExternal", plan.IsPerimeterWall(w) ? "IFCBOOLEAN(.T.)" : "IFCBOOLEAN(.F.)")
                });
                addQto(wId, "w_q_" + w.id, "Qto_WallBaseQuantities", new List<string> {
                    "IFCQUANTITYLENGTH('Length',$,$," + Fmt(len) + ",$)",
                    "IFCQUANTITYLENGTH('Width',$,$," + Fmt(thick) + ",$)",
                    "IFCQUANTITYLENGTH('Height',$,$," + Fmt(h) + ",$)",
                    "IFCQUANTITYAREA('GrossSideArea',$,$," + Fmt(gross) + ",$)",
                    "IFCQUANTITYAREA('NetSideArea',$,$," + Fmt(net) + ",$)",
                    "IFCQUANTITYVOLUME('GrossVolume',$,$," + Fmt(net * thick) + ",$)"
                });

                foreach (Opening op in wOps) {
                    double lx = (op.t - 0.5) * len;
                    double oe = Math.Max(0.0, op.elevationM);
                    double ow = Math.Max(0.2, op.widthM);
                    double oh = Math.Max(0.2, op.heightM);
                    int opPlace = addPlace(wPlace, lx, 0.0, oe, 0.0);
                    int opShape = addBox(ow, thick + 0.04, oh);
                    int opId = sb.Add("IFCOPENINGELEMENT('" + GenerateIfcGuid("op_" + plan.id + "_" + op.id) + "',#" + ownerHistory + ",'Vao " + Esc(op.LabelPt()) + "',$,$,#" + opPlace + ",#" + opShape + ",$" + (schema == "IFC2X3" ? ")" : ",.OPENING.)"));
                    sb.Add("IFCRELVOIDSELEMENT('" + GenerateIfcGuid("void_" + op.id) + "',#" + ownerHistory + ",$,$,#" + wId + ",#" + opId + ")");

                    int fPlace = addPlace(opPlace, 0.0, 0.0, 0.0, 0.0);
                    int fShape = addBox(ow, op.Door() ? 0.05 : 0.04, oh);
                    string shortId = op.id != null && op.id.Length > 4 ? op.id.Substring(op.id.Length - 4) : "01";
                    int elemId;
                    if (op.Door()) {
                        string extra = schema == "IFC2X3" ? ")" : ",.DOOR.,.SINGLE_SWING_LEFT.,$)";
                        elemId = sb.Add("IFCDOOR('" + GenerateIfcGuid("door_" + plan.id + "_" + op.id) + "',#" + ownerHistory + ",'" + Esc(op.LabelPt()) + "',$,$,#" + fPlace + ",#" + fShape + ",'D-" + Esc(shortId) + "'," + Fmt(oh) + "," + Fmt(ow) + extra);
                        doorIds.Add(elemId);
                        addQto(elemId, "dr_" + op.id, "Qto_DoorBaseQuantities", new List<string> {
                            "IFCQUANTITYLENGTH('Width',$,$," + Fmt(ow) + ",$)",
                            "IFCQUANTITYLENGTH('Height',$,$," + Fmt(oh) + ",$)",
                            "IFCQUANTITYAREA('Area',$,$," + Fmt(ow * oh) + ",$)"
                        });
                    } else {
                        string extra = schema == "IFC2X3" ? ")" : ",.WINDOW.,.SINGLE_PANEL.,$)";
                        elemId = sb.Add("IFCWINDOW('" + GenerateIfcGuid("win_" + plan.id + "_" + op.id) + "',#" + ownerHistory + ",'" + Esc(op.LabelPt()) + "',$,$,#" + fPlace + ",#" + fShape + ",'J-" + Esc(shortId) + "'," + Fmt(oh) + "," + Fmt(ow) + extra);
                        winIds.Add(elemId);
                        addQto(elemId, "wn_" + op.id, "Qto_WindowBaseQuantities", new List<string> {
                            "IFCQUANTITYLENGTH('Width',$,$," + Fmt(ow) + ",$)",
                            "IFCQUANTITYLENGTH('Height',$,$," + Fmt(oh) + ",$)",
                            "IFCQUANTITYAREA('Area',$,$," + Fmt(ow * oh) + ",$)"
                        });
                    }
                    sb.Add("IFCRELFILLSELEMENT('" + GenerateIfcGuid("fill_" + op.id) + "',#" + ownerHistory + ",$,$,#" + opId + ",#" + elemId + ")");
                    contained.Add(elemId);
                }
            }

            if (lvl.items != null) {
                for (int fi = 0; fi < lvl.items.Count; fi++) {
                    PlacedItem it = lvl.items[fi];
                    double s = Math.Max(0.1, it.scale)/100;
                    var spec = Studio.Spec(it);
                    int fp = addPlace(stPlace, it.x, -it.z, Math.Max(0.0, it.yOffset), -it.rotationDeg * Math.PI / 180.0);
                    int fs = addBox(spec.widthCm * s, spec.depthCm * s, spec.heightCm * s);
                    int fid = sb.Add("IFCFURNISHINGELEMENT('" + GenerateIfcGuid("furn_" + plan.id + "_" + it.instanceId) + "',#" + ownerHistory + ",'" + Esc(it.modelId) + "','Mobiliario',$,#" + fp + ",#" + fs + ",'F-" + (li + 1) + "-" + (fi + 1) + "')");
                    contained.Add(fid);
                    furnIds.Add(fid);
                }
            }

            if (contained.Count > 0) {
                sb.Add("IFCRELCONTAINEDINSPATIALSTRUCTURE('" + GenerateIfcGuid("rel_cont_" + plan.id + "_" + lvl.id) + "',#" + ownerHistory + ",'Contencao " + Esc(lvl.name) + "',$,(" + RefList(contained) + "),#" + stId + ")");
            }
        }

        if (storeyIds.Count > 0) {
            sb.Add("IFCRELAGGREGATES('" + GenerateIfcGuid("rel_bldg_st_" + plan.id) + "',#" + ownerHistory + ",$,$,#" + bldgId + ",(" + RefList(storeyIds) + "))");
        }

        Action<int, List<int>, string> assocMat = delegate(int matId, List<int> targets, string seed) {
            if (targets.Count == 0) return;
            sb.Add("IFCRELASSOCIATESMATERIAL('" + GenerateIfcGuid("mat_" + seed) + "',#" + ownerHistory + ",$,$,(" + RefList(targets) + "),#" + matId + ")");
        };
        assocMat(matFloor, slabIds, "floor_" + plan.id);
        assocMat(matWall, wallIds, "wall_" + plan.id);
        assocMat(matDoor, doorIds, "door_" + plan.id);
        assocMat(matGlass, winIds, "win_" + plan.id);
        assocMat(matFurn, furnIds, "furn_" + plan.id);

        var header = new StringBuilder();
        header.AppendLine("ISO-10303-21;");
        header.AppendLine("HEADER;");
        header.AppendLine("FILE_DESCRIPTION(('ViewDefinition [CoordinationView]'),'2;1');");
        header.AppendLine("FILE_NAME('" + Esc(fileName) + "','" + nowIso + "',('" + Esc(author) + "'),('" + Esc(orgName) + "'),'KH Engenharia IFC Engine','KH Engenharia PC v2.6.0','');");
        header.AppendLine("FILE_SCHEMA(('" + schema + "'));");
        header.AppendLine("ENDSEC;");
        header.AppendLine("DATA;");

        string full = header.ToString() + sb.Lines.ToString() + "ENDSEC;\nEND-ISO-10303-21;\n";

        summary = new IfcExportResult {
            filePath = fileName,
            schema = schema,
            entityCount = sb.Count,
            storeyCount = storeyIds.Count,
            wallCount = wallIds.Count,
            slabCount = slabIds.Count,
            doorCount = doorIds.Count,
            windowCount = winIds.Count,
            furnishingCount = furnIds.Count,
            fileSizeBytes = Encoding.UTF8.GetByteCount(full)
        };
        return full;
    }

    public static IfcExportResult ExportToFile(Plan plan, DesktopSettings cfg, string path) {
        IfcExportResult summary;
        string content = BuildIfcContent(plan, cfg, Path.GetFileName(path), out summary);
        File.WriteAllText(path, content, new UTF8Encoding(false));
        summary.filePath = path;
        summary.fileSizeBytes = new FileInfo(path).Length;
        return summary;
    }

    public static IfcInspection InspectFile(string path) {
        string text = File.ReadAllText(path);
        var info = new IfcInspection {
            filePath = path,
            fileName = Path.GetFileName(path),
            fileSizeBytes = new FileInfo(path).Length
        };
        return InspectText(text, info);
    }

    public static IfcInspection InspectText(string text, IfcInspection info) {
        Match sm = Regex.Match(text, @"FILE_SCHEMA\(\(\s*'([^']+)'", RegexOptions.IgnoreCase);
        if (sm.Success) info.schema = sm.Groups[1].Value;
        Match pm = Regex.Match(text, @"IFCPROJECT\([^,]*,[^,]*,'([^']*)'", RegexOptions.IgnoreCase);
        if (pm.Success) info.projectName = pm.Groups[1].Value;
        Match am = Regex.Match(text, @"IFCAPPLICATION\([^,]*,'[^']*','([^']*)'", RegexOptions.IgnoreCase);
        if (am.Success) info.application = am.Groups[1].Value;

        foreach (Match m in Regex.Matches(text, @"(?m)^\s*#\d+\s*=\s*(IFC[A-Z0-9_]+)\s*\(")) {
            info.totalEntities++;
            string t = m.Groups[1].Value.ToUpperInvariant();
            if (t == "IFCBUILDINGSTOREY") info.storeys++;
            else if (t == "IFCWALL" || t == "IFCWALLSTANDARDCASE") info.walls++;
            else if (t == "IFCSLAB") info.slabs++;
            else if (t == "IFCDOOR") info.doors++;
            else if (t == "IFCWINDOW") info.windows++;
            else if (t == "IFCOPENINGELEMENT") info.openings++;
            else if (t == "IFCSPACE") info.spaces++;
            else if (t == "IFCFURNISHINGELEMENT") info.furnishings++;
        }
        return info;
    }
}
