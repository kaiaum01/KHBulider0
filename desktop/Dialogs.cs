using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using Microsoft.Win32;

public partial class Studio {
    Window DarkDialog(string titleText, double width, double height) {
        return new Window {
            Owner = win.IsLoaded ? win : null,
            Title = "KH Engenharia • " + titleText,
            Width = width,
            Height = height,
            WindowStartupLocation = WindowStartupLocation.CenterOwner,
            ResizeMode = ResizeMode.NoResize,
            Background = ColorOf("#0B0C0C"),
            Foreground = ColorOf("#F0F1ED"),
            FontFamily = new FontFamily("Segoe UI")
        };
    }

    static Button DialogBtn(string text, bool primary) {
        return new Button {
            Content = text,
            Padding = new Thickness(14, 7, 14, 7),
            Margin = new Thickness(4, 0, 0, 0),
            Cursor = System.Windows.Input.Cursors.Hand,
            Background = ColorOf(primary ? "#D8DDD6" : "#1C241E"),
            Foreground = ColorOf(primary ? "#141815" : "#F0F1ED"),
            BorderBrush = ColorOf(primary ? "#D8DDD6" : "#303A32"),
            BorderThickness = new Thickness(1),
            FontWeight = FontWeights.SemiBold
        };
    }

    static TextBlock SectionTitle(string text) {
        return new TextBlock {
            Text = text,
            FontSize = 10,
            FontWeight = FontWeights.Bold,
            Foreground = ColorOf("#8F9991"),
            Margin = new Thickness(0, 10, 0, 4)
        };
    }

    static TextBox DarkInput(string val) {
        return new TextBox {
            Text = val ?? "",
            Background = ColorOf("#0E120F"),
            Foreground = ColorOf("#F0F1ED"),
            CaretBrush = ColorOf("#C0D0B8"),
            BorderBrush = ColorOf("#303A32"),
            BorderThickness = new Thickness(1),
            Padding = new Thickness(7, 5, 7, 5),
            Margin = new Thickness(0, 2, 0, 6)
        };
    }

    static double ParseNum(string s, double fallback) {
        if (string.IsNullOrWhiteSpace(s)) return fallback;
        double v;
        if (double.TryParse(s.Trim().Replace(',', '.'), NumberStyles.Float, CultureInfo.InvariantCulture, out v)) return v;
        return fallback;
    }

    string PromptText(string titleText, string prompt, string defaultValue) {
        var dlg = DarkDialog(titleText, 380, 178);
        var panel = new StackPanel { Margin = new Thickness(18) };
        panel.Children.Add(new TextBlock { Text = prompt, Foreground = ColorOf("#AAB5AC"), Margin = new Thickness(0, 0, 0, 8), TextWrapping = TextWrapping.Wrap });
        var box = DarkInput(defaultValue);
        panel.Children.Add(box);
        var row = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right, Margin = new Thickness(0, 10, 0, 0) };
        var cancel = DialogBtn("Cancelar", false);
        var ok = DialogBtn("Confirmar", true);
        cancel.Click += delegate { dlg.DialogResult = false; };
        ok.Click += delegate { dlg.DialogResult = true; };
        row.Children.Add(cancel); row.Children.Add(ok);
        panel.Children.Add(row);
        dlg.Content = panel;
        box.SelectAll(); box.Focus();
        return dlg.ShowDialog() == true ? box.Text : null;
    }

    void ShowTemplatesDialog() {
        if (!Discard()) return;
        var dlg = DarkDialog("Modelos prontos", 480, 440);
        var root = new StackPanel { Margin = new Thickness(18) };
        root.Children.Add(new TextBlock {
            Text = "Escolha um ponto de partida para o projeto:",
            Foreground = ColorOf("#AAB5AC"),
            Margin = new Thickness(0, 0, 0, 10)
        });
        var list = new StackPanel();
        foreach (PropertyTemplate tpl in Templates.All) {
            PropertyTemplate currentTpl = tpl;
            var card = new Border {
                Background = ColorOf("#151B17"),
                BorderBrush = ColorOf("#303A32"),
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(8),
                Padding = new Thickness(12, 10, 12, 10),
                Margin = new Thickness(0, 0, 0, 8),
                Cursor = System.Windows.Input.Cursors.Hand
            };
            var dock = new DockPanel();
            var pick = DialogBtn("Usar", true);
            DockPanel.SetDock(pick, Dock.Right);
            pick.VerticalAlignment = VerticalAlignment.Center;
            pick.Click += delegate {
                Plan np = Templates.Build(currentTpl.code);
                Reset(np, true);
                Hint("Modelo carregado: " + currentTpl.titlePt);
                dlg.Close();
            };
            dock.Children.Add(pick);
            var txt = new StackPanel();
            txt.Children.Add(new TextBlock { Text = currentTpl.titlePt, FontSize = 13, FontWeight = FontWeights.SemiBold, Foreground = ColorOf("#F0F1ED") });
            txt.Children.Add(new TextBlock { Text = currentTpl.subtitlePt, FontSize = 11, Foreground = ColorOf("#8F9991"), Margin = new Thickness(0, 2, 0, 0) });
            dock.Children.Add(txt);
            card.Child = dock;
            list.Children.Add(card);
        }
        root.Children.Add(new ScrollViewer { Content = list, MaxHeight = 320, VerticalScrollBarVisibility = ScrollBarVisibility.Auto });
        var footer = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right, Margin = new Thickness(0, 8, 0, 0) };
        var close = DialogBtn("Fechar", false);
        close.Click += delegate { dlg.Close(); };
        footer.Children.Add(close);
        root.Children.Add(footer);
        dlg.Content = root;
        dlg.ShowDialog();
    }

    void ShowExactMeasureDialog() {
        if (!closed) { Hint("Feche o contorno ou use um Modelo antes de desenhar por medidas."); return; }
        var dlg = DarkDialog("Desenho por medidas", 460, 510);
        var root = new StackPanel { Margin = new Thickness(18) };

        var modeBox = new ComboBox {
            Background = ColorOf("#D8DDD6"), Foreground = ColorOf("#141815"),
            Padding = new Thickness(8, 5, 8, 5), Margin = new Thickness(0, 0, 0, 8)
        };
        modeBox.Items.Add("Cômodo retangular");
        modeBox.Items.Add("Parede por comprimento e ângulo");
        modeBox.Items.Add("Parede paralela à selecionada");
        modeBox.SelectedIndex = 0;
        root.Children.Add(SectionTitle("MODO"));
        root.Children.Add(modeBox);

        var nameBox = DarkInput("Novo cômodo");
        var widthBox = DarkInput("4,00");
        var depthBox = DarkInput("3,50");
        var lenBox = DarkInput("2,50");
        var angBox = DarkInput("0");
        var distBox = DarkInput("1,50");
        var xBox = DarkInput("0");
        var zBox = DarkInput("0");
        var thickBox = DarkInput("14");
        var heightBox = DarkInput(plan.heightM.ToString("0.00", Styles.PtBr));
        var addDims = new CheckBox { Content = "Adicionar cotas automaticamente", IsChecked = true, Foreground = ColorOf("#AAB5AC"), Margin = new Thickness(0, 6, 0, 6) };
        var reverse = new CheckBox { Content = "Inverter lado da paralela", Foreground = ColorOf("#AAB5AC"), Margin = new Thickness(0, 4, 0, 4) };

        var dynamicFields = new StackPanel();
        root.Children.Add(dynamicFields);

        Action rebuildFields = delegate {
            dynamicFields.Children.Clear();
            int idx = modeBox.SelectedIndex;
            if (idx == 0) {
                dynamicFields.Children.Add(SectionTitle("NOME DO CÔMODO"));
                dynamicFields.Children.Add(nameBox);
                dynamicFields.Children.Add(SectionTitle("LARGURA (m) × PROFUNDIDADE (m)"));
                var r1 = new Grid();
                r1.ColumnDefinitions.Add(new ColumnDefinition());
                r1.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(10) });
                r1.ColumnDefinitions.Add(new ColumnDefinition());
                Grid.SetColumn(widthBox, 0); Grid.SetColumn(depthBox, 2);
                r1.Children.Add(widthBox); r1.Children.Add(depthBox);
                dynamicFields.Children.Add(r1);
            } else if (idx == 1) {
                dynamicFields.Children.Add(SectionTitle("EXTENSÃO (m)  ·  ÂNGULO (°)"));
                var r1 = new Grid();
                r1.ColumnDefinitions.Add(new ColumnDefinition());
                r1.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(10) });
                r1.ColumnDefinitions.Add(new ColumnDefinition());
                Grid.SetColumn(lenBox, 0); Grid.SetColumn(angBox, 2);
                r1.Children.Add(lenBox); r1.Children.Add(angBox);
                dynamicFields.Children.Add(r1);
                var quick = new StackPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 2, 0, 6) };
                foreach (string a in new[] { "0", "90", "180", "270" }) {
                    string val = a;
                    var qb = DialogBtn(a + "°", false);
                    qb.Padding = new Thickness(10, 3, 10, 3);
                    qb.Click += delegate { angBox.Text = val; };
                    quick.Children.Add(qb);
                }
                dynamicFields.Children.Add(quick);
            } else {
                dynamicFields.Children.Add(SectionTitle("DISTÂNCIA ENTRE EIXOS (m)"));
                dynamicFields.Children.Add(distBox);
                dynamicFields.Children.Add(reverse);
            }
            if (idx != 2) {
                dynamicFields.Children.Add(SectionTitle(idx == 0 ? "CENTRO X (m)  ·  CENTRO Z (m)" : "INÍCIO X (m)  ·  INÍCIO Z (m)"));
                var r2 = new Grid();
                r2.ColumnDefinitions.Add(new ColumnDefinition());
                r2.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(10) });
                r2.ColumnDefinitions.Add(new ColumnDefinition());
                Grid.SetColumn(xBox, 0); Grid.SetColumn(zBox, 2);
                r2.Children.Add(xBox); r2.Children.Add(zBox);
                dynamicFields.Children.Add(r2);
            }
        };
        modeBox.SelectionChanged += delegate { rebuildFields(); };
        rebuildFields();

        root.Children.Add(SectionTitle("ESPESSURA (cm)  ·  ALTURA (m)"));
        var r3 = new Grid();
        r3.ColumnDefinitions.Add(new ColumnDefinition());
        r3.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(10) });
        r3.ColumnDefinitions.Add(new ColumnDefinition());
        Grid.SetColumn(thickBox, 0); Grid.SetColumn(heightBox, 2);
        r3.Children.Add(thickBox); r3.Children.Add(heightBox);
        root.Children.Add(r3);
        root.Children.Add(addDims);

        var status = new TextBlock { Text = "", Foreground = ColorOf("#E08675"), FontSize = 11, TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 4, 0, 8) };
        root.Children.Add(status);

        var btns = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right };
        var cancel = DialogBtn("Cancelar", false);
        var draw = DialogBtn("Desenhar", true);
        cancel.Click += delegate { dlg.Close(); };
        draw.Click += delegate {
            try {
                string before = plan.Json();
                double thick = ParseNum(thickBox.Text, 14.0) / 100.0;
                double h = ParseNum(heightBox.Text, plan.heightM);
                double px = ParseNum(xBox.Text, 0.0);
                double pz = ParseNum(zBox.Text, 0.0);
                bool d = addDims.IsChecked == true;
                if (modeBox.SelectedIndex == 0) {
                    plan.AddRectRoom(px, pz, ParseNum(widthBox.Text, 4.0), ParseNum(depthBox.Text, 3.5), thick, h, d, nameBox.Text);
                    Commit(before, "Cômodo por medidas");
                } else if (modeBox.SelectedIndex == 1) {
                    plan.AddExactWall(px, pz, ParseNum(lenBox.Text, 2.5), ParseNum(angBox.Text, 0.0), thick, h, d);
                    Commit(before, "Parede exata");
                } else {
                    Wall refWall = plan.Floor().walls.FirstOrDefault(w => w.id == selectedWallId);
                    double dist = Math.Abs(ParseNum(distBox.Text, 1.5)) * (reverse.IsChecked == true ? -1.0 : 1.0);
                    plan.AddParallelWall(refWall, dist, thick, h, d);
                    Commit(before, "Parede paralela");
                }
                dlg.Close();
            } catch (Exception ex) {
                status.Text = ex.Message;
            }
        };
        btns.Children.Add(cancel); btns.Children.Add(draw);
        root.Children.Add(btns);
        dlg.Content = new ScrollViewer { Content = root, VerticalScrollBarVisibility = ScrollBarVisibility.Auto };
        dlg.ShowDialog();
    }

    void ShowHistoryDialog() {
        var dlg = DarkDialog("Histórico do projeto", 460, 440);
        var root = new StackPanel { Margin = new Thickness(18) };
        root.Children.Add(new TextBlock {
            Text = timeline.Count == 0 ? "As próximas edições aparecerão aqui." : "Clique em uma etapa para restaurar (uma nova edição substitui etapas futuras).",
            Foreground = ColorOf("#AAB5AC"),
            FontSize = 11,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 0, 10)
        });

        var list = new StackPanel();
        for (int i = timeline.Count - 1; i >= 0; i--) {
            int idx = i;
            HistoryEntry entry = timeline[i];
            bool isCurrent = (i == timelineIndex);
            var row = new Border {
                Background = ColorOf(isCurrent ? "#1F2B21" : "#151B17"),
                BorderBrush = ColorOf(isCurrent ? "#C0D0B8" : "#303A32"),
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(7),
                Padding = new Thickness(10, 7, 10, 7),
                Margin = new Thickness(0, 0, 0, 6)
            };
            var dock = new DockPanel();
            if (!isCurrent) {
                var go = DialogBtn("Restaurar", false);
                go.Padding = new Thickness(10, 3, 10, 3);
                DockPanel.SetDock(go, Dock.Right);
                go.Click += delegate {
                    JumpToHistory(idx);
                    dlg.Close();
                };
                dock.Children.Add(go);
            } else {
                var badge = new TextBlock { Text = "ATUAL", FontSize = 10, FontWeight = FontWeights.Bold, Foreground = ColorOf("#C0D0B8"), VerticalAlignment = VerticalAlignment.Center };
                DockPanel.SetDock(badge, Dock.Right);
                dock.Children.Add(badge);
            }
            var info = new StackPanel();
            info.Children.Add(new TextBlock {
                Text = entry.label + " · " + entry.timestamp.ToString("HH:mm:ss", Styles.PtBr),
                FontSize = 12, FontWeight = FontWeights.SemiBold, Foreground = ColorOf("#F0F1ED")
            });
            info.Children.Add(new TextBlock {
                Text = entry.levelName + " · " + entry.walls + " paredes · " + entry.levels + " andar(es)",
                FontSize = 10, Foreground = ColorOf("#8F9991")
            });
            dock.Children.Add(info);
            row.Child = dock;
            list.Children.Add(row);
        }

        root.Children.Add(new ScrollViewer { Content = list, MaxHeight = 300, VerticalScrollBarVisibility = ScrollBarVisibility.Auto });
        var closeRow = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right, Margin = new Thickness(0, 10, 0, 0) };
        var close = DialogBtn("Fechar", false);
        close.Click += delegate { dlg.Close(); };
        closeRow.Children.Add(close);
        root.Children.Add(closeRow);
        dlg.Content = root;
        dlg.ShowDialog();
    }

    void ShowIfcDialog() {
        var dlg = DarkDialog("BIM / IFC4 (ISO 16739-1)", 480, 410);
        var root = new StackPanel { Margin = new Thickness(18) };
        root.Children.Add(new TextBlock {
            Text = "Exporte o modelo 3D em formato padrão IFC4 / IFC2X3 compatível com Revit, ArchiCAD, BIMvision, FreeCAD e BlenderBIM — ou inspecione um arquivo .ifc existente.",
            Foreground = ColorOf("#AAB5AC"), FontSize = 12, TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 0, 0, 12)
        });

        var resultBox = new TextBox {
            IsReadOnly = true, AcceptsReturn = true, TextWrapping = TextWrapping.Wrap,
            Height = 190, Background = ColorOf("#0E120F"), Foreground = ColorOf("#C0D0B8"),
            BorderBrush = ColorOf("#303A32"), FontFamily = new FontFamily("Consolas"), FontSize = 11,
            Padding = new Thickness(10), VerticalScrollBarVisibility = ScrollBarVisibility.Auto
        };
        resultBox.Text = closed
            ? "Pronto para exportar (" + settings.defaultIfcSchema + ").\nPavimentos: " + plan.levels.Count +
              "\nParedes totais: " + plan.levels.Sum(l => l.walls.Count) +
              "\nVãos totais: " + plan.levels.Sum(l => l.openings.Count) +
              "\nÁrea por pavimento: " + plan.Area().ToString("N2", Styles.PtBr) + " m²"
            : "Feche o contorno da planta para exportar em IFC4.";

        var btnRow = new StackPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 0, 0, 12) };
        var expBtn = DialogBtn("Exportar .IFC", true);
        expBtn.IsEnabled = closed;
        expBtn.Click += delegate {
            try {
                var sfd = new SaveFileDialog { Filter = "Modelo BIM IFC|*.ifc", FileName = "KH-BIM-" + plan.name.Replace(' ', '_') + ".ifc" };
                if (sfd.ShowDialog(dlg) != true) return;
                IfcExportResult res = IfcEngine.ExportToFile(plan, settings, sfd.FileName);
                resultBox.Text = "EXPORTADO COM SUCESSO\n" +
                    "Arquivo: " + res.filePath + "\n" +
                    "Schema: " + res.schema + "\n" +
                    "Entidades STEP: " + res.entityCount + "\n" +
                    "Pavimentos (IfcBuildingStorey): " + res.storeyCount + "\n" +
                    "Lajes (IfcSlab): " + res.slabCount + "\n" +
                    "Paredes (IfcWall): " + res.wallCount + "\n" +
                    "Portas (IfcDoor): " + res.doorCount + "\n" +
                    "Janelas (IfcWindow): " + res.windowCount + "\n" +
                    "Mobiliário (IfcFurnishingElement): " + res.furnishingCount + "\n" +
                    "Tamanho: " + (res.fileSizeBytes / 1024.0).ToString("N1", Styles.PtBr) + " KB";
                Hint("Arquivo BIM IFC exportado: " + Path.GetFileName(res.filePath));
            } catch (Exception ex) {
                resultBox.Text = "Erro ao exportar IFC: " + ex.Message;
            }
        };

        var inspBtn = DialogBtn("Inspecionar .IFC", false);
        inspBtn.Click += delegate {
            try {
                var ofd = new OpenFileDialog { Filter = "Modelo BIM IFC|*.ifc" };
                if (ofd.ShowDialog(dlg) != true) return;
                IfcInspection info = IfcEngine.InspectFile(ofd.FileName);
                resultBox.Text = "INSPEÇÃO BIM IFC\n" +
                    "Arquivo: " + info.fileName + "\n" +
                    "Projeto: " + (string.IsNullOrWhiteSpace(info.projectName) ? "—" : info.projectName) + "\n" +
                    "Schema: " + info.schema + "\n" +
                    "Aplicação: " + (string.IsNullOrWhiteSpace(info.application) ? "—" : info.application) + "\n" +
                    "Entidades STEP: " + info.totalEntities + "\n" +
                    "Pavimentos: " + info.storeys + "  |  Ambientes: " + info.spaces + "\n" +
                    "Paredes: " + info.walls + "  |  Lajes: " + info.slabs + "\n" +
                    "Vãos: " + info.openings + "  |  Portas: " + info.doors + "  |  Janelas: " + info.windows + "\n" +
                    "Mobiliário: " + info.furnishings + "\n" +
                    "Tamanho: " + (info.fileSizeBytes / 1024.0).ToString("N1", Styles.PtBr) + " KB";
            } catch (Exception ex) {
                resultBox.Text = "Erro ao inspecionar IFC: " + ex.Message;
            }
        };
        btnRow.Children.Add(expBtn);
        btnRow.Children.Add(inspBtn);

        root.Children.Add(btnRow);
        root.Children.Add(resultBox);
        var footer = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right, Margin = new Thickness(0, 12, 0, 0) };
        var close = DialogBtn("Fechar", false);
        close.Click += delegate { dlg.Close(); };
        footer.Children.Add(close);
        root.Children.Add(footer);
        dlg.Content = root;
        dlg.ShowDialog();
    }

    void ShowTakeoffDialog() {
        var dlg = DarkDialog("Orçamento e Quantitativo", 540, 560);
        var root = new StackPanel { Margin = new Thickness(18) };

        BudgetData b = plan.budget ?? (plan.budget = new BudgetData());
        var floorPrice = DarkInput(b.floorPricePerSqM.ToString("0.00", Styles.PtBr));
        var paintPrice = DarkInput(b.wallPaintPricePerSqM.ToString("0.00", Styles.PtBr));
        var doorPrice = DarkInput(b.doorUnitPrice.ToString("0.00", Styles.PtBr));
        var winPrice = DarkInput(b.windowUnitPrice.ToString("0.00", Styles.PtBr));
        var wasteBox = DarkInput(b.floorWastePercent.ToString());
        var coatsBox = DarkInput(b.paintCoats.ToString());
        var bdiBox = DarkInput(settings.defaultBdiPercent.ToString("0.##", Styles.PtBr));

        var grid = new Grid();
        for (int c = 0; c < 3; c++) grid.ColumnDefinitions.Add(new ColumnDefinition());
        for (int r = 0; r < 3; r++) grid.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });

        Action<int, int, string, TextBox> addCell = delegate(int col, int row, string lbl, TextBox tb) {
            var sp = new StackPanel { Margin = new Thickness(0, 0, col < 2 ? 8 : 0, 4) };
            sp.Children.Add(new TextBlock { Text = lbl, FontSize = 10, Foreground = ColorOf("#8F9991") });
            sp.Children.Add(tb);
            Grid.SetColumn(sp, col); Grid.SetRow(sp, row);
            grid.Children.Add(sp);
        };
        addCell(0, 0, "Piso (R$/m²)", floorPrice);
        addCell(1, 0, "Pintura (R$/m²)", paintPrice);
        addCell(2, 0, "Perda piso (%)", wasteBox);
        addCell(0, 1, "Porta (R$/un)", doorPrice);
        addCell(1, 1, "Janela (R$/un)", winPrice);
        addCell(2, 1, "Demãos tinta", coatsBox);
        addCell(0, 2, "BDI (%)", bdiBox);
        root.Children.Add(grid);

        var reportBox = new TextBox {
            IsReadOnly = true, AcceptsReturn = true, TextWrapping = TextWrapping.NoWrap,
            Height = 250, Background = ColorOf("#0E120F"), Foreground = ColorOf("#F0F1ED"),
            BorderBrush = ColorOf("#303A32"), FontFamily = new FontFamily("Consolas"), FontSize = 11,
            Padding = new Thickness(10), Margin = new Thickness(0, 8, 0, 10),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Auto, VerticalScrollBarVisibility = ScrollBarVisibility.Auto
        };

        TakeoffResult lastResult = null;
        Action recalc = delegate {
            b.floorPricePerSqM = Math.Max(0.0, ParseNum(floorPrice.Text, b.floorPricePerSqM));
            b.wallPaintPricePerSqM = Math.Max(0.0, ParseNum(paintPrice.Text, b.wallPaintPricePerSqM));
            b.doorUnitPrice = Math.Max(0.0, ParseNum(doorPrice.Text, b.doorUnitPrice));
            b.windowUnitPrice = Math.Max(0.0, ParseNum(winPrice.Text, b.windowUnitPrice));
            b.floorWastePercent = Math.Max(0, Math.Min(50, (int)Math.Round(ParseNum(wasteBox.Text, b.floorWastePercent))));
            b.paintCoats = Math.Max(1, Math.Min(6, (int)Math.Round(ParseNum(coatsBox.Text, b.paintCoats))));
            double bdi = Math.Max(0.0, Math.Min(200.0, ParseNum(bdiBox.Text, settings.defaultBdiPercent)));
            lastResult = Takeoff.Calculate(plan, bdi);
            reportBox.Text = Takeoff.BuildTextReport(plan, settings, lastResult);
            dirty = true;
            UpdateBudgetSummary();
        };
        recalc();

        var actions = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right };
        var calcBtn = DialogBtn("Recalcular", false);
        var txtBtn = DialogBtn("Exportar TXT", false);
        var csvBtn = DialogBtn("Exportar CSV", true);
        var closeBtn = DialogBtn("Fechar", false);
        calcBtn.Click += delegate { recalc(); };
        txtBtn.Click += delegate {
            recalc();
            var sfd = new SaveFileDialog { Filter = "Relatório TXT|*.txt", FileName = "Orcamento-" + plan.name.Replace(' ', '_') + ".txt" };
            if (sfd.ShowDialog(dlg) == true) { File.WriteAllText(sfd.FileName, Takeoff.BuildTextReport(plan, settings, lastResult)); Hint("Relatório TXT exportado."); }
        };
        csvBtn.Click += delegate {
            recalc();
            var sfd = new SaveFileDialog { Filter = "Planilha CSV|*.csv", FileName = "Quantitativo-" + plan.name.Replace(' ', '_') + ".csv" };
            if (sfd.ShowDialog(dlg) == true) { File.WriteAllText(sfd.FileName, Takeoff.BuildCsvReport(plan, settings, lastResult), System.Text.Encoding.UTF8); Hint("Planilha CSV exportada."); }
        };
        closeBtn.Click += delegate { recalc(); dlg.Close(); };

        actions.Children.Add(calcBtn); actions.Children.Add(txtBtn); actions.Children.Add(csvBtn); actions.Children.Add(closeBtn);
        root.Children.Add(reportBox);
        root.Children.Add(actions);
        dlg.Content = root;
        dlg.ShowDialog();
    }

    void ShowSettingsDialog() {
        var dlg = DarkDialog("Configurações", 480, 560);
        var root = new StackPanel { Margin = new Thickness(18) };

        root.Children.Add(SectionTitle("IDENTIFICAÇÃO PROFISSIONAL (CARIMBO / IFC / RELATÓRIOS)"));
        var nameBox = DarkInput(settings.fullName);
        var firmBox = DarkInput(settings.companyName);
        var creaBox = DarkInput(settings.creaNumber);
        var cityBox = DarkInput(settings.cityState);
        var phoneBox = DarkInput(settings.phone);
        var emailBox = DarkInput(settings.email);

        root.Children.Add(new TextBlock { Text = "Nome do responsável", FontSize = 11, Foreground = ColorOf("#AAB5AC") });
        root.Children.Add(nameBox);
        root.Children.Add(new TextBlock { Text = "Empresa / Escritório", FontSize = 11, Foreground = ColorOf("#AAB5AC") });
        root.Children.Add(firmBox);
        root.Children.Add(new TextBlock { Text = "Registro CREA / CAU", FontSize = 11, Foreground = ColorOf("#AAB5AC") });
        root.Children.Add(creaBox);
        root.Children.Add(new TextBlock { Text = "Cidade / UF", FontSize = 11, Foreground = ColorOf("#AAB5AC") });
        root.Children.Add(cityBox);
        root.Children.Add(new TextBlock { Text = "Telefone / WhatsApp", FontSize = 11, Foreground = ColorOf("#AAB5AC") });
        root.Children.Add(phoneBox);
        root.Children.Add(new TextBlock { Text = "E-mail", FontSize = 11, Foreground = ColorOf("#AAB5AC") });
        root.Children.Add(emailBox);

        root.Children.Add(SectionTitle("PADRÕES DE ENGENHARIA E ESTÚDIO"));
        var bdiBox = DarkInput(settings.defaultBdiPercent.ToString("0.##", Styles.PtBr));
        var valBox = DarkInput(settings.defaultProposalValidityDays.ToString());
        var row1 = new Grid();
        row1.ColumnDefinitions.Add(new ColumnDefinition());
        row1.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(10) });
        row1.ColumnDefinitions.Add(new ColumnDefinition());
        var spBdi = new StackPanel(); spBdi.Children.Add(new TextBlock { Text = "BDI padrão (%)", FontSize = 11, Foreground = ColorOf("#AAB5AC") }); spBdi.Children.Add(bdiBox);
        var spVal = new StackPanel(); spVal.Children.Add(new TextBlock { Text = "Validade proposta (dias)", FontSize = 11, Foreground = ColorOf("#AAB5AC") }); spVal.Children.Add(valBox);
        Grid.SetColumn(spBdi, 0); Grid.SetColumn(spVal, 2);
        row1.Children.Add(spBdi); row1.Children.Add(spVal);
        root.Children.Add(row1);

        var ifcBox = new ComboBox { Background = ColorOf("#D8DDD6"), Foreground = ColorOf("#141815"), Margin = new Thickness(0, 2, 0, 6) };
        ifcBox.Items.Add("IFC4"); ifcBox.Items.Add("IFC2X3");
        ifcBox.SelectedItem = settings.defaultIfcSchema;
        root.Children.Add(new TextBlock { Text = "Schema IFC padrão", FontSize = 11, Foreground = ColorOf("#AAB5AC") });
        root.Children.Add(ifcBox);

        var snapDef = new CheckBox { Content = "Ativar grade de 25 cm ao iniciar", IsChecked = settings.defaultSnapToGrid, Foreground = ColorOf("#AAB5AC"), Margin = new Thickness(0, 4, 0, 2) };
        var infDef = new CheckBox { Content = "Ativar eixos e alinhamento (SketchUp) ao iniciar", IsChecked = settings.defaultInferenceSnap, Foreground = ColorOf("#AAB5AC"), Margin = new Thickness(0, 2, 0, 8) };
        root.Children.Add(snapDef); root.Children.Add(infDef);

        var btns = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right, Margin = new Thickness(0, 10, 0, 0) };
        var resetBtn = DialogBtn("Restaurar padrões", false);
        var cancelBtn = DialogBtn("Cancelar", false);
        var saveBtn = DialogBtn("Salvar", true);
        resetBtn.Click += delegate {
            settings = new DesktopSettings();
            settings.Save();
            dlg.Close();
            Hint("Configurações restauradas para os padrões KH Engenharia.");
        };
        cancelBtn.Click += delegate { dlg.Close(); };
        saveBtn.Click += delegate {
            settings.fullName = nameBox.Text.Trim();
            settings.companyName = firmBox.Text.Trim();
            settings.creaNumber = creaBox.Text.Trim();
            settings.cityState = cityBox.Text.Trim();
            settings.phone = phoneBox.Text.Trim();
            settings.email = emailBox.Text.Trim();
            settings.defaultBdiPercent = Math.Max(0.0, Math.Min(200.0, ParseNum(bdiBox.Text, 15.0)));
            settings.defaultProposalValidityDays = Math.Max(1, Math.Min(365, (int)Math.Round(ParseNum(valBox.Text, 15))));
            settings.defaultIfcSchema = Convert.ToString(ifcBox.SelectedItem) ?? "IFC4";
            settings.defaultSnapToGrid = snapDef.IsChecked == true;
            settings.defaultInferenceSnap = infDef.IsChecked == true;
            settings.Save();
            Get<CheckBox>("Snap").IsChecked = settings.defaultSnapToGrid;
            Get<CheckBox>("Inference").IsChecked = settings.defaultInferenceSnap;
            UpdateBudgetSummary();
            dlg.Close();
            Hint("Configurações salvas localmente.");
        };
        btns.Children.Add(resetBtn); btns.Children.Add(cancelBtn); btns.Children.Add(saveBtn);
        root.Children.Add(btns);
        dlg.Content = new ScrollViewer { Content = root, VerticalScrollBarVisibility = ScrollBarVisibility.Auto };
        dlg.ShowDialog();
    }
}
