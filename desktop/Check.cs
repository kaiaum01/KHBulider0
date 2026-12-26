using System;
using System.IO;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Imaging;

public partial class Studio {
    static void Assert(bool ok){if(!ok)throw new Exception("Falha na verificação do editor.");}
    void Check(){
        var p=new Plan();
        foreach(var pt in new[]{new Point(1,2),new Point(7,2),new Point(7,4),new Point(4,4),new Point(4,7),new Point(1,7)})p.outline.Add(XY.From(pt));
        Assert(p.Valid()&&p.Area()==21);
        p.Close();
        var wall=p.Floor().walls[0];
        p.Floor().openings.Add(new Opening{id="door",type="DOOR",wallId=wall.id,t=.5,widthM=.9,heightM=2.1});
        var copy=Plan.Import(p.Backup());
        Assert(copy.Area()==21 && copy.P(0).X==-3 && copy.Floor().openings.Count==1);
        Reset(copy,true);
        var old=plan.Json();
        plan.Move(0,new Point(-4,-2.5));Commit(old);History(undo,redo);
        Assert(plan.Area()==21);
        var root=(FrameworkElement)win.Content;
        root.Measure(new Size(1240,800));root.Arrange(new Rect(0,0,1240,800));root.UpdateLayout();
        Assert(ActualWidth>400 && ActualHeight>300);
        Fit();BuildScene();Assert(scene.Children.Count==1);
        var output=Environment.GetEnvironmentVariable("KH_PREVIEW_DIR");
        if(!String.IsNullOrEmpty(output)){
            var bitmap=new RenderTargetBitmap(1240,800,96,96,PixelFormats.Pbgra32);
            root.UpdateLayout();
            bitmap.Render(root);
            var png=new PngBitmapEncoder();png.Frames.Add(BitmapFrame.Create(bitmap));
            using(var s=File.Create(Path.Combine(output,"studio.png")))png.Save(s);
            File.WriteAllText(Path.Combine(output,"sample.json"),plan.Backup());
        }
    }
}
