using System;
using System.Collections.Generic;
using System.Linq;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Media3D;

public partial class Studio {
    Point3D target;
    double span = 6.0;

    void Camera() {
        double dist = Math.Max(2.0, span * 1.75 / Math.Max(0.2, zoom));
        var v = new Vector3D(Math.Sin(yaw) * Math.Cos(tilt), Math.Sin(tilt), Math.Cos(yaw) * Math.Cos(tilt));
        scene.Camera = new PerspectiveCamera(target + dist * v, -v, new Vector3D(0, 1, 0), 50) {
            NearPlaneDistance = 0.05,
            FarPlaneDistance = Math.Max(200.0, span * 100.0)
        };
    }

    static void Face(MeshGeometry3D m, Point a, double h, Point b, double k, Point c, double l, Point d, double r) {
        int n = m.Positions.Count;
        m.Positions.Add(new Point3D(a.X, h, a.Y));
        m.Positions.Add(new Point3D(b.X, k, b.Y));
        m.Positions.Add(new Point3D(c.X, l, c.Y));
        m.Positions.Add(new Point3D(d.X, r, d.Y));
        foreach (int index in new[] { 0, 1, 2, 0, 2, 3 }) m.TriangleIndices.Add(n + index);
    }

    static void Piece(MeshGeometry3D m, Point a, Point b, double low, double high, double width) {
        if (high <= low || (a - b).Length < 0.0001) return;
        Vector h = Normal(a, b) * (width * 0.5);
        var p = new[] { a - h, b - h, b + h, a + h };
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            Face(m, p[i], low, p[i], high, p[j], high, p[j], low);
        }
        Face(m, p[0], high, p[3], high, p[2], high, p[1], high);
        Face(m, p[0], low, p[1], low, p[2], low, p[3], low);
    }

    static void Box3D(MeshGeometry3D m, double cx, double cz, double yLow, double yHigh, double w, double d) {
        double hw = w * 0.5, hd = d * 0.5;
        Piece(m, new Point(cx - hw, cz), new Point(cx + hw, cz), yLow, yHigh, Math.Max(0.02, d));
        if (hd < 0) { /* keep compiler quiet */ }
    }

    static void Mesh(Model3DGroup models, MeshGeometry3D mesh, Brush brush) {
        if (mesh.Positions.Count == 0) return;
        var mat = new DiffuseMaterial(brush);
        models.Children.Add(new GeometryModel3D(mesh, mat) { BackMaterial = mat });
    }

    static double At(Point a, Point b, double z) {
        double dz = b.Y - a.Y;
        if (Math.Abs(dz) < 1e-8) return a.X;
        return a.X + (b.X - a.X) * (z - a.Y) / dz;
    }

    void AddSlabPolygon(MeshGeometry3D floor, double elevTop, double thickness) {
        double[] zs = plan.outline.Select(p => p.z).Distinct().OrderBy(z => z).ToArray();
        for (int row = 1; row < zs.Length; row++) {
            double a = zs[row - 1], b = zs[row], mid = (a + b) * 0.5;
            int[] edges = Enumerable.Range(0, plan.outline.Count)
                .Where(i => (plan.P(i).Y < mid) != (plan.P(i + 1).Y < mid))
                .OrderBy(i => At(plan.P(i), plan.P(i + 1), mid)).ToArray();
            for (int j = 0; j + 1 < edges.Length; j += 2) {
                int x = edges[j], y = edges[j + 1];
                Point p1 = new Point(At(plan.P(x), plan.P(x + 1), a), a);
                Point p2 = new Point(At(plan.P(x), plan.P(x + 1), b), b);
                Point p3 = new Point(At(plan.P(y), plan.P(y + 1), b), b);
                Point p4 = new Point(At(plan.P(y), plan.P(y + 1), a), a);
                Face(floor, p1, elevTop, p2, elevTop, p3, elevTop, p4, elevTop);
                if (thickness > 0.01) {
                    Face(floor, p4, elevTop - thickness, p3, elevTop - thickness, p2, elevTop - thickness, p1, elevTop - thickness);
                }
            }
        }
    }

    void BuildScene() {
        var models = new Model3DGroup();
        StyleSwatch light = Styles.LightByCode(ActiveLight());
        var keyColor = (Color)ColorConverter.ConvertFromString(light.baseHex);
        var ambColor = (Color)ColorConverter.ConvertFromString(light.altHex);

        models.Children.Add(new AmbientLight(ambColor));
        models.Children.Add(new DirectionalLight(keyColor, new Vector3D(-0.55, -1.0, -0.45)));
        models.Children.Add(new DirectionalLight(Color.FromArgb(255, (byte)(keyColor.R * 0.45), (byte)(keyColor.G * 0.45), (byte)(keyColor.B * 0.45)), new Vector3D(0.65, -0.4, 0.55)));

        bool allLevels = Get<CheckBox>("ShowAllLevels").IsChecked == true;
        var levelsToShow = allLevels ? plan.levels : new List<Level> { plan.Floor() };
        if (plan.outline.Count < 3) { scene.Children.Clear(); return; }

        double minX = plan.outline.Min(p => p.x), maxX = plan.outline.Max(p => p.x);
        double minZ = plan.outline.Min(p => p.z), maxZ = plan.outline.Max(p => p.z);
        double cx = (minX + maxX) * 0.5, cz = (minZ + maxZ) * 0.5;
        double minY = levelsToShow.Min(l => l.elevationM);
        double maxY = levelsToShow.Max(l => l.elevationM + l.heightM);
        target = new Point3D(cx, (minY + maxY) * 0.42, cz);
        span = Math.Max(maxY - minY, Math.Max(maxX - minX, maxZ - minZ));
        if (span < 2.0) span = 6.0;

        // Subtle dark obsidian ground platform
        var groundMesh = new MeshGeometry3D();
        double pad = span * 1.1;
        Face(groundMesh,
            new Point(minX - pad, minZ - pad), minY - 0.16,
            new Point(minX - pad, maxZ + pad), minY - 0.16,
            new Point(maxX + pad, maxZ + pad), minY - 0.16,
            new Point(maxX + pad, minZ - pad), minY - 0.16);
        Mesh(models, groundMesh, ColorOf("#141915"));

        var floorMesh = new MeshGeometry3D();
        var wallsMesh = new MeshGeometry3D();
        var doorsMesh = new MeshGeometry3D();
        var glassMesh = new MeshGeometry3D();
        var furnMesh = new MeshGeometry3D();

        foreach (Level f in levelsToShow) {
            double elev = f.elevationM;
            AddSlabPolygon(floorMesh, elev, 0.14);

            foreach (Wall w in f.walls) {
                Point a = w.A();
                Vector v = w.B() - a;
                double len = v.Length;
                if (len < 0.01) continue;
                v.Normalize();
                Point prev = a;
                foreach (Opening o in f.openings.Where(q => q.wallId == w.id).OrderBy(q => q.t)) {
                    double startDist = Math.Max(0.0, len * o.t - o.widthM * 0.5);
                    double endDist = Math.Min(len, startDist + o.widthM);
                    Point left = a + v * startDist;
                    Point right = a + v * endDist;
                    Piece(wallsMesh, prev, left, elev, elev + w.height, w.thickness);
                    Piece(wallsMesh, left, right, elev, elev + o.elevationM, w.thickness);
                    Piece(wallsMesh, left, right, elev + o.elevationM + o.heightM, elev + w.height, w.thickness);
                    if (o.Door()) {
                        Piece(doorsMesh, left, right, elev + o.elevationM, elev + o.elevationM + o.heightM, 0.045);
                    } else {
                        Piece(glassMesh, left, right, elev + o.elevationM, elev + o.elevationM + o.heightM, 0.025);
                    }
                    prev = right;
                }
                Piece(wallsMesh, prev, w.B(), elev, elev + w.height, w.thickness);
            }

            if (f.items != null) {
                foreach (PlacedItem it in f.items) {
                    if (AddModel(models, it, elev)) continue;
                    double s = Math.Max(0.25, it.scale);
                    Box3D(furnMesh, it.x, it.z, elev + Math.Max(0.0, it.yOffset), elev + Math.Max(0.0, it.yOffset) + 0.65 * s, 0.6 * s, 0.6 * s);
                }
            }
        }

        string floorHex = ActiveLight() == "BLUEPRINT" ? "#21313B" : Styles.FloorByCode(plan.floorStyle).baseHex;
        string wallHex = ActiveLight() == "BLUEPRINT" ? "#B8D2DD" : Styles.WallByCode(plan.wallStyle).baseHex;
        Mesh(models, floorMesh, ColorOf(floorHex));
        Mesh(models, wallsMesh, ColorOf(wallHex));
        Mesh(models, doorsMesh, ColorOf("#7E5B3E"));
        Mesh(models, glassMesh, WithAlpha("#7CC2D8", 130));
        Mesh(models, furnMesh, ColorOf("#8F9991"));

        scene.Children.Clear();
        scene.Children.Add(new ModelVisual3D { Content = models });
        Camera();
    }
}
