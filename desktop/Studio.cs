using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Markup;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using Microsoft.Win32;

[assembly: AssemblyVersion("2.6.0.0")]
[assembly: AssemblyProduct("KH Engenharia")]

public partial class Studio : FrameworkElement {
    readonly Window win;
    T Get<T>(string id) where T : FrameworkElement { return (T)win.FindName(id); }
    Button Btn(string id) { return Get<Button>(id); }
    void Bind(string id, Action a) { Btn(id).Click += delegate { Safe(a); }; }
    void Safe(Action a) {
        try { a(); }
        catch (Exception e) { MessageBox.Show(win, e.Message, "KH Engenharia"); }
    }

    Plan plan = new Plan();
    DesktopSettings settings = new DesktopSettings();
    readonly List<HistoryEntry> timeline = new List<HistoryEntry>();
    int timelineIndex = -1;
    readonly Dictionary<string, Button> tools = new Dictionary<string, Button>();

    string mode = "Contorno", original = "", dragState;
    bool closed, dirty, orbit, panning, refreshing;
    int drag = -1;
    double scale = 43.0, yaw = -0.55, tilt = 0.72, zoom = 1.0;
    Vector pan;
    Point last, cursor;
    Point? anchor;

    static Brush ColorOf(string s) { return (Brush)new BrushConverter().ConvertFromString(s); }
    static readonly Brush inkLight = ColorOf("#F0F1ED"), inkDark = ColorOf("#141815"),
                          accentBg = ColorOf("#D8DDD6"), railBg = ColorOf("#1C241E"),
                          railBorder = ColorOf("#303A32"), sageFg = ColorOf("#C0D0B8"),
                          sageBox = ColorOf("#1F2B21");

    Grid stage;
    Viewport3D scene;
    TextBox title, clientBox, notesBox;
    ComboBox heights, unitBox, floorBox, wallBox, lightBox;
    Slider compassSlider;

    [STAThread]
    public static int Main(string[] args) {
        CultureInfo.CurrentCulture = new CultureInfo("pt-BR");
        try {
            var app = new Application();
            var studio = new Studio();
            if (args.Contains("--check")) { studio.Check(); return 0; }
            app.Run(studio.win);
            return 0;
        } catch (Exception e) {
            if (args.Contains("--check")) File.WriteAllText(Assembly.GetExecutingAssembly().Location + ".log", e.ToString());
            else MessageBox.Show(e.Message, "KH Engenharia");
            return 1;
        }
    }

    string ActiveUnit() {
        object sel = unitBox != null ? unitBox.SelectedItem : null;
        return sel != null ? sel.ToString() : "M";
    }

    string ActiveLight() {
        int idx = lightBox != null ? lightBox.SelectedIndex : 0;
        if (idx < 0 || idx >= Styles.Lights.Length) idx = 0;
        return Styles.Lights[idx].code;
    }

    void LoadLogo() {
        try {
            using (Stream s = Assembly.GetExecutingAssembly().GetManifestResourceStream("kh_logo.png")) {
                if (s == null) return;
                var bmp = new BitmapImage();
                bmp.BeginInit();
                bmp.StreamSource = s;
                bmp.CacheOption = BitmapCacheOption.OnLoad;
                bmp.EndInit();
                bmp.Freeze();
                Get<Image>("LogoImg").Source = bmp;
                win.Icon = bmp;
            }
        } catch { /* logo optional if compiled standalone */ }
    }

    Studio() {
        settings = DesktopSettings.Load();
        using (Stream stream = Assembly.GetExecutingAssembly().GetManifestResourceStream("Studio.xaml")) {
            win = (Window)XamlReader.Load(stream);
        }
        LoadLogo();

        stage = Get<Grid>("Stage");
        stage.Children.Insert(0, this);
        scene = Get<Viewport3D>("Scene");
        title = Get<TextBox>("TitleBox");
        clientBox = Get<TextBox>("ClientBox");
        notesBox = Get<TextBox>("NotesBox");
        heights = Get<ComboBox>("HeightBox");
        unitBox = Get<ComboBox>("UnitBox");
        floorBox = Get<ComboBox>("FloorStyleBox");
        wallBox = Get<ComboBox>("WallStyleBox");
        lightBox = Get<ComboBox>("LightBox");
        compassSlider = Get<Slider>("CompassSlider");

        foreach (double h in new[] { 2.4, 2.5, 2.6, 2.7, 2.8, 3.0, 3.2, 3.5, 4.0 }) heights.Items.Add(h);
        heights.SelectedItem = 2.7;
        foreach (string u in Styles.Units) unitBox.Items.Add(u);
        unitBox.SelectedItem = settings.defaultDimensionUnit;
        foreach (StyleSwatch fl in Styles.Floors) floorBox.Items.Add(fl.labelPt);
        floorBox.SelectedIndex = 0;
        foreach (StyleSwatch wl in Styles.Walls) wallBox.Items.Add(wl.labelPt);
        wallBox.SelectedIndex = 0;
        foreach (StyleSwatch lt in Styles.Lights) lightBox.Items.Add(lt.labelPt);
        int defLight = Array.FindIndex(Styles.Lights, x => x.code == settings.defaultLightingPreset);
        lightBox.SelectedIndex = defLight >= 0 ? defLight : 0;

        Get<CheckBox>("Snap").IsChecked = settings.defaultSnapToGrid;
        Get<CheckBox>("Inference").IsChecked = settings.defaultInferenceSnap;

        heights.SelectionChanged += delegate {
            if (refreshing || heights.SelectedItem == null) return;
            string before = plan.Json();
            double nh = (double)heights.SelectedItem;
            plan.heightM = plan.Floor().heightM = nh;
            foreach (Wall w in plan.Floor().walls) w.height = nh;
            Commit(before, "Altura padrão " + nh.ToString("0.0", Styles.PtBr) + " m");
        };
        unitBox.SelectionChanged += delegate {
            if (refreshing) return;
            string u = ActiveUnit();
            foreach (Dimension d in plan.Floor().dimensions) d.unit = u;
            settings.defaultDimensionUnit = u;
            InvalidateVisual();
        };
        floorBox.SelectionChanged += delegate {
            if (refreshing || floorBox.SelectedIndex < 0) return;
            plan.floorStyle = Styles.Floors[floorBox.SelectedIndex].code;
            dirty = true;
            if (orbit) BuildScene();
            InvalidateVisual();
        };
        wallBox.SelectionChanged += delegate {
            if (refreshing || wallBox.SelectedIndex < 0) return;
            plan.wallStyle = Styles.Walls[wallBox.SelectedIndex].code;
            dirty = true;
            if (orbit) BuildScene();
            InvalidateVisual();
        };
        lightBox.SelectionChanged += delegate {
            if (refreshing || lightBox.SelectedIndex < 0) return;
            settings.defaultLightingPreset = ActiveLight();
            if (orbit) BuildScene();
        };
        compassSlider.ValueChanged += delegate {
            if (refreshing) return;
            plan.compassAngleDeg = Math.Round(compassSlider.Value);
            Get<TextBlock>("CompassValue").Text = plan.compassAngleDeg.ToString("0") + "°";
            dirty = true;
            InvalidateVisual();
        };

        title.TextChanged += delegate { if (!refreshing) { plan.name = title.Text; dirty = true; } };
        clientBox.TextChanged += delegate { if (!refreshing) { plan.clientName = clientBox.Text; dirty = true; } };
        notesBox.TextChanged += delegate { if (!refreshing) { plan.notes = notesBox.Text; dirty = true; } };

        string[] toolList = new[] {
            "Selecionar", "Contorno", "Mover canto", "Retângulo", "Parede", "Altura",
            "Porta", "Porta Dupla", "Porta Correr", "Janela", "Janela Ampla",
            "Cota", "Rótulo", "Remover"
        };
        foreach (string t in toolList) {
            string toolName = t;
            var b = new Button {
                Content = toolName,
                HorizontalContentAlignment = HorizontalAlignment.Left,
                Padding = new Thickness(10, 6, 10, 6),
                Margin = new Thickness(0, 1.5, 0, 1.5)
            };
            b.Click += delegate { Tool(toolName); };
            tools.Add(toolName, b);
            Get<StackPanel>("Tools").Children.Add(b);
        }

        foreach (string id in new[] { "Dims", "Snap", "Inference" }) Get<CheckBox>(id).Click += delegate { InvalidateVisual(); };
        Get<CheckBox>("ShowAllLevels").Click += delegate { if (orbit) BuildScene(); };

        Bind("Finish", Finish);
        Bind("Fit", Fit);
        Bind("View2", delegate { View(false); });
        Bind("View3", delegate { View(true); });
        Bind("New", delegate { if (Discard()) Reset(new Plan(), false); });
        Bind("Open", Open);
        Bind("Save", Save);
        Bind("Export", Export);
        Bind("Undo", StepUndo);
        Bind("Redo", StepRedo);
        Bind("Templates", ShowTemplatesDialog);
        Bind("Exact", ShowExactMeasureDialog);
        Bind("History", ShowHistoryDialog);
        Bind("Ifc", ShowIfcDialog);
        Bind("Budget", ShowTakeoffDialog);
        Bind("Settings", ShowSettingsDialog);
        Bind("Management", Management);
        Bind("Furniture", Furniture);
        Bind("AddLevel", delegate {
            if (!closed) { Hint("Feche o contorno antes de adicionar pavimentos."); return; }
            string defaultName = plan.levels.Count + "º Andar";
            string name = PromptText("Novo pavimento", "Nome do pavimento:", defaultName);
            if (string.IsNullOrWhiteSpace(name)) return;
            string before = plan.Json();
            plan.AddLevel(name);
            ClearSelection();
            Commit(before, "Pavimento " + name.Trim());
        });

        stage.MouseDown += Down;
        stage.MouseMove += Move;
        stage.MouseUp += Up;
        stage.MouseWheel += delegate(object s, MouseWheelEventArgs e) {
            if (orbit) {
                zoom = Math.Max(0.25, Math.Min(6.0, zoom * Math.Pow(1.15, e.Delta / 120.0)));
                Camera();
                return;
            }
            Point at = e.GetPosition(this);
            Point p = World(at);
            scale = Math.Max(6.0, Math.Min(280.0, scale * Math.Pow(1.15, e.Delta / 120.0)));
            pan += at - Screen(p);
            InvalidateVisual();
        };

        win.PreviewKeyDown += delegate(object s, KeyEventArgs e) {
            if (title.IsKeyboardFocusWithin || clientBox.IsKeyboardFocusWithin || notesBox.IsKeyboardFocusWithin) return;
            if (e.Key == Key.Escape) { pendingItem = null; anchor = null; ClearSelection(); UpdateInspector(); InvalidateVisual(); }
            if (e.Key == Key.Enter && !closed) Safe(Finish);
            if (e.Key == Key.Delete && closed) Safe(DeleteSelected);
            if (Keyboard.Modifiers == ModifierKeys.Control) {
                if (e.Key == Key.Z) StepUndo();
                if (e.Key == Key.Y) StepRedo();
                if (e.Key == Key.S) Safe(Save);
                if (e.Key == Key.O) Safe(Open);
                if (e.Key == Key.P) Safe(Export);
            }
        };
        win.Closing += delegate(object s, System.ComponentModel.CancelEventArgs e) { e.Cancel = !Discard(); };

        PushHistory("Novo projeto");
        Tool("Contorno");
    }

    bool Discard() {
        return !dirty || MessageBox.Show(win, "Descartar as alterações não salvas?", "KH Engenharia", MessageBoxButton.YesNo) == MessageBoxResult.Yes;
    }

    void PushHistory(string label) {
        if (timelineIndex < timeline.Count - 1) {
            timeline.RemoveRange(timelineIndex + 1, timeline.Count - timelineIndex - 1);
        }
        Level f = plan.Floor();
        timeline.Add(new HistoryEntry {
            json = plan.Json(),
            timestamp = DateTime.Now,
            label = string.IsNullOrWhiteSpace(label) ? "Edição" : label,
            walls = f.walls.Count,
            items = f.items != null ? f.items.Count : 0,
            levels = plan.levels.Count,
            levelName = f.name
        });
        while (timeline.Count > 30) timeline.RemoveAt(0);
        timelineIndex = timeline.Count - 1;
    }

    void StepUndo() { if (timelineIndex > 0 && drag < 0) JumpToHistory(timelineIndex - 1); }
    void StepRedo() { if (timelineIndex < timeline.Count - 1 && drag < 0) JumpToHistory(timelineIndex + 1); }

    void JumpToHistory(int index) {
        if (index < 0 || index >= timeline.Count) return;
        timelineIndex = index;
        Restore(timeline[index].json);
        dirty = true;
    }

    void Reset(Plan p, bool done) {
        plan = p;
        closed = done;
        dirty = false;
        drag = -1;
        anchor = null;
        ClearSelection();
        timeline.Clear();
        timelineIndex = -1;
        SyncControlsFromPlan();
        View(false);
        Fit();
        PushHistory(done ? "Projeto carregado" : "Novo projeto");
        Tool(done ? "Selecionar" : "Contorno");
    }

    void SyncControlsFromPlan() {
        refreshing = true;
        title.Text = plan.name ?? "Minha casa";
        clientBox.Text = plan.clientName ?? "";
        notesBox.Text = plan.notes ?? "";
        heights.SelectedItem = heights.Items.Cast<double>().OrderBy(x => Math.Abs(x - plan.heightM)).First();
        floorBox.SelectedIndex = Math.Max(0, Array.FindIndex(Styles.Floors, x => x.code == plan.floorStyle));
        wallBox.SelectedIndex = Math.Max(0, Array.FindIndex(Styles.Walls, x => x.code == plan.wallStyle));
        compassSlider.Value = Math.Max(0.0, Math.Min(359.0, plan.compassAngleDeg));
        Get<TextBlock>("CompassValue").Text = plan.compassAngleDeg.ToString("0") + "°";
        refreshing = false;
    }

    void Tool(string t) {
        pendingItem = null;
        mode = t;
        anchor = null;
        foreach (var kv in tools) {
            bool allowed = closed ? kv.Key != "Contorno" : (kv.Key == "Contorno" || kv.Key == "Mover canto" || kv.Key == "Retângulo");
            kv.Value.IsEnabled = allowed;
            bool active = (kv.Key == t);
            kv.Value.Background = active ? accentBg : railBg;
            kv.Value.Foreground = active ? inkDark : inkLight;
            kv.Value.BorderBrush = active ? accentBg : railBorder;
        }
        string help;
        if (t == "Contorno") help = "Clique nos cantos em sequência e volte ao primeiro ponto (ou Enter) para fechar.";
        else if (t == "Retângulo") help = closed ? "Clique em dois cantos opostos para criar um cômodo interno." : "Clique em dois cantos opostos para fechar a planta retangular.";
        else if (t == "Mover canto") help = "Arraste um canto do contorno externo. As paredes e a área acompanham.";
        else if (t == "Selecionar") help = "Clique em uma parede, vão, cota ou rótulo para editar no Inspetor.";
        else if (t == "Altura") help = "Clique em uma parede para ajustar altura e espessura (Push/Pull) no Inspetor.";
        else if (t == "Parede" || t == "Cota") help = "Marque o ponto inicial e o final. Eixos e alinhamento ajudam na precisão. Esc cancela.";
        else if (t == "Rótulo") help = "Clique no interior de um ambiente para inserir o nome.";
        else if (t == "Remover") help = "Clique em um vão, cota, rótulo ou parede interna para remover.";
        else help = "Clique sobre uma parede para inserir: " + t + ".";
        Hint(help);
        Refresh();
    }

    void Hint(string s) { Get<TextBlock>("Hint").Text = s; }

    void RebuildLevelStrip() {
        StackPanel strip = Get<StackPanel>("LevelStrip");
        strip.Children.Clear();
        foreach (Level lvl in plan.levels) {
            Level current = lvl;
            bool active = (lvl.id == plan.activeLevelId);
            var b = new Button {
                Content = current.name,
                Padding = new Thickness(9, 4, 9, 4),
                Margin = new Thickness(1, 0, 1, 0),
                Background = active ? sageBox : railBg,
                Foreground = active ? sageFg : ColorOf("#AAB5AC"),
                BorderBrush = active ? sageFg : railBorder
            };
            b.Click += delegate {
                pendingItem = null;
                plan.activeLevelId = current.id;
                ClearSelection();
                Refresh();
            };
            strip.Children.Add(b);
        }
        if (plan.levels.Count > 1) {
            var rem = new Button {
                Content = "−", ToolTip = "Remover pavimento atual",
                Padding = new Thickness(8, 4, 8, 4), Margin = new Thickness(3, 0, 0, 0),
                Background = ColorOf("#361D19"), Foreground = ColorOf("#E08675"), BorderBrush = ColorOf("#E08675")
            };
            rem.Click += delegate {
                if (MessageBox.Show(win, "Remover o pavimento '" + plan.Floor().name + "'?", "KH Engenharia", MessageBoxButton.YesNo) != MessageBoxResult.Yes) return;
                string before = plan.Json();
                plan.RemoveActiveLevel();
                ClearSelection();
                Commit(before, "Pavimento removido");
            };
            strip.Children.Add(rem);
        }
    }

    void UpdateBudgetSummary() {
        if (!closed) {
            Get<TextBlock>("BudgetQuickTotal").Text = "R$ —";
            Get<TextBlock>("BudgetQuickMeta").Text = "Feche o contorno para calcular quantitativos.";
            Get<TextBlock>("ItemsNote").Visibility = Visibility.Collapsed;
            return;
        }
        TakeoffResult t = Takeoff.Calculate(plan, settings.defaultBdiPercent);
        Get<TextBlock>("BudgetQuickTotal").Text = "R$ " + t.grandTotal.ToString("N2", Styles.PtBr);
        Get<TextBlock>("BudgetQuickMeta").Text =
            "Piso c/ perda: " + t.floorAreaWithWasteSqM.ToString("N1", Styles.PtBr) + " m² · " +
            "Tinta: " + t.paintLitersNeeded.ToString("N1", Styles.PtBr) + " L (" + t.paintCans36L + " gal.) · " +
            "BDI " + t.bdiPercent.ToString("0.##", Styles.PtBr) + "%";
        TextBlock note = Get<TextBlock>("ItemsNote");
        if (t.itemCount > 0) {
            note.Text = "Mobiliário • " + t.itemCount + " itens  |  " + t.furnitureCost.ToString("C", Styles.PtBr);
            note.Visibility = Visibility.Visible;
        } else {
            note.Visibility = Visibility.Collapsed;
        }
    }

    void UpdateInspector() {
        StackPanel panel = Get<StackPanel>("SelectionPanel");
        panel.Children.Clear();
        Level f = plan.Floor();

        Wall sw = selectedWallId != null ? f.walls.FirstOrDefault(w => w.id == selectedWallId) : null;
        Opening so = selectedOpeningId != null ? f.openings.FirstOrDefault(o => o.id == selectedOpeningId) : null;
        Dimension sd = selectedDimId != null ? f.dimensions.FirstOrDefault(d => d.id == selectedDimId) : null;
        PlanLabel sl = selectedLabelId != null ? f.labels.FirstOrDefault(l => l.id == selectedLabelId) : null;

        if (sw != null) {
            panel.Children.Add(new TextBlock { Text = "Parede selecionada", FontSize = 12, FontWeight = FontWeights.SemiBold, Foreground = ColorOf("#E0B06A") });
            panel.Children.Add(new TextBlock {
                Text = "Extensão: " + sw.Length().ToString("N2", Styles.PtBr) + " m  ·  Ângulo: " + sw.AngleDeg().ToString("0") + "°",
                FontSize = 11, Foreground = ColorOf("#AAB5AC"), Margin = new Thickness(0, 3, 0, 6)
            });
            var hBox = DarkInput(sw.height.ToString("0.00", Styles.PtBr));
            var tBox = DarkInput((sw.thickness * 100.0).ToString("0.0", Styles.PtBr));
            panel.Children.Add(new TextBlock { Text = "Altura (m) — Push/Pull", FontSize = 10, Foreground = ColorOf("#8F9991") });
            panel.Children.Add(hBox);
            panel.Children.Add(new TextBlock { Text = "Espessura (cm)", FontSize = 10, Foreground = ColorOf("#8F9991") });
            panel.Children.Add(tBox);
            var apply = DialogBtn("Aplicar à parede", true);
            apply.Margin = new Thickness(0, 4, 0, 0);
            apply.Click += delegate {
                string before = plan.Json();
                sw.height = Math.Max(1.2, Math.Min(4.5, ParseNum(hBox.Text, sw.height)));
                sw.thickness = Math.Max(0.08, Math.Min(0.40, ParseNum(tBox.Text, sw.thickness * 100.0) / 100.0));
                Commit(before, "Parede ajustada");
            };
            panel.Children.Add(apply);
            if (!plan.IsPerimeterWall(sw)) {
                var del = DialogBtn("Remover parede", false);
                del.Margin = new Thickness(0, 4, 0, 0);
                del.Foreground = ColorOf("#E08675");
                del.Click += delegate { DeleteSelected(); };
                panel.Children.Add(del);
            }
            return;
        }

        if (so != null) {
            panel.Children.Add(new TextBlock { Text = so.LabelPt(), FontSize = 12, FontWeight = FontWeights.SemiBold, Foreground = ColorOf("#8FC49E") });
            var typeCombo = new ComboBox { Background = ColorOf("#D8DDD6"), Foreground = ColorOf("#141815"), Margin = new Thickness(0, 4, 0, 4) };
            foreach (OpeningSpec spec in Styles.Openings) typeCombo.Items.Add(spec.labelPt);
            typeCombo.SelectedIndex = Math.Max(0, Array.FindIndex(Styles.Openings, x => x.code == so.type));
            var wBox = DarkInput(so.widthM.ToString("0.00", Styles.PtBr));
            var hBox = DarkInput(so.heightM.ToString("0.00", Styles.PtBr));
            var eBox = DarkInput(so.elevationM.ToString("0.00", Styles.PtBr));
            panel.Children.Add(new TextBlock { Text = "Tipo", FontSize = 10, Foreground = ColorOf("#8F9991") }); panel.Children.Add(typeCombo);
            panel.Children.Add(new TextBlock { Text = "Largura (m)", FontSize = 10, Foreground = ColorOf("#8F9991") }); panel.Children.Add(wBox);
            panel.Children.Add(new TextBlock { Text = "Altura (m)", FontSize = 10, Foreground = ColorOf("#8F9991") }); panel.Children.Add(hBox);
            panel.Children.Add(new TextBlock { Text = "Peitoril (m)", FontSize = 10, Foreground = ColorOf("#8F9991") }); panel.Children.Add(eBox);
            var apply = DialogBtn("Aplicar ao vão", true);
            apply.Margin = new Thickness(0, 4, 0, 0);
            apply.Click += delegate {
                string before = plan.Json();
                OpeningSpec spec = Styles.Openings[Math.Max(0, typeCombo.SelectedIndex)];
                so.type = spec.code;
                so.widthM = ParseNum(wBox.Text, so.widthM);
                so.heightM = ParseNum(hBox.Text, so.heightM);
                so.elevationM = ParseNum(eBox.Text, so.elevationM);
                Commit(before, "Vão editado");
            };
            var del = DialogBtn("Remover vão", false);
            del.Margin = new Thickness(0, 4, 0, 0);
            del.Foreground = ColorOf("#E08675");
            del.Click += delegate { DeleteSelected(); };
            panel.Children.Add(apply); panel.Children.Add(del);
            return;
        }

        if (sd != null) {
            panel.Children.Add(new TextBlock { Text = "Cota: " + sd.FormatText(), FontSize = 12, FontWeight = FontWeights.SemiBold, Foreground = ColorOf("#C0D0B8") });
            var offBox = DarkInput(sd.offsetM.ToString("0.00", Styles.PtBr));
            panel.Children.Add(new TextBlock { Text = "Afastamento (m)", FontSize = 10, Foreground = ColorOf("#8F9991"), Margin = new Thickness(0, 4, 0, 0) });
            panel.Children.Add(offBox);
            var apply = DialogBtn("Aplicar", true);
            apply.Margin = new Thickness(0, 4, 0, 0);
            apply.Click += delegate {
                string before = plan.Json();
                sd.offsetM = ParseNum(offBox.Text, sd.offsetM);
                sd.unit = ActiveUnit();
                Commit(before, "Cota ajustada");
            };
            var del = DialogBtn("Remover cota", false);
            del.Margin = new Thickness(0, 4, 0, 0);
            del.Foreground = ColorOf("#E08675");
            del.Click += delegate { DeleteSelected(); };
            panel.Children.Add(apply); panel.Children.Add(del);
            return;
        }

        if (sl != null) {
            panel.Children.Add(new TextBlock { Text = "Rótulo de ambiente", FontSize = 12, FontWeight = FontWeights.SemiBold, Foreground = ColorOf("#F0F1ED") });
            var txtBox = DarkInput(sl.text);
            panel.Children.Add(txtBox);
            var apply = DialogBtn("Salvar texto", true);
            apply.Margin = new Thickness(0, 4, 0, 0);
            apply.Click += delegate {
                string before = plan.Json();
                sl.text = txtBox.Text.Trim();
                Commit(before, "Rótulo renomeado");
            };
            var del = DialogBtn("Remover rótulo", false);
            del.Margin = new Thickness(0, 4, 0, 0);
            del.Foreground = ColorOf("#E08675");
            del.Click += delegate { DeleteSelected(); };
            panel.Children.Add(apply); panel.Children.Add(del);
            return;
        }

        panel.Children.Add(new TextBlock { Text = "Nada selecionado", FontSize = 12, FontWeight = FontWeights.SemiBold, Foreground = ColorOf("#F0F1ED") });
        panel.Children.Add(new TextBlock {
            Text = "Use Selecionar ou Altura para editar paredes, portas, janelas, cotas ou rótulos.",
            FontSize = 11, Foreground = ColorOf("#8F9991"), TextWrapping = TextWrapping.Wrap, Margin = new Thickness(0, 4, 0, 0)
        });
    }

    void Refresh() {
        Level f = plan.Floor();
        Get<TextBlock>("Area").Text = plan.outline.Count < 3 ? "— m²" : plan.Area().ToString("N2", Styles.PtBr) + " m²";
        Get<TextBlock>("Stats").Text = closed
            ? f.walls.Count + " paredes · " + f.openings.Count + (f.openings.Count == 1 ? " vão" : " vãos") + " · " + f.labels.Count + " rót."
            : plan.outline.Count + " cantos marcados";
        Get<Border>("TipBox").Visibility = (plan.outline.Count == 0 && anchor == null) ? Visibility.Visible : Visibility.Collapsed;
        Btn("Finish").IsEnabled = !closed && plan.outline.Count >= 3;
        Btn("Undo").IsEnabled = timelineIndex > 0;
        Btn("Redo").IsEnabled = timelineIndex < timeline.Count - 1;
        Btn("Save").IsEnabled = closed;
        Btn("Export").IsEnabled = closed && !orbit;
        Btn("View3").IsEnabled = closed;
        Btn("Exact").IsEnabled = closed;
        Btn("AddLevel").IsEnabled = closed;
        Get<StackPanel>("Tools").IsEnabled = !orbit;
        Btn("View3").Background = orbit ? accentBg : railBg; Btn("View3").Foreground = orbit ? inkDark : inkLight;
        Btn("View2").Background = orbit ? railBg : accentBg; Btn("View2").Foreground = orbit ? inkLight : inkDark;
        RebuildLevelStrip();
        UpdateBudgetSummary();
        UpdateInspector();
        if (orbit) BuildScene();
        InvalidateVisual();
    }

    void View(bool three) {
        orbit = three && closed;
        scene.Visibility = orbit ? Visibility.Visible : Visibility.Collapsed;
        Visibility = orbit ? Visibility.Collapsed : Visibility.Visible;
        if (orbit) {
            Hint("Arraste para girar o modelo 3D. Use a roda para aproximar. Troque a luz no canto superior direito.");
            Get<TextBlock>("ScaleInfo").Text = "Vista 3D · " + Styles.LightByCode(ActiveLight()).labelPt;
            BuildScene();
        }
        Btn("View3").Background = orbit ? accentBg : railBg; Btn("View3").Foreground = orbit ? inkDark : inkLight;
        Btn("View2").Background = orbit ? railBg : accentBg; Btn("View2").Foreground = orbit ? inkLight : inkDark;
        Btn("Export").IsEnabled = closed && !orbit;
        Get<StackPanel>("Tools").IsEnabled = !orbit;
    }

    void Fit() {
        zoom = 1.0; yaw = -0.55; tilt = 0.72; pan = new Vector(); scale = 43.0;
        if (plan.outline.Count > 0) {
            var xs = plan.outline.Select(a => a.x);
            var zs = plan.outline.Select(a => a.z);
            double w = Math.Max(1.0, xs.Max() - xs.Min());
            double d = Math.Max(1.0, zs.Max() - zs.Min());
            double aw = Math.Max(200.0, stage.ActualWidth - 150.0);
            double ah = Math.Max(200.0, stage.ActualHeight - 150.0);
            scale = Math.Max(8.0, Math.Min(120.0, Math.Min(aw / w, ah / d)));
            pan = new Vector(-(xs.Min() + xs.Max()) / 2.0 * scale, -(zs.Min() + zs.Max()) / 2.0 * scale);
        }
        if (orbit) Camera();
        InvalidateVisual();
    }

    void Commit(string before, string label) {
        try {
            if (closed) {
                if (!plan.Valid()) throw new Exception("O contorno se cruza ou tem um lado muito curto.");
                plan.ValidateOpenings();
            }
            if (before != plan.Json()) {
                plan.updatedAtMillis = JsonUtil.EpochMs();
                PushHistory(label);
                dirty = true;
            }
            Refresh();
        } catch (Exception e) {
            Restore(before);
            Hint(e.Message);
        }
    }

    void Restore(string data) {
        pendingItem = null;
        plan = Plan.Read(data);
        closed = plan.Floor().walls.Count > 0;
        SyncControlsFromPlan();
        if (!closed) View(false);
        Refresh();
    }

    void Finish() {
        if (closed) return;
        string before = plan.Json();
        plan.Close();
        closed = true;
        Commit(before, "Contorno fechado");
        Tool("Selecionar");
    }

    void Open() {
        if (!Discard()) return;
        var dialog = new OpenFileDialog { Filter = "Planta / Backup KH|*.json" };
        if (dialog.ShowDialog(win) != true) return;
        string rawJson = File.ReadAllText(dialog.FileName);
        var multi = Plan.PeekStateProjects(rawJson);
        Plan data;
        if (multi.Count > 1) {
            data = PickProjectFromState(multi);
            if (data == null) return;
        } else {
            data = Plan.Import(rawJson);
        }
        original = dialog.FileName;
        Reset(data, true);
        Hint("Projeto aberto (" + data.levels.Count + " pavimento(s)). Campos adicionais preservados ao salvar.");
    }

    Plan PickProjectFromState(List<Dictionary<string, object>> projects) {
        var dlg = DarkDialog("Escolher projeto do backup Android", 440, 380);
        var root = new StackPanel { Margin = new Thickness(18) };
        root.Children.Add(new TextBlock { Text = "Este arquivo contém " + projects.Count + " projetos:", Foreground = ColorOf("#AAB5AC"), Margin = new Thickness(0, 0, 0, 10) });
        var list = new StackPanel();
        Plan chosen = null;
        foreach (var dict in projects) {
            var d = dict;
            string pName = JsonUtil.Str(d, "name", "Projeto sem nome");
            var b = DialogBtn(pName, false);
            b.HorizontalContentAlignment = HorizontalAlignment.Left;
            b.Margin = new Thickness(0, 0, 0, 6);
            b.Click += delegate {
                chosen = Plan.Import(JsonUtil.Make().Serialize(d));
                dlg.DialogResult = true;
            };
            list.Children.Add(b);
        }
        root.Children.Add(new ScrollViewer { Content = list, MaxHeight = 250 });
        dlg.Content = root;
        return dlg.ShowDialog() == true ? chosen : null;
    }

    void Save() {
        var dialog = new SaveFileDialog { Filter = "Planta KH|*.json", FileName = "Planta-" + plan.name.Replace(' ', '_') + ".json" };
        if (dialog.ShowDialog(win) != true) return;
        string json = plan.Backup();
        File.WriteAllText(dialog.FileName, json);
        dirty = false;
        original = dialog.FileName;
        Hint("Projeto salvo em " + dialog.FileName);
    }

    void Export() {
        var dlg = new SaveFileDialog { Filter = "Imagem PNG|*.png", FileName = "Planta-" + plan.name.Replace(' ', '_') + ".png" };
        if (dlg.ShowDialog(win) != true) return;
        Vector oldPan = pan;
        double oldScale = scale;
        var visual = new DrawingVisual();
        try {
            Fit();
            using (DrawingContext dc = visual.RenderOpen()) Draw(dc, true);
        } finally {
            pan = oldPan; scale = oldScale; InvalidateVisual();
        }
        var bmp = new RenderTargetBitmap(Math.Max(100, (int)ActualWidth * 2), Math.Max(100, (int)ActualHeight * 2), 192, 192, PixelFormats.Pbgra32);
        bmp.Render(visual);
        var encoder = new PngBitmapEncoder();
        encoder.Frames.Add(BitmapFrame.Create(bmp));
        using (Stream stream = File.Create(dlg.FileName)) encoder.Save(stream);
        Hint("Prancha PNG exportada com carimbo KH Engenharia.");
    }
}
