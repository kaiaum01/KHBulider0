using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Markup;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Reflection;
using Microsoft.Win32;

[assembly:AssemblyVersion("2.5.0.0")]
[assembly:AssemblyProduct("KH Engenharia")]
public partial class Studio : FrameworkElement {
    readonly Window win;
    T Get<T>(string id) where T:FrameworkElement {return (T)win.FindName(id);}
    Button Btn(string id){return Get<Button>(id);}
    void Bind(string id,Action a){Btn(id).Click+=delegate{Safe(a);};}
    void Safe(Action a){try{a();}catch(Exception e){MessageBox.Show(win,e.Message,"KH Engenharia");}}
    Plan plan=new Plan();
    readonly Stack<string> undo=new Stack<string>(),redo=new Stack<string>();
    readonly Dictionary<string,Button> tools=new Dictionary<string,Button>();
    string mode="Contorno",original="",dragState;
    bool closed,dirty,orbit,panning,refreshing;
    int drag=-1;
    double scale=43,yaw=-.55,tilt=.72,zoom=1;
    Vector pan;
    Point last,cursor;
    Point? anchor;
    static Brush ColorOf(string s){return (Brush)new BrushConverter().ConvertFromString(s);}
    static readonly Brush ink=ColorOf("#1B3543"),accent=ColorOf("#087569"),light=ColorOf("#EDF3F5");
    Grid stage;
    Viewport3D scene;
    TextBox title;
    ComboBox heights;
    [STAThread] public static int Main(string[] args) {
        CultureInfo.CurrentCulture=new CultureInfo("pt-BR");
        try{
            var app=new Application();
            var studio=new Studio();
            if(args.Contains("--check")) {studio.Check();return 0;}
            app.Run(studio.win);return 0;
        }catch(Exception e){
            if(args.Contains("--check"))File.WriteAllText(Assembly.GetExecutingAssembly().Location+".log",e.ToString());
            else MessageBox.Show(e.Message,"KH Engenharia");
            return 1;
        }
    }
    Studio(){
        using(var stream=Assembly.GetExecutingAssembly().GetManifestResourceStream("Studio.xaml"))
            win=(Window)XamlReader.Load(stream);
        stage=Get<Grid>("Stage");stage.Children.Insert(0,this);
        scene=Get<Viewport3D>("Scene");title=Get<TextBox>("TitleBox");heights=Get<ComboBox>("HeightBox");
        foreach(var h in new[]{2.4,2.5,2.6,2.7,2.8,3.0,3.2,3.5,4.0})heights.Items.Add(h);
        heights.SelectedItem=2.7;
        heights.SelectionChanged+=delegate{
            if(refreshing||heights.SelectedItem==null)return;
            var before=plan.Json();
            plan.heightM=plan.Floor().heightM=(double)heights.SelectedItem;
            foreach(var w in plan.Floor().walls)w.height=plan.heightM;
            Commit(before);
        };
        title.TextChanged+=delegate{if(!refreshing){plan.name=title.Text;dirty=true;}};
        foreach(string t in new[]{"Contorno","Mover canto","Divisória","Porta","Janela","Cota","Remover"}){
            var b=new Button{Content=t,HorizontalContentAlignment=HorizontalAlignment.Left};
            b.Click+=delegate{Tool(t);};tools.Add(t,b);Get<StackPanel>("Tools").Children.Add(b);
        }
        foreach(string id in new[]{"Dims","Snap"})Get<CheckBox>(id).Click+=delegate{InvalidateVisual();};
        Bind("Finish",Finish);Bind("Fit",Fit);Bind("View2",()=>View(false));Bind("View3",()=>View(true));
        Bind("New",()=>{if(Discard())Reset(new Plan(),false);});
        Bind("Open",Open);Bind("Save",Save);Bind("Export",Export);
        Bind("Undo",()=>History(undo,redo));Bind("Redo",()=>History(redo,undo));
        Bind("Android",OpenAndroid);
        stage.MouseDown+=Down;stage.MouseMove+=Move;stage.MouseUp+=Up;
        stage.MouseWheel+=(s,e)=>{
            if(orbit){zoom=Math.Max(.3,Math.Min(5,zoom*Math.Pow(1.15,e.Delta/120.0)));Camera();return;}
            var at=e.GetPosition(this);var p=World(at);
            scale=Math.Max(6,Math.Min(280,scale*Math.Pow(1.15,e.Delta/120.0)));
            pan+=at-Screen(p);InvalidateVisual();
        };
        win.PreviewKeyDown+=(s,e)=>{
            if(title.IsKeyboardFocusWithin)return;
            if(e.Key==Key.Escape){anchor=null;InvalidateVisual();}
            if(e.Key==Key.Enter && !closed)Safe(Finish);
            if(Keyboard.Modifiers==ModifierKeys.Control){
                if(e.Key==Key.Z)History(undo,redo);
                if(e.Key==Key.Y)History(redo,undo);
                if(e.Key==Key.S)Safe(Save);
                if(e.Key==Key.O)Safe(Open);
            }
        };
        win.Closing+=(s,e)=>{e.Cancel=!Discard();};
        Tool("Contorno");
    }
    bool Discard(){return !dirty||MessageBox.Show(win,"Descartar as alterações não salvas?","KH Engenharia",MessageBoxButton.YesNo)==MessageBoxResult.Yes;}
    void Reset(Plan p,bool done){
        plan=p;closed=done;dirty=false;drag=-1;undo.Clear();redo.Clear();
        refreshing=true;title.Text=p.name;heights.SelectedItem=p.heightM;refreshing=false;
        View(false);Fit();Tool(done?"Mover canto":"Contorno");
    }
    void Tool(string t){
        mode=t;anchor=null;
        foreach(var kv in tools){
            kv.Value.IsEnabled=closed?kv.Key!="Contorno":kv.Key=="Contorno"||kv.Key=="Mover canto";
            kv.Value.Background=t==kv.Key?accent:light;kv.Value.Foreground=t==kv.Key?Brushes.White:ink;
        }
        string help=t=="Contorno"?"Clique nos cantos e depois no primeiro ponto para fechar. Enter também fecha.":
            t=="Mover canto"?"Arraste um canto. O contorno e a área acompanham o mouse.":
            t=="Remover"?"Clique em um vão, cota ou divisória para remover.":
            t=="Cota"||t=="Divisória"?"Marque o início e o fim. Esc cancela o primeiro ponto.":"Clique na parede para inserir uma "+t.ToLower()+".";
        Hint(help);Refresh();
    }
    void Hint(string s){Get<TextBlock>("Hint").Text=s;}
    void Refresh(){
        var f=plan.Floor();
        Get<TextBlock>("Area").Text=plan.outline.Count<3?"— m²":plan.Area().ToString("N2")+" m²";
        Get<TextBlock>("Stats").Text=closed?f.walls.Count+" paredes  •  "+f.openings.Count+(f.openings.Count==1?" vão":" vãos"):plan.outline.Count+" cantos marcados";
        Get<TextBlock>("Tip").Visibility=plan.outline.Count==0?Visibility.Visible:Visibility.Collapsed;
        Btn("Finish").IsEnabled=!closed&&plan.outline.Count>=3;
        Btn("Undo").IsEnabled=undo.Count>0;Btn("Redo").IsEnabled=redo.Count>0;
        Btn("Save").IsEnabled=closed;Btn("Export").IsEnabled=closed&&!orbit;
        Btn("View3").IsEnabled=closed;
        Get<StackPanel>("Tools").IsEnabled=!orbit;
        Btn("View3").Background=orbit?accent:light;Btn("View3").Foreground=orbit?Brushes.White:ink;
        Btn("View2").Background=orbit?light:accent;Btn("View2").Foreground=orbit?ink:Brushes.White;
        if(orbit)BuildScene();
        InvalidateVisual();
    }
    void View(bool three){
        orbit=three&&closed;
        scene.Visibility=orbit?Visibility.Visible:Visibility.Collapsed;
        Visibility=orbit?Visibility.Collapsed:Visibility.Visible;
        Tool(mode);
        if(orbit){Hint("Arraste para girar a casa. Use a roda para aproximar.");Get<TextBlock>("ScaleInfo").Text="Vista 3D";}
    }
    void Fit(){
        zoom=1;yaw=-.55;tilt=.72;pan=new Vector();scale=43;
        if(plan.outline.Count>0){
            var xs=plan.outline.Select(a=>a.x);var zs=plan.outline.Select(a=>a.z);
            scale=Math.Max(.1,Math.Min(120,Math.Min((stage.ActualWidth-140)/Math.Max(1,xs.Max()-xs.Min()),(stage.ActualHeight-140)/Math.Max(1,zs.Max()-zs.Min()))));
            pan=new Vector(-(xs.Min()+xs.Max())/2*scale,-(zs.Min()+zs.Max())/2*scale);
        }
        if(orbit)Camera();InvalidateVisual();
    }
    void Commit(string before){
        try{
            if(closed){if(!plan.Valid())throw new Exception("O contorno se cruza ou tem um lado muito curto.");plan.ValidateOpenings();}
            if(before!=plan.Json()){undo.Push(before);redo.Clear();dirty=true;}
            Refresh();
        }catch(Exception e){Restore(before);Hint(e.Message);}
    }
    void Restore(string data){
        string n=title.Text;plan=Plan.Read(data);plan.name=n;closed=plan.Floor().walls.Count>0;
        refreshing=true;heights.SelectedItem=plan.heightM;refreshing=false;
        if(!closed)View(false);
        Tool(!closed?"Contorno":mode=="Contorno"?"Mover canto":mode);
    }
    void History(Stack<string> from,Stack<string> to){
        if(from.Count==0||drag>=0)return;
        to.Push(plan.Json());Restore(from.Pop());dirty=true;
    }
    void Finish(){
        if(closed)return;
        var before=plan.Json();plan.Close();closed=true;Commit(before);Tool("Mover canto");
    }
    void Open(){
        if(!Discard())return;
        var dialog=new OpenFileDialog{Filter="Planta KH|*.json"};
        if(dialog.ShowDialog(win)!=true)return;
        var data=Plan.Import(File.ReadAllText(dialog.FileName));
        original=dialog.FileName;Reset(data,true);
        Hint("Importação da geometria do térreo. Salve como cópia para preservar os demais dados do original.");
    }
    void Save(){
        var dialog=new SaveFileDialog{Filter="Planta KH|*.json",FileName="Planta-KH.json"};
        if(dialog.ShowDialog(win)!=true)return;
        if(string.Equals(dialog.FileName,original,StringComparison.OrdinalIgnoreCase))throw new Exception("Escolha outro nome para manter o original.");
        var json=plan.Backup();File.WriteAllText(dialog.FileName,json);dirty=false;Hint("Planta salva em "+dialog.FileName);
    }
    void Export(){
        var dlg=new SaveFileDialog{Filter="Imagem PNG|*.png",FileName="Planta-KH.png"};
        if(dlg.ShowDialog(win)!=true)return;
        var oldPan=pan;var oldScale=scale;var visual=new DrawingVisual();
        try{Fit();using(var dc=visual.RenderOpen())Draw(dc,true);}finally{pan=oldPan;scale=oldScale;InvalidateVisual();}
        var bmp=new RenderTargetBitmap((int)ActualWidth*2,(int)ActualHeight*2,192,192,PixelFormats.Pbgra32);
        bmp.Render(visual);var encoder=new PngBitmapEncoder();encoder.Frames.Add(BitmapFrame.Create(bmp));
        using(var stream=File.Create(dlg.FileName))encoder.Save(stream);
        Hint("Imagem exportada.");
    }
}
