using System;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;

public partial class Studio {
    string testOfficeDir;
    void PresentWorkspace(Window window, string name) {
        if(testOfficeDir==null) { window.ShowDialog(); return; }
        var content=(FrameworkElement)window.Content;
        int w=(int)window.Width, h=(int)window.Height;
        content.Measure(new Size(w,h));
        content.Arrange(new Rect(0,0,w,h));
        content.UpdateLayout();
        var output=Environment.GetEnvironmentVariable("KH_PREVIEW_DIR");
        if(String.IsNullOrEmpty(output)) return;
        var bitmap=new RenderTargetBitmap(w,h,96,96,PixelFormats.Pbgra32);
        var drawing=new DrawingVisual();
        using(var dc=drawing.RenderOpen()) {
            dc.DrawRectangle(window.Background,null,new Rect(0,0,w,h));
            dc.DrawRectangle(new VisualBrush(content),null,new Rect(0,0,w,h));
        }
        bitmap.Render(drawing);
        var encoder=new PngBitmapEncoder();
        encoder.Frames.Add(BitmapFrame.Create(bitmap));
        using(var file=File.Create(Path.Combine(output,name+".png"))) encoder.Save(file);
    }

    void CheckDesktop() {
        testOfficeDir=Path.Combine(Path.GetTempPath(),"KH-test-"+Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(testOfficeDir);
        try {
            var rows=new System.Collections.Generic.List<OfficeEntry>{
                new OfficeEntry{kind="Clientes",title="Cliente de teste",status="Ativo"},
                new OfficeEntry{kind="Receitas",title="Entrada",status="Pago",value=500.25m},
                new OfficeEntry{kind="Despesas",title="Materiais",status="Pago",value=80m},
                new OfficeEntry{kind="Despesas",title="Previsão",status="Pendente",value=350m}
            };
            string path=Path.Combine(testOfficeDir,"gestao.json");
            OfficeEntry.Write(path,rows); OfficeEntry.Write(path,rows);
            Assert(OfficeEntry.Balance(OfficeEntry.Read(path))==420.25m && File.Exists(path+".bak"),"Erro no saldo ou backup.");
            string word=Path.Combine(testOfficeDir,"teste.docx");
            WriteDocx(word,DocumentText(rows[0])+" < & >");
            using(var file=File.OpenRead(word))
            using(var zip=new System.IO.Compression.ZipArchive(file)) {
                var xml=new System.Xml.XmlDocument();
                using(var stream=zip.GetEntry("word/document.xml").Open()) xml.Load(stream);
                Assert(xml.InnerText.Contains("Cliente de teste"),"DOCX incompleto.");
            }
            Assert(catalog.Count>=123,"Catálogo incompleto.");
            using(var zip=CatalogPack()) foreach(var spec in catalog.Values) {
                var mesh=ReadObj(zip.GetEntry(spec.modelPath).Open());
                Assert(mesh.TriangleIndices.Count>0 && mesh.TriangleIndices.All(i=>i>=0 && i<mesh.Positions.Count) && zip.GetEntry(spec.iconPath)!=null,"Modelo inválido "+spec.id);
            }
            var model=catalog.Values.First();
            double total=Takeoff.Calculate(plan,15).grandTotal;
            PrepareItem(new PlacedItem{instanceId="sample",modelId=model.id, rotationDeg=30});
            PlaceFurniture(new Point(-1.9,-1.85));
            plan.budget.customItemPrices[model.id]=200;
            Assert(Math.Abs(Takeoff.Calculate(Plan.Import(plan.Backup()),15).grandTotal-total-230)<0.01,"Valor do mobiliário incorreto.");
            BuildScene(); Refresh();
            Furniture(); Management(); Calculator(); OfficeForm("Propostas",null,rows);
        } finally {
            foreach(var path in Directory.GetFiles(testOfficeDir)) File.Delete(path);
            Directory.Delete(testOfficeDir); testOfficeDir=null;
        }
    }
    static void Assert(bool ok, string msg) {
        if (!ok) throw new Exception("Falha na verificação: " + msg);
    }

    void Check() {
        // 1. Embedded resources (XAML + metallic KH logo)
        using (Stream logoStream = Assembly.GetExecutingAssembly().GetManifestResourceStream("kh_logo.png")) {
            Assert(logoStream != null, "Recurso kh_logo.png ausente.");
        }

        // 2. L-shape outline & area validation
        var p = new Plan();
        foreach (Point pt in new[] { new Point(1, 2), new Point(7, 2), new Point(7, 4), new Point(4, 4), new Point(4, 7), new Point(1, 7) }) {
            p.outline.Add(XY.From(pt));
        }
        Assert(p.Valid() && Math.Abs(p.Area() - 21.0) < 0.001, "Área do contorno em L incorreta.");
        p.Close();

        // 3. Openings, labels, Android extra fields round-trip
        Wall wall = p.Floor().walls[0];
        p.Floor().openings.Add(Opening.Create(wall.id, "DOOR", 0.5));
        p.Floor().labels.Add(new PlanLabel { id = "lbl_1", text = "Sala", x = 3, z = 3 });
        p.Floor().items.Add(new PlacedItem { instanceId = "it_1", modelId = "sofa_01", x = 2.5, z = 2.5 });
        p.clientName = "Cliente Teste";
        p.notes = "Observação teste";
        p.checklist.Add(new ChecklistEntry { id = "c1", text = "Revisar cotas", done = true });
        p.extraFields["customAndroidFlag"] = true;

        Plan copy = Plan.Import(p.Backup());
        Assert(Math.Abs(copy.Area() - 21.0) < 0.001, "Área após Backup/Import diverge.");
        Assert(Math.Abs(copy.P(0).X - (-3.0)) < 0.01, "Centralização X incorreta.");
        Assert(copy.Floor().openings.Count == 1, "Abertura perdida no round-trip.");
        Assert(copy.Floor().labels.Count == 1, "Rótulo perdido no round-trip.");
        Assert(copy.Floor().items.Count == 1, "Item Android perdido no round-trip.");
        Assert(copy.checklist.Count == 1 && copy.checklist[0].done, "Checklist perdido no round-trip.");
        Assert(copy.clientName == "Cliente Teste", "Cliente perdido no round-trip.");
        Assert(copy.extraFields.ContainsKey("customAndroidFlag"), "Campos extras não preservados.");

        // 4. Multi-level + SketchUp exact room/wall/parallel drafting
        copy.AddLevel("1º Andar");
        Assert(copy.levels.Count == 2, "Falha ao adicionar pavimento.");
        copy.AddRectRoom(0, 0, 2.0, 2.0, 0.14, 2.7, true, "Suíte");
        copy.AddExactWall(-1.0, -1.0, 1.5, 0.0, 0.14, 2.7, false);
        Wall wRef = copy.Floor().walls[0];
        copy.AddParallelWall(wRef, 1.0, 0.14, 2.7, false);
        Assert(copy.Floor().labels.Count == 1, "Rótulo do cômodo exato não criado.");

        // 5. All 5 Android-matching property templates
        foreach (PropertyTemplate tpl in Templates.All) {
            Plan tp = Templates.Build(tpl.code);
            Assert(tp.Valid(), "Template inválido: " + tpl.code);
            tp.ValidateOpenings();
            Assert(tp.Floor().walls.Count >= 4, "Template sem paredes: " + tpl.code);
            Plan reimported = Plan.Import(tp.Backup());
            Assert(Math.Abs(reimported.Area() - tp.Area()) < 0.05, "Template round-trip falhou: " + tpl.code);
        }

        // 6. Takeoff & BDI calculation
        TakeoffResult to = Takeoff.Calculate(copy, 15.0);
        Assert(to.levelCount == 2 && to.floorAreaSqM > 40.0 && to.grandTotal > to.baseTotal, "Cálculo de orçamento/BDI inválido.");
        string txtRep = Takeoff.BuildTextReport(copy, settings, to);
        string csvRep = Takeoff.BuildCsvReport(copy, settings, to);
        Assert(txtRep.Contains("KH ENGENHARIA") && csvRep.Contains("TOTAL ESTIMADO"), "Relatórios TXT/CSV incompletos.");

        // 7. IFC4 STEP generation & inspection
        IfcExportResult ifcRes;
        string ifcContent = IfcEngine.BuildIfcContent(copy, settings, "check.ifc", out ifcRes);
        Assert(ifcContent.Contains("FILE_SCHEMA(('IFC4'))") && ifcRes.storeyCount == 2 && ifcRes.wallCount > 4, "Exportação IFC4 inválida.");
        IfcInspection insp = IfcEngine.InspectText(ifcContent, new IfcInspection());
        Assert(insp.schema == "IFC4" && insp.storeys == 2 && insp.walls == ifcRes.wallCount, "Inspetor IFC4 divergiu.");

        // 8. Settings round-trip using temp file
        string tmpSet = Path.Combine(Path.GetTempPath(), "kh_set_" + Guid.NewGuid().ToString("N") + ".json");
        try {
            var s1 = new DesktopSettings { fullName = "Eng. Teste", defaultBdiPercent = 22.5, defaultIfcSchema = "IFC2X3" };
            s1.SaveTo(tmpSet);
            DesktopSettings s2 = DesktopSettings.LoadFrom(tmpSet);
            Assert(s2.fullName == "Eng. Teste" && Math.Abs(s2.defaultBdiPercent - 22.5) < 0.001 && s2.defaultIfcSchema == "IFC2X3", "Persistência de configurações falhou.");
        } finally {
            if (File.Exists(tmpSet)) File.Delete(tmpSet);
        }

        // 9. UI layout, History Undo/Redo, and 3D scene rendering (all lighting presets & multi-level)
        Reset(copy, true);
        string old = plan.Json();
        plan.Move(0, new Point(-4, -2.5));
        Commit(old, "Mover canto");
        StepUndo();
        Assert(Math.Abs(plan.Area() - 21.0) < 0.05, "Undo não restaurou área.");

        var root = (FrameworkElement)win.Content;
        root.Measure(new Size(1360, 840));
        root.Arrange(new Rect(0, 0, 1360, 840));
        root.UpdateLayout();
        Assert(ActualWidth > 400 && ActualHeight > 300, "Área útil da tela insuficiente.");

        Fit();
        Get<CheckBox>("ShowAllLevels").IsChecked = true;
        for (int li = 0; li < Styles.Lights.Length; li++) {
            lightBox.SelectedIndex = li;
            BuildScene();
            Assert(scene.Children.Count == 1, "Cena 3D falhou no preset " + Styles.Lights[li].code);
        }

        // 10. Android SavedAppState backup import compatibility
        Plan tpl2 = Templates.Build("STUDIO_LOFT");
        tpl2.id = "p2";
        string stateJson = "{\"activeProjectId\":\"p2\",\"projects\":[" + p.Backup() + "," + tpl2.Backup() + "]}";
        Assert(Plan.PeekStateProjects(stateJson).Count == 2, "PeekStateProjects falhou.");
        Plan importedFromState = Plan.Import(stateJson);
        Assert(importedFromState.Floor().walls.Count >= 4, "Import de SavedAppState falhou.");

        CheckDesktop();
        string output = Environment.GetEnvironmentVariable("KH_PREVIEW_DIR");
        if (!string.IsNullOrEmpty(output)) {
            var bitmap = new RenderTargetBitmap(1360, 840, 96, 96, PixelFormats.Pbgra32);
            root.UpdateLayout();
            bitmap.Render(root);
            var png = new PngBitmapEncoder();
            png.Frames.Add(BitmapFrame.Create(bitmap));
            using (FileStream s = File.Create(Path.Combine(output, "studio.png"))) png.Save(s);
            File.WriteAllText(Path.Combine(output, "sample.json"), plan.Backup());
            File.WriteAllText(Path.Combine(output, "sample.ifc"), ifcContent);
        }
    }
}
