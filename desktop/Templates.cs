using System;
using System.Collections.Generic;
using System.Windows;

public class PropertyTemplate {
    public string code, titlePt, subtitlePt;
    public double widthM, depthM, heightM;
    public PropertyTemplate(string c, string t, string s, double w, double d, double h) {
        code = c; titlePt = t; subtitlePt = s; widthM = w; depthM = d; heightM = h;
    }
}

public static class Templates {
    public static readonly PropertyTemplate[] All = new[] {
        new PropertyTemplate("EMPTY_ROOM", "Ambiente Livre", "5,0 × 4,6 m · 4 paredes externas prontas", 5.0, 4.6, 2.7),
        new PropertyTemplate("STUDIO_LOFT", "Studio / Loft", "7,0 × 5,5 m · living integrado + banho", 7.0, 5.5, 2.8),
        new PropertyTemplate("HOUSE_2BR", "Casa 2 Quartos", "10,0 × 7,5 m · sala, cozinha, 2Q e WC", 10.0, 7.5, 2.8),
        new PropertyTemplate("RESIDENCE_3BR", "Residência 3 Suítes", "12,5 × 9,0 m · living amplo + 3 dorm.", 12.5, 9.0, 2.9),
        new PropertyTemplate("COMMERCIAL_OFFICE", "Sala Comercial", "9,0 × 6,5 m · recepção, reunião e WC", 9.0, 6.5, 3.0)
    };

    static string Wid(string p, string tag) { return p + "_w_" + tag; }
    static string Oid(string p, string tag) { return p + "_op_" + tag; }
    static string Lid(string p, string tag) { return p + "_lbl_" + tag; }

    static Wall Seg(string id, double x1, double z1, double x2, double z2, double thick, double h) {
        return new Wall { id = id, x1 = x1, z1 = z1, x2 = x2, z2 = z2, thickness = thick, height = h };
    }

    static Opening Op(string id, string wallId, string type, double t) {
        OpeningSpec s = Styles.OpeningByCode(type) ?? Styles.Openings[0];
        return new Opening {
            id = id, wallId = wallId, type = s.code, t = t,
            widthM = s.widthM, heightM = s.heightM, elevationM = s.elevationM
        };
    }

    static PlanLabel Lbl(string id, string text, double x, double z) {
        return new PlanLabel { id = id, text = text, x = x, z = z };
    }

    public static Plan Build(string code) {
        PropertyTemplate tpl = null;
        foreach (PropertyTemplate t in All) if (t.code == code) { tpl = t; break; }
        if (tpl == null) tpl = All[0];

        string prefix = "tpl_" + Guid.NewGuid().ToString("N").Substring(0, 6);
        double hw = tpl.widthM * 0.5;
        double hd = tpl.depthM * 0.5;
        double h = tpl.heightM;

        var lvl = new Level {
            id = prefix + "_lvl0",
            name = "Térreo",
            elevationM = 0.0,
            heightM = h
        };
        lvl.walls.Add(Seg(Wid(prefix, "n"), -hw, -hd, hw, -hd, 0.16, h));
        lvl.walls.Add(Seg(Wid(prefix, "e"), hw, -hd, hw, hd, 0.16, h));
        lvl.walls.Add(Seg(Wid(prefix, "s"), hw, hd, -hw, hd, 0.16, h));
        lvl.walls.Add(Seg(Wid(prefix, "w"), -hw, hd, -hw, -hd, 0.16, h));

        if (tpl.code == "EMPTY_ROOM") {
            lvl.openings.Add(Op(Oid(prefix, "d_main"), Wid(prefix, "s"), "DOOR", 0.5));
            lvl.openings.Add(Op(Oid(prefix, "w_n"), Wid(prefix, "n"), "WINDOW", 0.5));
        } else if (tpl.code == "STUDIO_LOFT") {
            double bathX = hw - 2.2, bathZ = -hd + 2.4;
            lvl.walls.Add(Seg(Wid(prefix, "b_v"), bathX, -hd, bathX, bathZ, 0.12, h));
            lvl.walls.Add(Seg(Wid(prefix, "b_h"), bathX, bathZ, hw, bathZ, 0.12, h));
            lvl.openings.Add(Op(Oid(prefix, "d_entry"), Wid(prefix, "s"), "DOOR", 0.65));
            lvl.openings.Add(Op(Oid(prefix, "d_bath"), Wid(prefix, "b_v"), "DOOR", 0.72));
            lvl.openings.Add(Op(Oid(prefix, "w_liv"), Wid(prefix, "w"), "WIDE_WINDOW", 0.5));
            lvl.openings.Add(Op(Oid(prefix, "w_bath"), Wid(prefix, "n"), "WINDOW", 0.85));
            lvl.labels.Add(Lbl(Lid(prefix, "living"), "Living / Dorm.", -1.1, 0.2));
            lvl.labels.Add(Lbl(Lid(prefix, "bath"), "Banheiro", bathX + 1.1, -hd + 1.2));
            lvl.labels.Add(Lbl(Lid(prefix, "kit"), "Cozinha", 1.8, 1.3));
        } else if (tpl.code == "HOUSE_2BR") {
            double splitX = -hw + 4.0, bathX = hw - 2.6, bathZ = -hd + 2.4;
            lvl.walls.Add(Seg(Wid(prefix, "div_v"), splitX, -hd, splitX, hd, 0.14, h));
            lvl.walls.Add(Seg(Wid(prefix, "br_div"), -hw, 0.0, splitX, 0.0, 0.12, h));
            lvl.walls.Add(Seg(Wid(prefix, "wc_v"), bathX, -hd, bathX, bathZ, 0.12, h));
            lvl.walls.Add(Seg(Wid(prefix, "wc_h"), bathX, bathZ, hw, bathZ, 0.12, h));
            lvl.openings.Add(Op(Oid(prefix, "d_entry"), Wid(prefix, "s"), "DOOR", 0.35));
            lvl.openings.Add(Op(Oid(prefix, "d_br1"), Wid(prefix, "div_v"), "DOOR", 0.25));
            lvl.openings.Add(Op(Oid(prefix, "d_br2"), Wid(prefix, "div_v"), "DOOR", 0.75));
            lvl.openings.Add(Op(Oid(prefix, "d_wc"), Wid(prefix, "wc_h"), "DOOR", 0.45));
            lvl.openings.Add(Op(Oid(prefix, "w_br1"), Wid(prefix, "w"), "WINDOW", 0.75));
            lvl.openings.Add(Op(Oid(prefix, "w_br2"), Wid(prefix, "w"), "WINDOW", 0.25));
            lvl.openings.Add(Op(Oid(prefix, "w_liv"), Wid(prefix, "e"), "WIDE_WINDOW", 0.65));
            lvl.openings.Add(Op(Oid(prefix, "w_kit"), Wid(prefix, "n"), "WINDOW", 0.55));
            lvl.labels.Add(Lbl(Lid(prefix, "br1"), "Quarto 1", -hw + 2.0, -hd + 1.9));
            lvl.labels.Add(Lbl(Lid(prefix, "br2"), "Quarto 2", -hw + 2.0, hd - 1.9));
            lvl.labels.Add(Lbl(Lid(prefix, "wc"), "Banho", bathX + 1.3, -hd + 1.2));
            lvl.labels.Add(Lbl(Lid(prefix, "liv"), "Sala / Cozinha", splitX + 2.6, 1.3));
        } else if (tpl.code == "RESIDENCE_3BR") {
            double wingX = -hw + 4.4, kitZ = -hd + 3.4, wcX = hw - 2.4;
            lvl.walls.Add(Seg(Wid(prefix, "wing"), wingX, -hd, wingX, hd, 0.14, h));
            lvl.walls.Add(Seg(Wid(prefix, "r1"), -hw, -hd + 3.0, wingX, -hd + 3.0, 0.12, h));
            lvl.walls.Add(Seg(Wid(prefix, "r2"), -hw, -hd + 6.0, wingX, -hd + 6.0, 0.12, h));
            lvl.walls.Add(Seg(Wid(prefix, "kit"), wingX + 2.0, kitZ, hw, kitZ, 0.12, h));
            lvl.walls.Add(Seg(Wid(prefix, "wc"), wcX, -hd, wcX, kitZ, 0.12, h));
            lvl.openings.Add(Op(Oid(prefix, "d_main"), Wid(prefix, "s"), "DOUBLE_DOOR", 0.35));
            lvl.openings.Add(Op(Oid(prefix, "d_r1"), Wid(prefix, "wing"), "DOOR", 0.2));
            lvl.openings.Add(Op(Oid(prefix, "d_r2"), Wid(prefix, "wing"), "DOOR", 0.5));
            lvl.openings.Add(Op(Oid(prefix, "d_r3"), Wid(prefix, "wing"), "DOOR", 0.8));
            lvl.openings.Add(Op(Oid(prefix, "d_wc"), Wid(prefix, "wc"), "DOOR", 0.72));
            lvl.openings.Add(Op(Oid(prefix, "w_r1"), Wid(prefix, "w"), "WINDOW", 0.83));
            lvl.openings.Add(Op(Oid(prefix, "w_r2"), Wid(prefix, "w"), "WINDOW", 0.5));
            lvl.openings.Add(Op(Oid(prefix, "w_r3"), Wid(prefix, "w"), "WINDOW", 0.17));
            lvl.openings.Add(Op(Oid(prefix, "w_liv"), Wid(prefix, "e"), "WIDE_WINDOW", 0.65));
            lvl.openings.Add(Op(Oid(prefix, "w_kit"), Wid(prefix, "n"), "WINDOW", 0.62));
            lvl.labels.Add(Lbl(Lid(prefix, "s1"), "Suíte Master", -hw + 2.2, -hd + 1.5));
            lvl.labels.Add(Lbl(Lid(prefix, "s2"), "Dormitório 2", -hw + 2.2, -hd + 4.5));
            lvl.labels.Add(Lbl(Lid(prefix, "s3"), "Dormitório 3", -hw + 2.2, -hd + 7.5));
            lvl.labels.Add(Lbl(Lid(prefix, "kit"), "Cozinha Gourmet", wingX + 2.6, -hd + 1.7));
            lvl.labels.Add(Lbl(Lid(prefix, "wc"), "Banho", wcX + 1.2, -hd + 1.7));
            lvl.labels.Add(Lbl(Lid(prefix, "liv"), "Living Integrado", wingX + 4.0, 1.8));
        } else if (tpl.code == "COMMERCIAL_OFFICE") {
            double meetZ = 0.3, wcX = hw - 2.2, wcZ = hd - 2.2;
            lvl.walls.Add(Seg(Wid(prefix, "mid_h"), -hw, meetZ, 1.2, meetZ, 0.12, h));
            lvl.walls.Add(Seg(Wid(prefix, "mid_v"), -0.3, -hd, -0.3, meetZ, 0.12, h));
            lvl.walls.Add(Seg(Wid(prefix, "wc_v"), wcX, wcZ, wcX, hd, 0.12, h));
            lvl.walls.Add(Seg(Wid(prefix, "wc_h"), wcX, wcZ, hw, wcZ, 0.12, h));
            lvl.openings.Add(Op(Oid(prefix, "d_entry"), Wid(prefix, "s"), "DOUBLE_DOOR", 0.65));
            lvl.openings.Add(Op(Oid(prefix, "d_meet"), Wid(prefix, "mid_h"), "DOOR", 0.42));
            lvl.openings.Add(Op(Oid(prefix, "d_dir"), Wid(prefix, "mid_h"), "DOOR", 0.85));
            lvl.openings.Add(Op(Oid(prefix, "d_wc"), Wid(prefix, "wc_h"), "DOOR", 0.45));
            lvl.openings.Add(Op(Oid(prefix, "w_f"), Wid(prefix, "n"), "WIDE_WINDOW", 0.5));
            lvl.openings.Add(Op(Oid(prefix, "w_e"), Wid(prefix, "e"), "WIDE_WINDOW", 0.3));
            lvl.labels.Add(Lbl(Lid(prefix, "rec"), "Recepção", -1.2, 1.8));
            lvl.labels.Add(Lbl(Lid(prefix, "meet"), "Sala de Reunião", -hw + 2.1, -hd + 1.8));
            lvl.labels.Add(Lbl(Lid(prefix, "dir"), "Diretoria", 2.0, -hd + 1.8));
            lvl.labels.Add(Lbl(Lid(prefix, "wc"), "WC", wcX + 1.1, wcZ + 1.1));
        }

        var plan = new Plan {
            id = prefix,
            name = tpl.titlePt,
            widthM = tpl.widthM,
            depthM = tpl.depthM,
            heightM = h,
            activeLevelId = lvl.id,
            outline = new List<XY> {
                XY.From(new Point(-hw, -hd)),
                XY.From(new Point(hw, -hd)),
                XY.From(new Point(hw, hd)),
                XY.From(new Point(-hw, hd))
            },
            levels = new List<Level> { lvl }
        };
        return plan;
    }
}
