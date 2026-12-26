using System;
using System.Collections.Generic;
using System.Globalization;
using System.Linq;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;

public partial class Studio {
    double? inferX, inferZ;
    bool snappedCorner;
    string selectedWallId, selectedOpeningId, selectedDimId, selectedLabelId;

    Point Screen(Point p) {
        return new Point(ActualWidth / 2.0 + pan.X + p.X * scale, ActualHeight / 2.0 + pan.Y + p.Y * scale);
    }

    Point World(Point s) {
        return new Point((s.X - ActualWidth / 2.0 - pan.X) / scale, (s.Y - ActualHeight / 2.0 - pan.Y) / scale);
    }

    Point Snap(Point s) {
        inferX = null; inferZ = null; snappedCorner = false;
        Point p = World(s);
        if (Get<CheckBox>("Snap").IsChecked == true) {
            p = new Point(Math.Round(p.X * 4.0) / 4.0, Math.Round(p.Y * 4.0) / 4.0);
        }

        // Collect all snap vertices (outline corners + active level wall endpoints)
        var verts = new List<Point>();
        foreach (XY v in plan.outline) verts.Add(v.Value());
        Level f = plan.Floor();
        foreach (Wall w in f.walls) { verts.Add(w.A()); verts.Add(w.B()); }

        // Endpoint magnetic snap
        double bestDist = 11.0;
        foreach (Point v in verts) {
            double d = (Screen(v) - s).Length;
            if (d < bestDist) {
                bestDist = d;
                p = v;
                snappedCorner = true;
            }
        }

        // SketchUp-style axis inference alignment
        if (!snappedCorner && Get<CheckBox>("Inference").IsChecked == true) {
            double thrWorld = 8.0 / Math.Max(1.0, scale);
            double bestX = thrWorld, bestZ = thrWorld;
            foreach (Point v in verts) {
                if (anchor != null && (v - anchor.Value).Length < 0.005) continue;
                double dx = Math.Abs(v.X - p.X);
                if (dx < bestX) { bestX = dx; inferX = v.X; }
                double dz = Math.Abs(v.Y - p.Y);
                if (dz < bestZ) { bestZ = dz; inferZ = v.Y; }
            }
            if (inferX != null) p = new Point(inferX.Value, p.Y);
            if (inferZ != null) p = new Point(p.X, inferZ.Value);
        }
        return p;
    }

    void ClearSelection() {
        selectedWallId = null;
        selectedOpeningId = null;
        selectedDimId = null;
        selectedLabelId = null;
    }

    bool TrySelectAt(Point raw, Level f) {
        // Check labels first
        foreach (PlanLabel lb in f.labels) {
            if ((Screen(new Point(lb.x, lb.z)) - Screen(raw)).Length < 28.0) {
                ClearSelection(); selectedLabelId = lb.id; return true;
            }
        }
        // Check dimensions
        foreach (Dimension dim in f.dimensions) {
            Point a = new Point(dim.x1, dim.z1), b = new Point(dim.x2, dim.z2);
            Vector v = Normal(a, b) * dim.offsetM;
            double u;
            if (Plan.Near(raw, a + v, b + v, out u) * scale < 12.0) {
                ClearSelection(); selectedDimId = dim.id; return true;
            }
        }
        // Check openings and walls
        double t = 0.0, nearest = 15.0 / Math.Max(1.0, scale);
        Wall hit = null;
        foreach (Wall w in f.walls) {
            double u;
            double d = Plan.Near(raw, w.A(), w.B(), out u);
            if (d < nearest) { nearest = d; t = u; hit = w; }
        }
        if (hit != null) {
            double wLen = hit.Length();
            Opening op = f.openings.FirstOrDefault(o => o.wallId == hit.id && Math.Abs(o.t - t) * wLen < o.widthM / 2.0 + 0.06);
            ClearSelection();
            if (op != null) selectedOpeningId = op.id;
            else selectedWallId = hit.id;
            return true;
        }
        ClearSelection();
        return false;
    }

    void Down(object sender, MouseButtonEventArgs e) {
        last = e.GetPosition(stage);
        Keyboard.ClearFocus();
        if (orbit || e.ChangedButton != MouseButton.Left) {
            panning = true;
            stage.CaptureMouse();
            return;
        }
        Point p = Snap(last);
        Point raw = World(last);
        string before = plan.Json();
        Level f = plan.Floor();

        if (pendingItem != null) { PlaceFurniture(p); return; }
        if (mode == "Selecionar" || mode == "Remover") {
            var hitItem = f.items.LastOrDefault(it => ContainsItem(it, raw));
            if (hitItem != null) { Safe(delegate { EditItem(hitItem, mode == "Remover"); }); return; }
        }
        if (mode == "Selecionar" || mode == "Altura") {
            bool hit = TrySelectAt(raw, f);
            if (mode == "Altura" && selectedWallId != null) {
                Wall sw = f.walls.FirstOrDefault(w => w.id == selectedWallId);
                if (sw != null) Hint("Parede selecionada (" + sw.Length().ToString("N2", Styles.PtBr) + " m). Ajuste altura e espessura no Inspetor à direita.");
            } else if (!hit) {
                Hint("Nenhum elemento nesse ponto.");
            }
            UpdateInspector();
            InvalidateVisual();
            return;
        }

        if (mode == "Mover canto") {
            for (int i = 0; i < plan.outline.Count; i++) {
                if ((Screen(plan.P(i)) - last).Length < 14.0) {
                    drag = i; dragState = before; stage.CaptureMouse(); return;
                }
            }
            // Allow clicking to inspect while in Mover canto
            TrySelectAt(raw, f);
            UpdateInspector();
            InvalidateVisual();
            return;
        }

        if (!closed) {
            if (mode == "Contorno") {
                if (plan.outline.Count > 2 && (Screen(plan.P(0)) - last).Length < 13.0) {
                    Safe(Finish); return;
                }
                if (!plan.outline.Any(a => (a.Value() - p).Length < 0.01)) {
                    plan.outline.Add(XY.From(p));
                    Commit(before, "Canto marcado");
                }
            } else if (mode == "Retângulo") {
                if (anchor == null) { anchor = p; InvalidateVisual(); return; }
                Point a = anchor.Value; anchor = null;
                double w = Math.Abs(p.X - a.X), d = Math.Abs(p.Y - a.Y);
                if (w < 0.8 || d < 0.8) { Hint("O retângulo precisa ter pelo menos 0,80 × 0,80 m."); return; }
                double l = Math.Min(a.X, p.X), r = Math.Max(a.X, p.X);
                double t = Math.Min(a.Y, p.Y), b = Math.Max(a.Y, p.Y);
                plan.outline.Clear();
                plan.outline.Add(XY.From(new Point(l, t)));
                plan.outline.Add(XY.From(new Point(r, t)));
                plan.outline.Add(XY.From(new Point(r, b)));
                plan.outline.Add(XY.From(new Point(l, b)));
                plan.Close();
                closed = true;
                Commit(before, "Retângulo fechado");
                Tool("Selecionar");
            }
            return;
        }

        if (mode == "Retângulo") {
            if (anchor == null) { anchor = p; InvalidateVisual(); return; }
            Point a = anchor.Value; anchor = null;
            double w = Math.Abs(p.X - a.X), d = Math.Abs(p.Y - a.Y);
            if (w < 0.8 || d < 0.8) { Hint("Use pelo menos 0,80 m em cada lado do cômodo."); return; }
            double cx = (a.X + p.X) * 0.5, cz = (a.Y + p.Y) * 0.5;
            plan.AddRectRoom(cx, cz, w, d, 0.14, plan.heightM, Get<CheckBox>("Dims").IsChecked == true, "");
            Commit(before, "Cômodo retangular");
            return;
        }

        if (mode == "Parede" || mode == "Cota") {
            if (anchor == null) { anchor = p; InvalidateVisual(); return; }
            Point a = anchor.Value; anchor = null;
            if ((a - p).Length < 0.25) { Hint("Escolha pontos separados por pelo menos 25 cm."); return; }
            if (mode == "Cota") {
                f.dimensions.Add(new Dimension {
                    id = "dim_" + Guid.NewGuid().ToString("N").Substring(0, 8),
                    x1 = a.X, z1 = a.Y, x2 = p.X, z2 = p.Y,
                    offsetM = 0.35, unit = ActiveUnit()
                });
                Commit(before, "Cota adicionada");
            } else {
                Wall nw = Wall.Make(a, p, plan.heightM, 0.14);
                f.walls.Add(nw);
                ClearSelection(); selectedWallId = nw.id;
                Commit(before, "Parede adicionada");
            }
            return;
        }

        if (mode == "Rótulo") {
            string txt = PromptText("Novo rótulo de ambiente", "Nome do ambiente (ex.: Sala, Suíte 1):", "Ambiente");
            if (string.IsNullOrWhiteSpace(txt)) return;
            var nl = new PlanLabel {
                id = "lbl_" + Guid.NewGuid().ToString("N").Substring(0, 8),
                text = txt.Trim(), x = p.X, z = p.Y
            };
            f.labels.Add(nl);
            ClearSelection(); selectedLabelId = nl.id;
            Commit(before, "Rótulo inserido");
            return;
        }

        if (mode == "Remover") {
            DeleteAt(raw, f, before);
            return;
        }

        // Opening placement (DOOR, DOUBLE_DOOR, SLIDING_DOOR, WINDOW, WIDE_WINDOW)
        string opCode = ToolOpeningCode(mode);
        if (opCode != null) {
            double t = 0.0, nearest = 15.0 / Math.Max(1.0, scale);
            Wall hit = null;
            foreach (Wall w in f.walls) {
                double u;
                double d = Plan.Near(raw, w.A(), w.B(), out u);
                if (d < nearest) { nearest = d; t = u; hit = w; }
            }
            if (hit == null) { Hint("Clique sobre uma parede para inserir."); return; }
            Opening op = Opening.Create(hit.id, opCode, t);
            string err = plan.OpeningError(f, op);
            if (err != null) { Hint(err); return; }
            f.openings.Add(op);
            ClearSelection(); selectedOpeningId = op.id;
            Commit(before, op.LabelPt() + " inserida");
        }
    }

    void DeleteAt(Point raw, Level f, string before) {
        foreach (PlanLabel lb in f.labels.ToArray()) {
            if ((Screen(new Point(lb.x, lb.z)) - Screen(raw)).Length < 28.0) {
                f.labels.Remove(lb);
                if (selectedLabelId == lb.id) selectedLabelId = null;
                Commit(before, "Rótulo removido");
                return;
            }
        }
        foreach (Dimension dim in f.dimensions.ToArray()) {
            Point a = new Point(dim.x1, dim.z1), b = new Point(dim.x2, dim.z2);
            Vector v = Normal(a, b) * dim.offsetM; double u;
            if (Plan.Near(raw, a + v, b + v, out u) * scale < 12.0) {
                f.dimensions.Remove(dim);
                if (selectedDimId == dim.id) selectedDimId = null;
                Commit(before, "Cota removida");
                return;
            }
        }
        double t = 0.0, nearest = 15.0 / Math.Max(1.0, scale);
        Wall hit = null;
        foreach (Wall w in f.walls) {
            double u; double d = Plan.Near(raw, w.A(), w.B(), out u);
            if (d < nearest) { nearest = d; t = u; hit = w; }
        }
        if (hit == null) { Hint("Clique sobre um vão, cota, rótulo ou divisória."); return; }
        Opening op = f.openings.FirstOrDefault(o => o.wallId == hit.id && Math.Abs(o.t - t) * hit.Length() < o.widthM / 2.0 + 0.06);
        if (op != null) {
            f.openings.Remove(op);
            if (selectedOpeningId == op.id) selectedOpeningId = null;
            Commit(before, "Vão removido");
        } else if (!plan.IsPerimeterWall(hit)) {
            f.openings.RemoveAll(o => o.wallId == hit.id);
            f.walls.Remove(hit);
            if (selectedWallId == hit.id) selectedWallId = null;
            Commit(before, "Parede removida");
        } else {
            Hint("Para alterar o perímetro externo use Mover canto.");
        }
    }

    void DeleteSelected() {
        Level f = plan.Floor();
        string before = plan.Json();
        if (selectedOpeningId != null) {
            f.openings.RemoveAll(o => o.id == selectedOpeningId);
            selectedOpeningId = null; Commit(before, "Vão removido");
        } else if (selectedDimId != null) {
            f.dimensions.RemoveAll(d => d.id == selectedDimId);
            selectedDimId = null; Commit(before, "Cota removida");
        } else if (selectedLabelId != null) {
            f.labels.RemoveAll(l => l.id == selectedLabelId);
            selectedLabelId = null; Commit(before, "Rótulo removido");
        } else if (selectedWallId != null) {
            Wall w = f.walls.FirstOrDefault(x => x.id == selectedWallId);
            if (w != null && !plan.IsPerimeterWall(w)) {
                f.openings.RemoveAll(o => o.wallId == w.id);
                f.walls.Remove(w);
                selectedWallId = null; Commit(before, "Parede removida");
            } else {
                Hint("Para alterar o perímetro externo use Mover canto.");
            }
        }
    }

    static string ToolOpeningCode(string toolName) {
        if (toolName == "Porta") return "DOOR";
        if (toolName == "Porta Dupla") return "DOUBLE_DOOR";
        if (toolName == "Porta Correr") return "SLIDING_DOOR";
        if (toolName == "Janela") return "WINDOW";
        if (toolName == "Janela Ampla") return "WIDE_WINDOW";
        return null;
    }

    void Move(object sender, MouseEventArgs e) {
        Point at = e.GetPosition(stage);
        Vector d = at - last;
        last = at;
        if (panning) {
            if (orbit) {
                yaw += d.X * 0.011;
                tilt = Math.Max(0.08, Math.Min(1.52, tilt + d.Y * 0.010));
                Camera();
            } else {
                pan += d;
                InvalidateVisual();
            }
            return;
        }
        if (orbit) return;

        cursor = Snap(at);
        if (drag >= 0) {
            Point raw = World(at);
            cursor = Get<CheckBox>("Snap").IsChecked == true
                ? new Point(Math.Round(raw.X * 4.0) / 4.0, Math.Round(raw.Y * 4.0) / 4.0)
                : raw;
            plan.Move(drag, cursor);
        }

        // Live SketchUp-style VCB readout
        string vcb;
        if (mode == "Retângulo" && anchor != null) {
            double w = Math.Abs(cursor.X - anchor.Value.X);
            double dp = Math.Abs(cursor.Y - anchor.Value.Y);
            vcb = string.Format(Styles.PtBr, "{0:N2} × {1:N2} m  ·  {2:N2} m²", w, dp, w * dp);
        } else if ((mode == "Parede" || mode == "Cota") && anchor != null) {
            Vector v = cursor - anchor.Value;
            double ang = Math.Atan2(v.Y, v.X) * 180.0 / Math.PI;
            vcb = string.Format(Styles.PtBr, "{0:N2} m  ·  {1:0}°", v.Length, ang);
        } else if (!closed && plan.outline.Count > 0 && mode == "Contorno") {
            Vector v = cursor - plan.P(plan.outline.Count - 1);
            vcb = string.Format(Styles.PtBr, "{0:N2} m  ·  X {1:N2}  Z {2:N2}", v.Length, cursor.X, cursor.Y);
        } else {
            vcb = string.Format(Styles.PtBr, "X {0:N2} m   Z {1:N2} m", cursor.X, cursor.Y);
        }
        Get<TextBlock>("ScaleInfo").Text = vcb;
        InvalidateVisual();
    }

    void Up(object sender, MouseButtonEventArgs e) {
        panning = false;
        stage.ReleaseMouseCapture();
        if (drag >= 0) {
            drag = -1;
            Commit(dragState, "Canto movido");
        }
    }

    static Vector Normal(Point a, Point b) {
        Vector d = b - a;
        return new Vector(-d.Y, d.X) / Math.Max(1e-6, d.Length);
    }

    static Brush WithAlpha(string hex, byte alpha) {
        var c = (Color)ColorConverter.ConvertFromString(hex);
        c.A = alpha;
        var b = new SolidColorBrush(c);
        b.Freeze();
        return b;
    }

    static void PillLabel(DrawingContext dc, string s, Point p, Brush fill, Brush textBrush, Brush border, double size) {
        var ft = new FormattedText(s, Styles.PtBr, FlowDirection.LeftToRight, new Typeface("Segoe UI Semibold"), size, textBrush, 1.0);
        var r = new Rect(p.X - ft.Width / 2.0 - 6.0, p.Y - ft.Height / 2.0 - 2.5, ft.Width + 12.0, ft.Height + 5.0);
        dc.DrawRoundedRectangle(fill, border == null ? null : new Pen(border, 1.0), r, 4, 4);
        dc.DrawText(ft, new Point(p.X - ft.Width / 2.0, p.Y - ft.Height / 2.0));
    }

    static void Ruler(DrawingContext dc, Point a, Point b, double shift, string text, bool export, bool selected) {
        if ((a - b).Length < 0.001) return;
        Vector n = Normal(a, b);
        Vector offset = n * shift;
        Brush inkBrush = selected ? ColorOf("#E0B06A") : (export ? ColorOf("#105967") : ColorOf("#C0D0B8"));
        Brush extBrush = selected ? WithAlpha("#E0B06A", 180) : (export ? WithAlpha("#105967", 150) : WithAlpha("#8F9991", 130));
        Brush bgPill = export ? (selected ? ColorOf("#FFE4CC") : ColorOf("#F7FCFB")) : (selected ? ColorOf("#312614") : ColorOf("#151B17"));
        Brush borderPill = selected ? ColorOf("#E0B06A") : (export ? ColorOf("#B7D5D9") : ColorOf("#303A32"));
        var pen = new Pen(inkBrush, selected ? 1.8 : 1.15);
        var extPen = new Pen(extBrush, 0.9);
        Vector tick = new Vector(n.Y - n.X, -n.X - n.Y) * 3.0;

        dc.DrawLine(extPen, a, a + offset);
        dc.DrawLine(extPen, b, b + offset);
        a += offset; b += offset;
        dc.DrawLine(pen, a, b);
        dc.DrawLine(pen, a - tick, a + tick);
        dc.DrawLine(pen, b - tick, b + tick);

        Point mid = a + (b - a) * 0.5;
        double angle = Math.Atan2(b.Y - a.Y, b.X - a.X) * 180.0 / Math.PI;
        if (angle >= 89.99) angle -= 180.0;
        if (angle < -90.01) angle += 180.0;
        dc.PushTransform(new RotateTransform(angle, mid.X, mid.Y));
        double push = (a - b).Length < 68.0 ? -14.0 : 0.0;
        PillLabel(dc, text, mid + new Vector(0, push), bgPill, inkBrush, borderPill, 11.5);
        dc.Pop();
    }

    void DrawCompass(DrawingContext dc, bool export) {
        double cx = ActualWidth - 46.0, cy = 46.0, r = 24.0;
        if (cx < 80.0 || ActualHeight < 100.0) return;
        Brush bg = export ? WithAlpha("#FFFFFF", 230) : WithAlpha("#151B17", 220);
        Brush stroke = export ? ColorOf("#303A32") : ColorOf("#465246");
        dc.DrawEllipse(bg, new Pen(stroke, 1.2), new Point(cx, cy), r, r);

        dc.PushTransform(new RotateTransform(plan.compassAngleDeg, cx, cy));
        var north = new StreamGeometry();
        using (var gc = north.Open()) {
            gc.BeginFigure(new Point(cx, cy - r + 5.0), true, true);
            gc.LineTo(new Point(cx - 5.0, cy), true, false);
            gc.LineTo(new Point(cx + 5.0, cy), true, false);
        }
        dc.DrawGeometry(ColorOf("#E08675"), null, north);
        var south = new StreamGeometry();
        using (var gc = south.Open()) {
            gc.BeginFigure(new Point(cx, cy + r - 5.0), true, true);
            gc.LineTo(new Point(cx - 4.0, cy), true, false);
            gc.LineTo(new Point(cx + 4.0, cy), true, false);
        }
        dc.DrawGeometry(export ? ColorOf("#8F9991") : ColorOf("#465246"), null, south);
        dc.Pop();

        var ft = new FormattedText("N", Styles.PtBr, FlowDirection.LeftToRight, new Typeface("Segoe UI Bold"), 9.5, ColorOf("#E08675"), 1.0);
        dc.DrawText(ft, new Point(cx - ft.Width / 2.0, cy - r - 12.0));
    }

    protected override void OnRender(DrawingContext dc) { Draw(dc, false); }

    void Draw(DrawingContext dc, bool export) {
        Point origin = Screen(new Point());
        Level f = plan.Floor();

        // Background
        dc.DrawRectangle(export ? Brushes.White : ColorOf("#0B0C0C"), null, new Rect(RenderSize));

        if (!export) {
            double step = scale;
            while (step < 20.0) step *= 2.0;
            for (int i = 0; i < 2; i++) {
                var pen = new Pen(ColorOf(i == 0 ? "#141A15" : "#222B24"), 1.0);
                double span = i == 0 ? step / 4.0 : step;
                if (span < 6.0) continue;
                double sx = origin.X % span; if (sx < 0) sx += span;
                double sy = origin.Y % span; if (sy < 0) sy += span;
                for (double x = sx; x < ActualWidth; x += span) dc.DrawLine(pen, new Point(x, 0), new Point(x, ActualHeight));
                for (double z = sy; z < ActualHeight; z += span) dc.DrawLine(pen, new Point(0, z), new Point(ActualWidth, z));
            }
            // SketchUp Red (X) & Green (Z) origin axes
            dc.DrawLine(new Pen(WithAlpha("#C75850", 130), 1.2), new Point(0, origin.Y), new Point(ActualWidth, origin.Y));
            dc.DrawLine(new Pen(WithAlpha("#5A9B6A", 130), 1.2), new Point(origin.X, 0), new Point(origin.X, ActualHeight));
        }

        // Floor fill reflecting FloorStyle
        int n = plan.outline.Count;
        StyleSwatch flStyle = Styles.FloorByCode(plan.floorStyle);
        if (n >= 3) {
            var shape = new StreamGeometry();
            using (var c = shape.Open()) {
                c.BeginFigure(Screen(plan.P(0)), true, true);
                for (int i = 1; i < n; i++) c.LineTo(Screen(plan.P(i)), true, false);
            }
            dc.DrawGeometry(WithAlpha(flStyle.baseHex, export ? (byte)55 : (byte)42), null, shape);
        }

        foreach (var item in f.items) DrawItem(dc, item, export);
        // Walls & Openings
        Brush wallInk = export ? ColorOf("#141815") : ColorOf("#D8DDD6");
        Brush wallSel = ColorOf("#E0B06A");
        Brush openingCut = export ? Brushes.White : ColorOf("#121613");
        Brush doorInk = export ? ColorOf("#087569") : ColorOf("#8FC49E");
        Brush winInk = export ? ColorOf("#2C6E91") : ColorOf("#9AB9C9");

        foreach (Wall w in f.walls) {
            Point a = Screen(w.A()), b = Screen(w.B());
            double thickPx = Math.Max(3.5, w.thickness * scale);
            bool isSel = (w.id == selectedWallId);
            dc.DrawLine(new Pen(isSel ? wallSel : wallInk, thickPx) {
                StartLineCap = PenLineCap.Square, EndLineCap = PenLineCap.Square
            }, a, b);

            foreach (Opening o in f.openings.Where(q => q.wallId == w.id)) {
                Vector v = b - a;
                if (v.Length < 0.001) continue;
                Point center = a + v * o.t;
                v.Normalize();
                v *= scale * o.widthM;
                Point edge = center - v * 0.5;
                Point other = center + v * 0.5;
                bool opSel = (o.id == selectedOpeningId);

                dc.DrawLine(new Pen(openingCut, thickPx + 1.5), edge, other);
                if (opSel) {
                    dc.DrawLine(new Pen(wallSel, thickPx + 3.0), edge, other);
                    dc.DrawLine(new Pen(openingCut, thickPx - 1.0), edge, other);
                }

                if (o.type == "SLIDING_DOOR") {
                    Vector nOff = Normal(a, b) * Math.Max(2.5, thickPx * 0.22);
                    var sp = new Pen(opSel ? wallSel : doorInk, 2.0);
                    dc.DrawLine(sp, edge - nOff, center + v * 0.08 - nOff);
                    dc.DrawLine(sp, center - v * 0.08 + nOff, other + nOff);
                } else if (o.type == "DOUBLE_DOOR") {
                    var pen = new Pen(opSel ? wallSel : doorInk, 1.4);
                    Vector halfV = v * 0.5;
                    Vector side = Normal(a, b) * halfV.Length;
                    dc.DrawLine(pen, edge, edge + side);
                    dc.DrawLine(pen, other, other + side);
                    for (int k = 0; k < 12; k++) {
                        double r1 = k * Math.PI / 24.0, r2 = (k + 1) * Math.PI / 24.0;
                        dc.DrawLine(pen, edge + halfV * Math.Cos(r1) + side * Math.Sin(r1), edge + halfV * Math.Cos(r2) + side * Math.Sin(r2));
                        dc.DrawLine(pen, other - halfV * Math.Cos(r1) + side * Math.Sin(r1), other - halfV * Math.Cos(r2) + side * Math.Sin(r2));
                    }
                } else if (o.Door()) {
                    var pen = new Pen(opSel ? wallSel : doorInk, 1.4);
                    Vector side = Normal(a, b) * v.Length;
                    dc.DrawLine(pen, edge, edge + side);
                    for (int k = 0; k < 16; k++) {
                        double r1 = k * Math.PI / 32.0, r2 = (k + 1) * Math.PI / 32.0;
                        dc.DrawLine(pen, edge + v * Math.Cos(r1) + side * Math.Sin(r1), edge + v * Math.Cos(r2) + side * Math.Sin(r2));
                    }
                } else {
                    Vector gOff = Normal(a, b) * Math.Max(1.6, thickPx * 0.22);
                    var wp = new Pen(opSel ? wallSel : winInk, 1.8);
                    dc.DrawLine(wp, edge - gOff, other - gOff);
                    dc.DrawLine(wp, edge + gOff, other + gOff);
                }
            }
        }

        // Dimensions
        bool dims = Get<CheckBox>("Dims").IsChecked == true;
        string unit = ActiveUnit();
        double signed = 0.0;
        for (int i = 0; i < n; i++) signed += plan.P(i).X * plan.P(i + 1).Y - plan.P(i).Y * plan.P(i + 1).X;
        for (int i = 0; i < (closed ? n : n - 1); i++) {
            Point a = Screen(plan.P(i)), b = Screen(plan.P(i + 1));
            if (!closed) dc.DrawLine(new Pen(wallInk, 4.5), a, b);
            if (dims) Ruler(dc, a, b, signed < 0 ? 24 : -24, Styles.FormatDim((plan.P(i) - plan.P(i + 1)).Length, unit), export, false);
        }
        if (dims) {
            foreach (Dimension dim in f.dimensions) {
                Point a = new Point(dim.x1, dim.z1), b = new Point(dim.x2, dim.z2);
                Ruler(dc, Screen(a), Screen(b), dim.offsetM * scale, dim.FormatText(), export, dim.id == selectedDimId);
            }
        }

        // Room labels
        foreach (PlanLabel lb in f.labels) {
            bool lSel = (lb.id == selectedLabelId);
            Brush fill = export ? WithAlpha("#FFFFFF", 220) : (lSel ? ColorOf("#312614") : WithAlpha("#151B17", 215));
            Brush fg = export ? ColorOf("#141815") : (lSel ? ColorOf("#E0B06A") : ColorOf("#F0F1ED"));
            Brush bd = lSel ? ColorOf("#E0B06A") : (export ? ColorOf("#CBD2CE") : ColorOf("#303A32"));
            PillLabel(dc, lb.text, Screen(new Point(lb.x, lb.z)), fill, fg, bd, 11.5);
        }

        DrawCompass(dc, export);

        // Export architectural title block
        if (export) {
            double bw = Math.Min(ActualWidth - 36.0, 560.0);
            var block = new Rect((ActualWidth - bw) / 2.0, ActualHeight - 54.0, bw, 42.0);
            dc.DrawRoundedRectangle(ColorOf("#F4F6F4"), new Pen(ColorOf("#141815"), 1.2), block, 4, 4);
            string line1 = "KH ENGENHARIA  ·  " + plan.name + "  ·  " + f.name;
            string line2 = (string.IsNullOrWhiteSpace(plan.clientName) ? "" : "Cliente: " + plan.clientName + "  ·  ") +
                plan.Area().ToString("N2", Styles.PtBr) + " m²  ·  " + settings.creaNumber + "  ·  " + DateTime.Now.ToString("dd/MM/yyyy", Styles.PtBr);
            var t1 = new FormattedText(line1, Styles.PtBr, FlowDirection.LeftToRight, new Typeface("Segoe UI Bold"), 12.0, ColorOf("#141815"), 1.0);
            var t2 = new FormattedText(line2, Styles.PtBr, FlowDirection.LeftToRight, new Typeface("Segoe UI"), 10.0, ColorOf("#465246"), 1.0);
            dc.DrawText(t1, new Point(ActualWidth / 2.0 - t1.Width / 2.0, ActualHeight - 48.0));
            dc.DrawText(t2, new Point(ActualWidth / 2.0 - t2.Width / 2.0, ActualHeight - 30.0));
            return;
        }

        // Corner handles when outlining or moving corners
        if (!closed || mode == "Mover canto") {
            for (int i = 0; i < n; i++) {
                Point sp = Screen(plan.P(i));
                dc.DrawEllipse(ColorOf("#0B0C0C"), new Pen(i == 0 ? ColorOf("#E0B06A") : ColorOf("#C0D0B8"), 2.5), sp, i == 0 ? 7.0 : 5.0, i == 0 ? 7.0 : 5.0);
            }
        }

        // Inference dashed guides
        if (IsMouseOver && !panning) {
            if (inferX != null) {
                double sx = Screen(new Point(inferX.Value, 0)).X;
                dc.DrawLine(new Pen(WithAlpha("#C0D0B8", 110), 1.0) { DashStyle = DashStyles.Dash }, new Point(sx, 0), new Point(sx, ActualHeight));
            }
            if (inferZ != null) {
                double sz = Screen(new Point(0, inferZ.Value)).Y;
                dc.DrawLine(new Pen(WithAlpha("#C0D0B8", 110), 1.0) { DashStyle = DashStyles.Dash }, new Point(0, sz), new Point(ActualWidth, sz));
            }
            if (snappedCorner) {
                dc.DrawEllipse(null, new Pen(ColorOf("#8FC49E"), 2.0), Screen(cursor), 8.0, 8.0);
            }
        }

        // Ghost drafting preview
        if (IsMouseOver && !panning) {
            if (mode == "Retângulo" && anchor != null) {
                Point s1 = Screen(anchor.Value), s2 = Screen(cursor);
                var rect = new Rect(s1, s2);
                dc.DrawRectangle(WithAlpha("#C0D0B8", 35), new Pen(ColorOf("#C0D0B8"), 1.8) { DashStyle = DashStyles.Dash }, rect);
                double w = Math.Abs(cursor.X - anchor.Value.X), dp = Math.Abs(cursor.Y - anchor.Value.Y);
                PillLabel(dc, string.Format(Styles.PtBr, "{0:N2} × {1:N2} m ({2:N2} m²)", w, dp, w * dp),
                    new Point(rect.X + rect.Width / 2.0, rect.Y + rect.Height / 2.0),
                    ColorOf("#151B17"), ColorOf("#C0D0B8"), ColorOf("#465246"), 12.0);
            } else {
                Point? start = anchor;
                if (!closed && n > 0 && mode == "Contorno") start = plan.P(n - 1);
                if (start != null) {
                    dc.DrawLine(new Pen(ColorOf("#C0D0B8"), 1.8) { DashStyle = DashStyles.Dash }, Screen(start.Value), Screen(cursor));
                    double len = (start.Value - cursor).Length;
                    PillLabel(dc, Styles.FormatDim(len, unit), Screen(cursor) + new Vector(0, -24),
                        ColorOf("#151B17"), ColorOf("#C0D0B8"), ColorOf("#465246"), 12.0);
                }
            }
        }
    }
}
