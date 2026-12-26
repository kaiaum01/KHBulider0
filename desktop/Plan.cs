using System;
using System.Collections;
using System.Collections.Generic;
using System.Globalization;
using System.Linq;
using System.Web.Script.Serialization;
using System.Windows;

public class XY {
    public double x, z;
    public Point Value() { return new Point(x, z); }
    public static XY From(Point p) { return new XY { x = p.X, z = p.Y }; }
}

public class Wall {
    public string id;
    public double x1, z1, x2, z2, thickness = 0.14, height = 2.7;
    public Point A() { return new Point(x1, z1); }
    public Point B() { return new Point(x2, z2); }
    public double Length() { return (B() - A()).Length; }
    public double AngleDeg() { return Math.Atan2(z2 - z1, x2 - x1) * 180.0 / Math.PI; }
    public static Wall Make(Point a, Point b, double h, double thick) {
        return new Wall {
            id = "w_" + Guid.NewGuid().ToString("N").Substring(0, 8),
            x1 = a.X, z1 = a.Y, x2 = b.X, z2 = b.Y, height = h, thickness = thick
        };
    }
    public static Wall Make(Point a, Point b, double h) { return Make(a, b, h, 0.14); }
}

public class OpeningSpec {
    public string code, labelPt;
    public double widthM, heightM, elevationM;
    public bool isDoor;
    public OpeningSpec(string c, string l, double w, double h, double e, bool d) {
        code = c; labelPt = l; widthM = w; heightM = h; elevationM = e; isDoor = d;
    }
}

public class Opening {
    public string id, wallId, type = "DOOR";
    public double t = 0.5, widthM = 0.90, heightM = 2.10, elevationM = 0.0;
    public bool Door() { return type != null && type.Contains("DOOR"); }
    public string LabelPt() {
        OpeningSpec s = Styles.OpeningByCode(type);
        return s != null ? s.labelPt : (Door() ? "Porta" : "Janela");
    }
    public static Opening Create(string wallId, string code, double t) {
        OpeningSpec s = Styles.OpeningByCode(code);
        if (s == null) s = Styles.Openings[0];
        return new Opening {
            id = "op_" + Guid.NewGuid().ToString("N").Substring(0, 8),
            wallId = wallId,
            type = s.code,
            t = t,
            widthM = s.widthM,
            heightM = s.heightM,
            elevationM = s.elevationM
        };
    }
}

public class Dimension {
    public string id, unit = "M", wallId;
    public double x1, z1, x2, z2, offsetM = 0.35;
    public double LengthM() { return Math.Sqrt((x2 - x1) * (x2 - x1) + (z2 - z1) * (z2 - z1)); }
    public string FormatText() { return Styles.FormatDim(LengthM(), unit); }
}

public class PlanLabel {
    public string id, text = "";
    public double x, z;
    public List<string> sourceWalls = new List<string>();
}

public class PlacedItem {
    public string instanceId, modelId;
    public double x, z, yOffset, rotationDeg, scale = 1.0;
}

public class ChecklistEntry {
    public string id, text = "";
    public bool done;
}

public class BudgetData {
    public double floorPricePerSqM = 120.0;
    public double wallPaintPricePerSqM = 38.0;
    public double doorUnitPrice = 850.0;
    public double windowUnitPrice = 680.0;
    public int floorWastePercent = 10;
    public int paintCoats = 2;
    public double paintCoverageSqMPerLiter = 10.0;
    public Dictionary<string, double> customItemPrices = new Dictionary<string, double>();
}

public class Level {
    public string id = "ground", name = "Térreo";
    public double elevationM = 0.0, heightM = 2.7;
    public List<Wall> walls = new List<Wall>();
    public List<Opening> openings = new List<Opening>();
    public List<PlacedItem> items = new List<PlacedItem>();
    public List<Dimension> dimensions = new List<Dimension>();
    public List<PlanLabel> labels = new List<PlanLabel>();
}

public class StyleSwatch {
    public string code, labelPt, baseHex, altHex;
    public StyleSwatch(string c, string l, string b, string a) {
        code = c; labelPt = l; baseHex = b; altHex = a;
    }
}

public static class Styles {
    public static readonly CultureInfo PtBr = new CultureInfo("pt-BR");

    public static readonly StyleSwatch[] Floors = new[] {
        new StyleSwatch("OAK", "Carvalho", "#D9BE99", "#B8966C"),
        new StyleSwatch("WALNUT", "Nogueira", "#8C6242", "#69462C"),
        new StyleSwatch("HERRINGBONE", "Espinha", "#C59B6D", "#98734A"),
        new StyleSwatch("MARBLE", "Mármore", "#EDEBE6", "#CFCAC1"),
        new StyleSwatch("CONCRETE", "Cerâmica", "#C5C7C4", "#9EA29D"),
        new StyleSwatch("SLATE", "Escuro", "#49535E", "#333B44"),
        new StyleSwatch("TERRAZZO", "Granilite", "#D8D3CA", "#AFA79B"),
        new StyleSwatch("GRASS", "Jardim", "#7CA063", "#5D7E47")
    };

    public static readonly StyleSwatch[] Walls = new[] {
        new StyleSwatch("ALABASTER", "Alabastro", "#F2ECE1", "#D5CCBD"),
        new StyleSwatch("SAND", "Areia", "#E3D2B9", "#C1AA89"),
        new StyleSwatch("SAGE", "Sálvia", "#C9DACF", "#99B2A3"),
        new StyleSwatch("SLATE_BLUE", "Azul", "#BAC8D1", "#8CA0AE"),
        new StyleSwatch("TERRACOTTA_SOFT", "Terracota", "#DDB6A2", "#B8866E"),
        new StyleSwatch("WHITE_WOOD", "Madeira Br.", "#EAE8E3", "#CBC6BC"),
        new StyleSwatch("WOOD_PANEL", "Painel", "#B99068", "#8A6848"),
        new StyleSwatch("TRAVERTINE", "Travertino", "#DFD5C5", "#B5A894"),
        new StyleSwatch("MARBLE_TILE", "Mármore", "#ECEAE6", "#CCC7BE"),
        new StyleSwatch("STONE", "Pedra", "#A7A096", "#7D766D"),
        new StyleSwatch("WHITE_TILE", "Azulejo", "#F1F3F2", "#CFD6D4"),
        new StyleSwatch("BROWN_TILE", "Cerâm. Br.", "#AA8C74", "#7E6450")
    };

    public static readonly StyleSwatch[] Lights = new[] {
        new StyleSwatch("STUDIO", "Estúdio", "#FFFFFF", "#6E7670"),
        new StyleSwatch("WARM", "Quente", "#FFE3BA", "#75614C"),
        new StyleSwatch("DAYLIGHT", "Dia", "#F5FAFF", "#7B8C99"),
        new StyleSwatch("BLUEPRINT", "Planta", "#CBE2EA", "#4B616E")
    };

    public static readonly OpeningSpec[] Openings = new[] {
        new OpeningSpec("DOOR", "Porta", 0.90, 2.10, 0.0, true),
        new OpeningSpec("DOUBLE_DOOR", "Porta Dupla", 1.50, 2.10, 0.0, true),
        new OpeningSpec("SLIDING_DOOR", "Porta Correr", 1.60, 2.15, 0.0, true),
        new OpeningSpec("WINDOW", "Janela", 1.20, 1.20, 0.95, false),
        new OpeningSpec("WIDE_WINDOW", "Janela Ampla", 2.00, 1.25, 0.90, false)
    };

    public static readonly string[] Units = new[] { "M", "CM", "MM" };

    public static StyleSwatch FloorByCode(string code) {
        return Floors.FirstOrDefault(x => string.Equals(x.code, code, StringComparison.OrdinalIgnoreCase)) ?? Floors[0];
    }
    public static StyleSwatch WallByCode(string code) {
        return Walls.FirstOrDefault(x => string.Equals(x.code, code, StringComparison.OrdinalIgnoreCase)) ?? Walls[0];
    }
    public static StyleSwatch LightByCode(string code) {
        return Lights.FirstOrDefault(x => string.Equals(x.code, code, StringComparison.OrdinalIgnoreCase)) ?? Lights[0];
    }
    public static OpeningSpec OpeningByCode(string code) {
        return Openings.FirstOrDefault(x => string.Equals(x.code, code, StringComparison.OrdinalIgnoreCase));
    }

    public static string FormatDim(double meters, string unit) {
        string u = (unit ?? "M").ToUpperInvariant();
        if (u == "MM") return (meters * 1000.0).ToString("0", PtBr) + " mm";
        if (u == "CM") {
            string s = (meters * 100.0).ToString("0.0", PtBr);
            if (s.EndsWith(",0")) s = s.Substring(0, s.Length - 2);
            return s + " cm";
        }
        return meters.ToString("0.00", PtBr) + " m";
    }
}

public class HistoryEntry {
    public string json;
    public DateTime timestamp;
    public string label;
    public int walls, items, levels;
    public string levelName;
}

public static class JsonUtil {
    public static JavaScriptSerializer Make() {
        var js = new JavaScriptSerializer();
        js.MaxJsonLength = int.MaxValue;
        return js;
    }
    public static string Str(Dictionary<string, object> d, string key, string fallback) {
        object v;
        if (d == null || !d.TryGetValue(key, out v) || v == null) return fallback;
        return Convert.ToString(v, CultureInfo.InvariantCulture);
    }
    public static double Dbl(Dictionary<string, object> d, string key, double fallback) {
        object v;
        if (d == null || !d.TryGetValue(key, out v) || v == null) return fallback;
        double r;
        if (v is double) return (double)v;
        if (v is float) return (float)v;
        if (v is int) return (int)v;
        if (v is long) return (long)v;
        if (v is decimal) return (double)(decimal)v;
        if (double.TryParse(Convert.ToString(v, CultureInfo.InvariantCulture), NumberStyles.Float, CultureInfo.InvariantCulture, out r)) return r;
        return fallback;
    }
    public static int Int(Dictionary<string, object> d, string key, int fallback) {
        return (int)Math.Round(Dbl(d, key, fallback));
    }
    public static long Lng(Dictionary<string, object> d, string key, long fallback) {
        object v;
        if (d == null || !d.TryGetValue(key, out v) || v == null) return fallback;
        long r;
        if (v is long) return (long)v;
        if (v is int) return (int)v;
        if (long.TryParse(Convert.ToString(v, CultureInfo.InvariantCulture), NumberStyles.Integer, CultureInfo.InvariantCulture, out r)) return r;
        return fallback;
    }
    public static bool Bool(Dictionary<string, object> d, string key, bool fallback) {
        object v;
        if (d == null || !d.TryGetValue(key, out v) || v == null) return fallback;
        if (v is bool) return (bool)v;
        bool r;
        if (bool.TryParse(Convert.ToString(v, CultureInfo.InvariantCulture), out r)) return r;
        return fallback;
    }
    public static Dictionary<string, object> Dict(Dictionary<string, object> d, string key) {
        object v;
        if (d == null || !d.TryGetValue(key, out v) || v == null) return null;
        return v as Dictionary<string, object>;
    }
    public static List<object> List(Dictionary<string, object> d, string key) {
        object v;
        if (d == null || !d.TryGetValue(key, out v) || v == null) return null;
        var list = v as ArrayList;
        if (list != null) {
            var res = new List<object>(list.Count);
            foreach (object o in list) res.Add(o);
            return res;
        }
        return v as List<object>;
    }
    public static List<string> StrList(Dictionary<string, object> d, string key) {
        var res = new List<string>();
        var list = List(d, key);
        if (list == null) return res;
        foreach (object o in list) {
            if (o != null) res.Add(Convert.ToString(o, CultureInfo.InvariantCulture));
        }
        return res;
    }
    public static long EpochMs() {
        return (long)(DateTime.UtcNow - new DateTime(1970, 1, 1, 0, 0, 0, DateTimeKind.Utc)).TotalMilliseconds;
    }
}

public class Plan {
    public string id = Guid.NewGuid().ToString();
    public string name = "Minha casa";
    public string clientName = "";
    public string notes = "";
    public string floorStyle = "OAK";
    public string wallStyle = "ALABASTER";
    public string activeLevelId = "ground";
    public double heightM = 2.7, widthM = 0.0, depthM = 0.0, compassAngleDeg = 0.0;
    public long updatedAtMillis = JsonUtil.EpochMs();
    public List<XY> outline = new List<XY>();
    public List<Level> levels = new List<Level> { new Level() };
    public List<PlacedItem> items = new List<PlacedItem>();
    public List<ChecklistEntry> checklist = new List<ChecklistEntry>();
    public BudgetData budget = new BudgetData();
    public Dictionary<string, object> extraFields = new Dictionary<string, object>();

    public Level Floor() {
        if (levels == null || levels.Count == 0) {
            levels = new List<Level> { new Level() };
        }
        Level found = levels.FirstOrDefault(l => l.id == activeLevelId);
        if (found == null) {
            found = levels[0];
            activeLevelId = found.id;
        }
        return found;
    }

    public Point P(int i) {
        int n = outline.Count;
        int idx = ((i % n) + n) % n;
        return outline[idx].Value();
    }

    public double Area() {
        int n = outline.Count;
        if (n < 3) return widthM * depthM;
        double sum = 0.0;
        for (int i = 0; i < n; i++) sum += P(i).X * P(i + 1).Y - P(i + 1).X * P(i).Y;
        return Math.Abs(sum) / 2.0;
    }

    public double Perimeter() {
        int n = outline.Count;
        if (n < 3) return 2.0 * (widthM + depthM);
        double sum = 0.0;
        for (int i = 0; i < n; i++) sum += (P(i + 1) - P(i)).Length;
        return sum;
    }

    public static double Cross(Point a, Point b, Point c) {
        return Vector.CrossProduct(b - a, c - a);
    }

    public static double Near(Point p, Point a, Point b, out double t) {
        Vector v = b - a;
        double lenSq = v.LengthSquared;
        t = lenSq < 1e-8 ? 0.0 : Math.Max(0.0, Math.Min(1.0, Vector.Multiply(p - a, v) / lenSq));
        return (a + t * v - p).Length;
    }

    public bool Valid() {
        int n = outline.Count;
        if (n < 3 || Area() < 1.0) return false;
        for (int i = 0; i < n; i++) {
            Point a = P(i), b = P(i + 1), next = P(i + 2);
            if (double.IsNaN(a.X) || double.IsNaN(a.Y) || double.IsInfinity(a.X) || double.IsInfinity(a.Y)) return false;
            if ((b - a).Length < 0.24999) return false;
            if (Math.Abs(Cross(a, b, next)) < 1e-7 && Vector.Multiply(b - a, next - b) < 0.0) return false;
            for (int j = i + 2; j < n; j++) {
                if (i == 0 && j == n - 1) continue;
                Point c = P(j), d = P(j + 1);
                if (Math.Max(a.X, b.X) < Math.Min(c.X, d.X) - 1e-6 ||
                    Math.Max(c.X, d.X) < Math.Min(a.X, b.X) - 1e-6 ||
                    Math.Max(a.Y, b.Y) < Math.Min(c.Y, d.Y) - 1e-6 ||
                    Math.Max(c.Y, d.Y) < Math.Min(a.Y, b.Y) - 1e-6) continue;
                if (Cross(a, b, c) * Cross(a, b, d) <= 0.0 && Cross(c, d, a) * Cross(c, d, b) <= 0.0) return false;
            }
        }
        return true;
    }

    public void SyncBoundsFromOutline() {
        if (outline.Count < 3) return;
        widthM = outline.Max(a => a.x) - outline.Min(a => a.x);
        depthM = outline.Max(a => a.z) - outline.Min(a => a.z);
    }

    public void Close() {
        if (!Valid()) throw new Exception("Corrija os cantos cruzados ou muito próximos. Área mínima de 1 m².");
        Level f = Floor();
        f.walls.Clear();
        f.heightM = heightM;
        for (int i = 0; i < outline.Count; i++) {
            f.walls.Add(Wall.Make(P(i), P(i + 1), heightM, 0.16));
        }
        SyncBoundsFromOutline();
    }

    public bool IsPerimeterWall(Wall w) {
        for (int i = 0; i < outline.Count; i++) {
            Point a = P(i), b = P(i + 1);
            bool fwd = (w.A() - a).Length < 0.005 && (w.B() - b).Length < 0.005;
            bool rev = (w.A() - b).Length < 0.005 && (w.B() - a).Length < 0.005;
            if (fwd || rev) return true;
        }
        return false;
    }

    public void Move(int index, Point p) {
        Point before = P(index);
        foreach (Level lvl in levels) {
            foreach (Wall w in lvl.walls) {
                if ((w.A() - before).Length < 0.005) { w.x1 = p.X; w.z1 = p.Y; }
                if ((w.B() - before).Length < 0.005) { w.x2 = p.X; w.z2 = p.Y; }
            }
        }
        outline[index] = XY.From(p);
        SyncBoundsFromOutline();
    }

    public Level AddLevel(string customName) {
        double elev = 0.0;
        if (levels.Count > 0) {
            Level top = levels.OrderByDescending(l => l.elevationM + l.heightM).First();
            elev = top.elevationM + top.heightM + 0.15;
        }
        string label = string.IsNullOrWhiteSpace(customName) ? (levels.Count + "º Andar") : customName.Trim();
        var nl = new Level {
            id = "lvl_" + Guid.NewGuid().ToString("N").Substring(0, 6),
            name = label,
            elevationM = elev,
            heightM = heightM
        };
        if (outline.Count >= 3) {
            for (int i = 0; i < outline.Count; i++) {
                nl.walls.Add(Wall.Make(P(i), P(i + 1), heightM, 0.16));
            }
        }
        levels.Add(nl);
        activeLevelId = nl.id;
        return nl;
    }

    public void RemoveActiveLevel() {
        if (levels.Count <= 1) throw new Exception("O projeto precisa ter pelo menos um pavimento.");
        Level current = Floor();
        levels.Remove(current);
        activeLevelId = levels[0].id;
    }

    public void ValidateOpenings() {
        foreach (Level lvl in levels) {
            foreach (Wall w in lvl.walls) {
                double length = w.Length();
                if (length < 0.05) throw new Exception("Parede sem comprimento.");
                double last = -1e-4;
                foreach (Opening o in lvl.openings.Where(a => a.wallId == w.id).OrderBy(a => a.t)) {
                    double half = o.widthM / 2.0;
                    double center = o.t * length;
                    if (o.widthM <= 0.05 || o.heightM <= 0.05) throw new Exception("Dimensões de vão inválidas.");
                    if (center - half < -0.005 || center + half > length + 0.005)
                        throw new Exception("O vão ultrapassa o comprimento da parede.");
                    if (o.heightM + o.elevationM > w.height + 0.005)
                        throw new Exception("O vão ultrapassa a altura da parede.");
                    // Check 2D overlap (along + vertical)
                    foreach (Opening other in lvl.openings.Where(a => a.wallId == w.id && a.id != o.id)) {
                        double oCenter = other.t * length;
                        bool overlapAlong = Math.Abs(center - oCenter) < (half + other.widthM / 2.0 - 0.005);
                        bool overlapVert = (o.elevationM + o.heightM > other.elevationM + 0.005) &&
                                           (other.elevationM + other.heightM > o.elevationM + 0.005);
                        if (overlapAlong && overlapVert)
                            throw new Exception("Já existe uma porta ou janela nessa posição.");
                    }
                    last = center + half;
                }
                if (last < -1.0) { /* unused suppression */ }
            }
        }
    }

    public string OpeningError(Level lvl, Opening candidate) {
        Wall w = lvl.walls.FirstOrDefault(x => x.id == candidate.wallId);
        if (w == null) return "Selecione uma parede.";
        double len = w.Length();
        double half = candidate.widthM / 2.0;
        double center = candidate.t * len;
        double top = candidate.elevationM + candidate.heightM;
        if (center - half < -0.005 || center + half > len + 0.005)
            return "O vão ultrapassa a parede. Aproxime-o do centro ou escolha um vão menor.";
        if (top > w.height + 0.005)
            return "O vão ultrapassa a altura da parede (" + w.height.ToString("0.00", Styles.PtBr) + " m).";
        foreach (Opening other in lvl.openings) {
            if (other.wallId != w.id || other.id == candidate.id) continue;
            bool overlapAlong = Math.Abs(center - other.t * len) < half + other.widthM / 2.0 - 0.005;
            bool overlapVert = top > other.elevationM + 0.005 && other.elevationM + other.heightM > candidate.elevationM + 0.005;
            if (overlapAlong && overlapVert) return "Já existe uma porta ou janela nessa posição.";
        }
        return null;
    }

    public void AddRectRoom(double cx, double cz, double width, double depth, double thick, double h, bool addDims, string roomName) {
        if (width < 0.8 || depth < 0.8) throw new Exception("Use pelo menos 0,80 m em cada lado.");
        if (thick < 0.08 || thick > 0.35) throw new Exception("Use espessura de 8 a 35 cm.");
        if (h < 1.2 || h > 4.2) throw new Exception("Use altura de 1,20 a 4,20 m.");
        double l = cx - width / 2.0, r = cx + width / 2.0, t = cz - depth / 2.0, b = cz + depth / 2.0;
        var pts = new[] { new Point(l, t), new Point(r, t), new Point(r, b), new Point(l, b) };
        Level f = Floor();
        var added = new List<string>();
        for (int i = 0; i < 4; i++) {
            Point a = pts[i], c = pts[(i + 1) % 4];
            Wall existing = f.walls.FirstOrDefault(w =>
                ((w.A() - a).Length < 0.02 && (w.B() - c).Length < 0.02) ||
                ((w.A() - c).Length < 0.02 && (w.B() - a).Length < 0.02));
            if (existing != null) { added.Add(existing.id); continue; }
            Wall nw = Wall.Make(a, c, h, thick);
            f.walls.Add(nw);
            added.Add(nw.id);
        }
        if (addDims) {
            f.dimensions.Add(new Dimension {
                id = "dim_" + Guid.NewGuid().ToString("N").Substring(0, 8),
                x1 = l, z1 = t, x2 = r, z2 = t, offsetM = -0.32, wallId = added[0]
            });
            f.dimensions.Add(new Dimension {
                id = "dim_" + Guid.NewGuid().ToString("N").Substring(0, 8),
                x1 = r, z1 = t, x2 = r, z2 = b, offsetM = -0.32, wallId = added[1]
            });
        }
        if (!string.IsNullOrWhiteSpace(roomName)) {
            string areaStr = (width * depth).ToString("0.00", Styles.PtBr);
            f.labels.Add(new PlanLabel {
                id = "lbl_" + Guid.NewGuid().ToString("N").Substring(0, 8),
                text = roomName.Trim() + " · " + areaStr + " m²",
                x = cx, z = cz, sourceWalls = added
            });
        }
    }

    public void AddExactWall(double x, double z, double len, double angleDeg, double thick, double h, bool addDim) {
        if (len < 0.25) throw new Exception("Informe comprimento a partir de 0,25 m.");
        if (thick < 0.08 || thick > 0.35) throw new Exception("Use espessura de 8 a 35 cm.");
        if (h < 1.2 || h > 4.2) throw new Exception("Use altura de 1,20 a 4,20 m.");
        double rad = angleDeg * Math.PI / 180.0;
        Point a = new Point(x, z);
        Point b = new Point(x + len * Math.Cos(rad), z + len * Math.Sin(rad));
        Wall w = Wall.Make(a, b, h, thick);
        Level f = Floor();
        f.walls.Add(w);
        if (addDim) {
            f.dimensions.Add(new Dimension {
                id = "dim_" + Guid.NewGuid().ToString("N").Substring(0, 8),
                x1 = a.X, z1 = a.Y, x2 = b.X, z2 = b.Y, offsetM = 0.30, wallId = w.id
            });
        }
    }

    public void AddParallelWall(Wall source, double distance, double thick, double h, bool addDim) {
        if (source == null) throw new Exception("Selecione uma parede na planta antes de criar uma paralela.");
        double len = source.Length();
        if (len < 0.05) throw new Exception("Parede de referência inválida.");
        if (Math.Abs(distance) < (source.thickness + thick) / 2.0)
            throw new Exception("A distância precisa separar as duas paredes.");
        if (thick < 0.08 || thick > 0.35) throw new Exception("Use espessura de 8 a 35 cm.");
        if (h < 1.2 || h > 4.2) throw new Exception("Use altura de 1,20 a 4,20 m.");
        double dx = (source.z1 - source.z2) * distance / len;
        double dz = (source.x2 - source.x1) * distance / len;
        Wall w = Wall.Make(new Point(source.x1 + dx, source.z1 + dz), new Point(source.x2 + dx, source.z2 + dz), h, thick);
        Level f = Floor();
        f.walls.Add(w);
        if (addDim) {
            f.dimensions.Add(new Dimension {
                id = "dim_" + Guid.NewGuid().ToString("N").Substring(0, 8),
                x1 = source.x1, z1 = source.z1, x2 = w.x1, z2 = w.z1, offsetM = 0.25, wallId = w.id
            });
        }
    }

    // --- Serialization matching Android RoomProject JSON schema exactly ---

    public Dictionary<string, object> ToDict() {
        var root = new Dictionary<string, object>();
        foreach (var kv in extraFields) root[kv.Key] = kv.Value;

        root["id"] = id;
        root["name"] = name ?? "Minha casa";
        root["clientName"] = clientName ?? "";
        root["widthM"] = Round4(widthM);
        root["depthM"] = Round4(depthM);
        root["heightM"] = Round4(heightM);
        root["floorStyle"] = string.IsNullOrWhiteSpace(floorStyle) ? "OAK" : floorStyle;
        root["wallStyle"] = string.IsNullOrWhiteSpace(wallStyle) ? "ALABASTER" : wallStyle;
        root["activeLevelId"] = activeLevelId;
        root["compassAngleDeg"] = Round4(compassAngleDeg);
        root["notes"] = notes ?? "";
        root["updatedAtMillis"] = updatedAtMillis;

        var outlineList = new List<object>();
        foreach (XY pt in outline) {
            outlineList.Add(new Dictionary<string, object> { { "x", Round4(pt.x) }, { "z", Round4(pt.z) } });
        }
        root["outline"] = outlineList;

        var lvls = new List<object>();
        foreach (Level lvl in levels) {
            var ld = new Dictionary<string, object>();
            ld["id"] = lvl.id;
            ld["name"] = lvl.name;
            ld["elevationM"] = Round4(lvl.elevationM);
            ld["heightM"] = Round4(lvl.heightM);

            var wl = new List<object>();
            foreach (Wall w in lvl.walls) {
                wl.Add(new Dictionary<string, object> {
                    { "id", w.id },
                    { "x1", Round4(w.x1) }, { "z1", Round4(w.z1) },
                    { "x2", Round4(w.x2) }, { "z2", Round4(w.z2) },
                    { "thickness", Round4(w.thickness) }, { "height", Round4(w.height) }
                });
            }
            ld["walls"] = wl;

            var opl = new List<object>();
            foreach (Opening o in lvl.openings) {
                opl.Add(new Dictionary<string, object> {
                    { "id", o.id }, { "wallId", o.wallId }, { "type", o.type },
                    { "t", Round4(o.t) }, { "widthM", Round4(o.widthM) },
                    { "heightM", Round4(o.heightM) }, { "elevationM", Round4(o.elevationM) }
                });
            }
            ld["openings"] = opl;

            var dl = new List<object>();
            foreach (Dimension d in lvl.dimensions) {
                var dd = new Dictionary<string, object> {
                    { "id", d.id },
                    { "x1", Round4(d.x1) }, { "z1", Round4(d.z1) },
                    { "x2", Round4(d.x2) }, { "z2", Round4(d.z2) },
                    { "offsetM", Round4(d.offsetM) },
                    { "unit", string.IsNullOrWhiteSpace(d.unit) ? "M" : d.unit }
                };
                if (!string.IsNullOrEmpty(d.wallId)) dd["wallId"] = d.wallId;
                dl.Add(dd);
            }
            ld["dimensions"] = dl;

            var ll = new List<object>();
            foreach (PlanLabel lb in lvl.labels) {
                ll.Add(new Dictionary<string, object> {
                    { "id", lb.id }, { "text", lb.text },
                    { "x", Round4(lb.x) }, { "z", Round4(lb.z) },
                    { "sourceWalls", lb.sourceWalls ?? new List<string>() }
                });
            }
            ld["labels"] = ll;

            ld["items"] = SerializeItems(lvl.items);
            lvls.Add(ld);
        }
        root["levels"] = lvls;
        root["items"] = SerializeItems(Floor().items);

        var cl = new List<object>();
        foreach (ChecklistEntry c in checklist) {
            cl.Add(new Dictionary<string, object> { { "id", c.id }, { "text", c.text }, { "done", c.done } });
        }
        root["checklist"] = cl;

        var bd = new Dictionary<string, object> {
            { "floorPricePerSqM", Round4(budget.floorPricePerSqM) },
            { "wallPaintPricePerSqM", Round4(budget.wallPaintPricePerSqM) },
            { "doorUnitPrice", Round4(budget.doorUnitPrice) },
            { "windowUnitPrice", Round4(budget.windowUnitPrice) },
            { "floorWastePercent", budget.floorWastePercent },
            { "paintCoats", budget.paintCoats },
            { "paintCoverageSqMPerLiter", Round4(budget.paintCoverageSqMPerLiter) },
            { "customItemPrices", budget.customItemPrices ?? new Dictionary<string, double>() }
        };
        root["budget"] = bd;

        return root;
    }

    static double Round4(double v) { return Math.Round(v, 4); }

    static List<object> SerializeItems(List<PlacedItem> src) {
        var list = new List<object>();
        if (src == null) return list;
        foreach (PlacedItem it in src) {
            list.Add(new Dictionary<string, object> {
                { "instanceId", it.instanceId }, { "modelId", it.modelId },
                { "x", Round4(it.x) }, { "z", Round4(it.z) },
                { "yOffset", Round4(it.yOffset) }, { "rotationDeg", Round4(it.rotationDeg) },
                { "scale", Round4(it.scale) }
            });
        }
        return list;
    }

    static List<PlacedItem> ParseItems(List<object> raw) {
        var res = new List<PlacedItem>();
        if (raw == null) return res;
        foreach (object o in raw) {
            var d = o as Dictionary<string, object>;
            if (d == null) continue;
            res.Add(new PlacedItem {
                instanceId = JsonUtil.Str(d, "instanceId", Guid.NewGuid().ToString("N").Substring(0, 8)),
                modelId = JsonUtil.Str(d, "modelId", "item"),
                x = JsonUtil.Dbl(d, "x", 0.0),
                z = JsonUtil.Dbl(d, "z", 0.0),
                yOffset = JsonUtil.Dbl(d, "yOffset", 0.0),
                rotationDeg = JsonUtil.Dbl(d, "rotationDeg", 0.0),
                scale = JsonUtil.Dbl(d, "scale", 1.0)
            });
        }
        return res;
    }

    public string Json() {
        return JsonUtil.Make().Serialize(ToDict());
    }

    public static Plan Read(string json) {
        var raw = JsonUtil.Make().Deserialize<Dictionary<string, object>>(json);
        if (raw == null) throw new Exception("Arquivo JSON inválido.");
        return FromDict(raw);
    }

    public static Plan FromDict(Dictionary<string, object> raw) {
        var known = new HashSet<string>(StringComparer.Ordinal) {
            "id","name","clientName","widthM","depthM","heightM","floorStyle","wallStyle",
            "activeLevelId","compassAngleDeg","notes","updatedAtMillis","outline","levels",
            "items","checklist","budget"
        };
        var p = new Plan();
        foreach (var kv in raw) {
            if (!known.Contains(kv.Key)) p.extraFields[kv.Key] = kv.Value;
        }
        p.id = JsonUtil.Str(raw, "id", Guid.NewGuid().ToString());
        p.name = JsonUtil.Str(raw, "name", "Minha casa");
        p.clientName = JsonUtil.Str(raw, "clientName", "");
        p.notes = JsonUtil.Str(raw, "notes", "");
        p.widthM = JsonUtil.Dbl(raw, "widthM", 0.0);
        p.depthM = JsonUtil.Dbl(raw, "depthM", 0.0);
        p.heightM = JsonUtil.Dbl(raw, "heightM", 2.7);
        p.floorStyle = JsonUtil.Str(raw, "floorStyle", "OAK");
        p.wallStyle = JsonUtil.Str(raw, "wallStyle", "ALABASTER");
        p.activeLevelId = JsonUtil.Str(raw, "activeLevelId", "ground");
        p.compassAngleDeg = JsonUtil.Dbl(raw, "compassAngleDeg", 0.0);
        p.updatedAtMillis = JsonUtil.Lng(raw, "updatedAtMillis", JsonUtil.EpochMs());

        p.outline = new List<XY>();
        var ol = JsonUtil.List(raw, "outline");
        if (ol != null) {
            foreach (object o in ol) {
                var od = o as Dictionary<string, object>;
                if (od != null) p.outline.Add(new XY { x = JsonUtil.Dbl(od, "x", 0.0), z = JsonUtil.Dbl(od, "z", 0.0) });
            }
        }

        p.levels = new List<Level>();
        var lvls = JsonUtil.List(raw, "levels");
        if (lvls != null) {
            foreach (object o in lvls) {
                var ld = o as Dictionary<string, object>;
                if (ld == null) continue;
                var lvl = new Level {
                    id = JsonUtil.Str(ld, "id", "lvl_" + Guid.NewGuid().ToString("N").Substring(0, 6)),
                    name = JsonUtil.Str(ld, "name", "Térreo"),
                    elevationM = JsonUtil.Dbl(ld, "elevationM", 0.0),
                    heightM = JsonUtil.Dbl(ld, "heightM", p.heightM)
                };
                var wl = JsonUtil.List(ld, "walls");
                if (wl != null) {
                    foreach (object wo in wl) {
                        var wd = wo as Dictionary<string, object>;
                        if (wd == null) continue;
                        lvl.walls.Add(new Wall {
                            id = JsonUtil.Str(wd, "id", "w_" + Guid.NewGuid().ToString("N").Substring(0, 8)),
                            x1 = JsonUtil.Dbl(wd, "x1", 0.0), z1 = JsonUtil.Dbl(wd, "z1", 0.0),
                            x2 = JsonUtil.Dbl(wd, "x2", 0.0), z2 = JsonUtil.Dbl(wd, "z2", 0.0),
                            thickness = JsonUtil.Dbl(wd, "thickness", 0.14),
                            height = JsonUtil.Dbl(wd, "height", lvl.heightM)
                        });
                    }
                }
                var opl = JsonUtil.List(ld, "openings");
                if (opl != null) {
                    foreach (object oo in opl) {
                        var od = oo as Dictionary<string, object>;
                        if (od == null) continue;
                        string type = JsonUtil.Str(od, "type", "DOOR");
                        OpeningSpec spec = Styles.OpeningByCode(type) ?? Styles.Openings[0];
                        double wM = JsonUtil.Dbl(od, "widthM", spec.widthM);
                        double hM = JsonUtil.Dbl(od, "heightM", spec.heightM);
                        double eM = JsonUtil.Dbl(od, "elevationM", spec.elevationM);
                        if (wM <= 0.01) wM = spec.widthM;
                        if (hM <= 0.01) hM = spec.heightM;
                        lvl.openings.Add(new Opening {
                            id = JsonUtil.Str(od, "id", "op_" + Guid.NewGuid().ToString("N").Substring(0, 8)),
                            wallId = JsonUtil.Str(od, "wallId", ""),
                            type = type,
                            t = JsonUtil.Dbl(od, "t", 0.5),
                            widthM = wM, heightM = hM, elevationM = eM
                        });
                    }
                }
                var dl = JsonUtil.List(ld, "dimensions");
                if (dl != null) {
                    foreach (object ddo in dl) {
                        var dd = ddo as Dictionary<string, object>;
                        if (dd == null) continue;
                        lvl.dimensions.Add(new Dimension {
                            id = JsonUtil.Str(dd, "id", "dim_" + Guid.NewGuid().ToString("N").Substring(0, 8)),
                            x1 = JsonUtil.Dbl(dd, "x1", 0.0), z1 = JsonUtil.Dbl(dd, "z1", 0.0),
                            x2 = JsonUtil.Dbl(dd, "x2", 0.0), z2 = JsonUtil.Dbl(dd, "z2", 0.0),
                            offsetM = JsonUtil.Dbl(dd, "offsetM", 0.35),
                            unit = JsonUtil.Str(dd, "unit", "M"),
                            wallId = JsonUtil.Str(dd, "wallId", null)
                        });
                    }
                }
                var ll = JsonUtil.List(ld, "labels");
                if (ll != null) {
                    foreach (object llo in ll) {
                        var ld2 = llo as Dictionary<string, object>;
                        if (ld2 == null) continue;
                        lvl.labels.Add(new PlanLabel {
                            id = JsonUtil.Str(ld2, "id", "lbl_" + Guid.NewGuid().ToString("N").Substring(0, 8)),
                            text = JsonUtil.Str(ld2, "text", ""),
                            x = JsonUtil.Dbl(ld2, "x", 0.0),
                            z = JsonUtil.Dbl(ld2, "z", 0.0),
                            sourceWalls = JsonUtil.StrList(ld2, "sourceWalls")
                        });
                    }
                }
                lvl.items = ParseItems(JsonUtil.List(ld, "items"));
                p.levels.Add(lvl);
            }
        }
        p.items = ParseItems(JsonUtil.List(raw, "items"));

        p.checklist = new List<ChecklistEntry>();
        var cl = JsonUtil.List(raw, "checklist");
        if (cl != null) {
            foreach (object co in cl) {
                var cd = co as Dictionary<string, object>;
                if (cd == null) continue;
                p.checklist.Add(new ChecklistEntry {
                    id = JsonUtil.Str(cd, "id", Guid.NewGuid().ToString("N").Substring(0, 6)),
                    text = JsonUtil.Str(cd, "text", ""),
                    done = JsonUtil.Bool(cd, "done", false)
                });
            }
        }

        var bd = JsonUtil.Dict(raw, "budget");
        if (bd != null) {
            p.budget = new BudgetData {
                floorPricePerSqM = JsonUtil.Dbl(bd, "floorPricePerSqM", 120.0),
                wallPaintPricePerSqM = JsonUtil.Dbl(bd, "wallPaintPricePerSqM", 38.0),
                doorUnitPrice = JsonUtil.Dbl(bd, "doorUnitPrice", 850.0),
                windowUnitPrice = JsonUtil.Dbl(bd, "windowUnitPrice", 680.0),
                floorWastePercent = JsonUtil.Int(bd, "floorWastePercent", 10),
                paintCoats = JsonUtil.Int(bd, "paintCoats", 2),
                paintCoverageSqMPerLiter = JsonUtil.Dbl(bd, "paintCoverageSqMPerLiter", 10.0)
            };
            var cip = JsonUtil.Dict(bd, "customItemPrices");
            if (cip != null) {
                foreach (var kv in cip) {
                    p.budget.customItemPrices[kv.Key] = JsonUtil.Dbl(cip, kv.Key, 0.0);
                }
            }
        }

        if (p.levels.Count == 0) {
            p.levels.Add(new Level { id = p.id + "_lvl0", name = "Térreo", heightM = p.heightM });
        }
        if(p.levels.All(level=>level.items.Count==0) && p.items.Count>0)
            p.Floor().items=ParseItems(JsonUtil.List(raw,"items"));
        p.Floor();
        return p;
    }

    public string Backup() {
        Plan p = Read(Json());
        if (!p.Valid() || p.Floor().walls.Count == 0) throw new Exception("Feche o contorno antes de salvar.");
        p.ValidateOpenings();
        p.updatedAtMillis = JsonUtil.EpochMs();
        double left = p.outline.Min(a => a.x), top = p.outline.Min(a => a.z);
        p.widthM = p.outline.Max(a => a.x) - left;
        p.depthM = p.outline.Max(a => a.z) - top;
        double cx = left + p.widthM / 2.0, cz = top + p.depthM / 2.0;
        foreach (XY pt in p.outline) { pt.x -= cx; pt.z -= cz; }
        foreach (Level lvl in p.levels) {
            foreach (Wall w in lvl.walls) { w.x1 -= cx; w.z1 -= cz; w.x2 -= cx; w.z2 -= cz; }
            foreach (Dimension d in lvl.dimensions) { d.x1 -= cx; d.z1 -= cz; d.x2 -= cx; d.z2 -= cz; }
            foreach (PlanLabel lb in lvl.labels) { lb.x -= cx; lb.z -= cz; }
            foreach (PlacedItem it in lvl.items) { it.x -= cx; it.z -= cz; }
        }
        foreach (PlacedItem it in p.items) { it.x -= cx; it.z -= cz; }
        return p.Json();
    }

    public static Plan Import(string json) {
        var raw = JsonUtil.Make().Deserialize<Dictionary<string, object>>(json);
        if (raw == null) throw new Exception("Arquivo JSON inválido.");

        // Support importing Android SavedAppState (khbuilder_state.json) by reading active or first project
        var projectsList = JsonUtil.List(raw, "projects");
        if (projectsList != null && projectsList.Count > 0 && !raw.ContainsKey("levels")) {
            string activeId = JsonUtil.Str(raw, "activeProjectId", null);
            Dictionary<string, object> chosen = null;
            foreach (object o in projectsList) {
                var pd = o as Dictionary<string, object>;
                if (pd == null) continue;
                if (chosen == null) chosen = pd;
                if (!string.IsNullOrEmpty(activeId) && JsonUtil.Str(pd, "id", "") == activeId) {
                    chosen = pd; break;
                }
            }
            if (chosen == null) throw new Exception("Backup Android sem projetos válidos.");
            raw = chosen;
        }

        Plan p = FromDict(raw);
        if (p.outline.Count > 1500) throw new Exception("Contorno grande demais (máximo 1500 cantos).");
        if (p.outline.Count == 0 && p.widthM > 0.0 && p.depthM > 0.0) {
            double x = p.widthM / 2.0, z = p.depthM / 2.0;
            foreach (Point pt in new[] { new Point(-x, -z), new Point(x, -z), new Point(x, z), new Point(-x, z) }) {
                p.outline.Add(XY.From(pt));
            }
        }
        if (p.levels.Count == 0) p.levels.Add(new Level { id = p.id + "_lvl0", name = "Térreo", heightM = p.heightM });
        if (p.Floor().walls.Count == 0 && p.widthM > 0.0 && p.depthM > 0.0 && p.outline.Count >= 3) {
            p.Close();
        }
        if (!p.Valid() || p.Floor().walls.Count == 0 || p.outline.Any(v => Math.Abs(v.x) > 1000.0 || Math.Abs(v.z) > 1000.0)) {
            throw new Exception("Contorno inválido ou projeto sem paredes.");
        }
        foreach (Level lvl in p.levels) {
            if (lvl.walls.Count == 0) continue;
            foreach (Opening o in lvl.openings) {
                OpeningSpec spec = Styles.OpeningByCode(o.type) ?? Styles.Openings[0];
                if (o.widthM <= 0.01) o.widthM = spec.widthM;
                if (o.heightM <= 0.01) o.heightM = spec.heightM;
                if (!o.Door() && o.elevationM <= 0.001) o.elevationM = spec.elevationM;
                if (o.t <= 0.0001 || o.t >= 0.9999) o.t = 0.5;
            }
        }
        p.SyncBoundsFromOutline();
        return p;
    }

    public static List<Dictionary<string, object>> PeekStateProjects(string json) {
        var result = new List<Dictionary<string, object>>();
        var raw = JsonUtil.Make().Deserialize<Dictionary<string, object>>(json);
        if (raw == null) return result;
        var list = JsonUtil.List(raw, "projects");
        if (list == null || raw.ContainsKey("levels")) return result;
        foreach (object o in list) {
            var d = o as Dictionary<string, object>;
            if (d != null) result.Add(d);
        }
        return result;
    }
}
