using System;
using System.Collections.Generic;
using System.Globalization;
using System.Linq;
using System.IO;
using System.IO.Compression;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Media.Media3D;
using System.Web.Script.Serialization;

public class FurnitureSpec {
    public string id, namePt, categoryPt, creator, license, modelPath, iconPath;
    public double widthCm, depthCm, heightCm;
    public override string ToString() { return categoryPt + "    /    " + namePt; }
}
public partial class Studio {
    PlacedItem pendingItem;
    readonly Dictionary<string,MeshGeometry3D> meshes = new Dictionary<string,MeshGeometry3D>();
    static ZipArchive CatalogPack() {
        return new ZipArchive(typeof(Studio).Assembly.GetManifestResourceStream("catalog.pack"),ZipArchiveMode.Read);
    }
    static Dictionary<string,FurnitureSpec> LoadCatalog() {
        using(var archive = CatalogPack())
        using(var reader = new StreamReader(archive.GetEntry("catalog.json").Open()))
            return new JavaScriptSerializer().Deserialize<List<FurnitureSpec>>(reader.ReadToEnd()).ToDictionary(i=>i.id);
    }
    static readonly Dictionary<string,FurnitureSpec> catalog = LoadCatalog();
    internal static FurnitureSpec Spec(PlacedItem item) {
        FurnitureSpec spec;
        return catalog.TryGetValue(item.modelId??"",out spec) ? spec :
            new FurnitureSpec { namePt="Item importado",widthCm=60,depthCm=60,heightCm=65 };
    }
    void Furniture() {
        var panel = new StackPanel();
        var dlg = Workspace("Mobiliário • "+catalog.Count+" modelos",760,550,panel);
        var search = Field(panel,"BUSCAR POR NOME OU AMBIENTE","");
        var row = Actions(panel);
        var list = Results(row,325); list.Width=395;
        var preview = new StackPanel { Width=260, Margin=new Thickness(20,0,0,0) };
        row.Children.Add(preview);
        var icon = new Image { Height=165, Stretch=Stretch.Uniform };
        preview.Children.Add(icon);
        var info = new TextBlock { TextWrapping=TextWrapping.Wrap, Margin=new Thickness(3,15,0,0), FontSize=14 };
        preview.Children.Add(info);
        list.SelectionChanged += delegate {
            var spec = list.SelectedItem as FurnitureSpec;
            icon.Source=null; info.Text="";
            if(spec==null) return;
            using(var archive=CatalogPack())
            using(var raw=archive.GetEntry(spec.iconPath).Open())
            using(var input=new MemoryStream()) {
                raw.CopyTo(input); input.Position=0;
                var bitmap=new BitmapImage(); bitmap.BeginInit(); bitmap.CacheOption=BitmapCacheOption.OnLoad;
                bitmap.StreamSource=input; bitmap.EndInit(); bitmap.Freeze(); icon.Source=bitmap;
            }
            info.Text=spec.namePt+"\n"+spec.widthCm+" × "+spec.depthCm+" × "+spec.heightCm+" cm\n\n"+spec.creator+"  •  "+spec.license+
                (spec.license.StartsWith("CC-BY") ? "\ncreativecommons.org/licenses/by/3.0/" : "");
        };
        Action filter=delegate {
            list.ItemsSource=catalog.Values.Where(x=>x.ToString().IndexOf(search.Text.Trim(),StringComparison.CurrentCultureIgnoreCase)>=0).OrderBy(x=>x.ToString()).ToList();
            list.SelectedIndex=list.Items.Count>0 ? 0 : -1;
        };
        search.TextChanged += delegate { filter(); };
        filter();
        var buttons=Actions(panel);
        Action insert=delegate {
            if(!closed) throw new Exception("Feche o contorno da planta antes de colocar os móveis.");
            var spec=list.SelectedItem as FurnitureSpec; if(spec==null) return;
            PrepareItem(new PlacedItem { instanceId=Guid.NewGuid().ToString("N"), modelId=spec.id });
            dlg.Close();
        };
        CommandButton(buttons,"Posicionar na planta",insert,true);
        CommandButton(buttons,"Fechar",dlg.Close);
        list.MouseDoubleClick += delegate { Safe(insert); };
        PresentWorkspace(dlg,"catalog");
    }
    void PrepareItem(PlacedItem item) {
        View(false); Tool("Selecionar"); pendingItem=item;
        Hint(Spec(item).namePt+"   •   Clique para posicionar. Esc cancela. Selecione o móvel para girar ou definir o preço.");
    }
    void PlaceFurniture(Point p) {
        string before=plan.Json();
        var f=plan.Floor();
        f.items.Remove(pendingItem);
        pendingItem.x=p.X; pendingItem.z=p.Y;
        f.items.Add(pendingItem); plan.items=f.items.ToList(); pendingItem=null;
        Commit(before,"Posicionar móvel");
        Hint("Selecione o móvel para mover, girar ou ajustar o preço.");
    }
    void EditItem(PlacedItem item,bool remove) {
        string before=plan.Json();
        if(remove) {
            plan.Floor().items.Remove(item); plan.items=plan.Floor().items.ToList();
            Commit(before,"Remover móvel"); return;
        }
        var panel=new StackPanel();
        var dlg=Workspace(Spec(item).namePt,460,445,panel);
        double price; plan.budget.customItemPrices.TryGetValue(item.modelId,out price);
        var angle=Field(panel,"ROTAÇÃO EM GRAUS",item.rotationDeg.ToString(Styles.PtBr));
        var size=Field(panel,"ESCALA • 0,1 A 10",item.scale.ToString(Styles.PtBr));
        var height=Field(panel,"ELEVAÇÃO EM METROS",item.yOffset.ToString(Styles.PtBr));
        var cost=Field(panel,"PREÇO UNITÁRIO DESTE MODELO EM R$",price.ToString("F2",Styles.PtBr));
        var actions=Actions(panel);
        CommandButton(actions,"Aplicar",delegate {
            double a=ParseNum(angle.Text,Double.NaN), s=ParseNum(size.Text,-1), h=ParseNum(height.Text,-1), v=ParseNum(cost.Text,-1);
            if(!(Math.Abs(a)<=3600 && s>=0.1 && s<=10 && h>=0 && h<=100 && v>=0 && v<1e10)) throw new Exception("Confira os valores informados.");
            item.rotationDeg=a%360; item.scale=s; item.yOffset=h;
            plan.budget.customItemPrices[item.modelId]=v;
            plan.items=plan.Floor().items.ToList(); Commit(before,"Editar móvel"); dlg.Close();
        },true);
        CommandButton(actions,"Mover",delegate { PrepareItem(item); dlg.Close(); });
        CommandButton(actions,"Duplicar",delegate {
            PrepareItem(new PlacedItem { instanceId=Guid.NewGuid().ToString("N"),modelId=item.modelId,rotationDeg=item.rotationDeg,scale=item.scale,yOffset=item.yOffset }); dlg.Close();
        });
        CommandButton(actions,"Excluir",delegate { EditItem(item,true); dlg.Close(); });
        dlg.ShowDialog();
    }
    static bool ContainsItem(PlacedItem item,Point point) {
        var spec=Spec(item);
        Point local=new RotateTransform(-item.rotationDeg).Transform(new Point(point.X-item.x,point.Y-item.z));
        return Math.Abs(local.X)<=spec.widthCm*item.scale/200 && Math.Abs(local.Y)<=spec.depthCm*item.scale/200;
    }
    void DrawItem(DrawingContext dc,PlacedItem item,bool export) {
        var spec=Spec(item); Point center=Screen(new Point(item.x,item.z));
        double w=spec.widthCm*scale*item.scale/100,d=spec.depthCm*scale*item.scale/100;
        if(w<=0 || d<=0) return;
        dc.PushTransform(new RotateTransform(item.rotationDeg,center.X,center.Y));
        dc.DrawRoundedRectangle(ColorOf(export?"#E4ECE4":"#283E33"),new Pen(ColorOf("#75A483"),1.2),new Rect(center.X-w/2,center.Y-d/2,w,d),3,3);
        if(w>22 && d>22) {
            var label = new FormattedText(spec.namePt,Styles.PtBr,FlowDirection.LeftToRight,new Typeface("Segoe UI"),11,export?Brushes.Black:Brushes.WhiteSmoke,VisualTreeHelper.GetDpi(this).PixelsPerDip);
            label.MaxTextWidth=w-6; label.MaxLineCount=1; label.Trimming=TextTrimming.CharacterEllipsis;
            dc.DrawText(label,new Point(center.X-label.Width/2,center.Y-7));
        }
        dc.Pop();
    }
    static MeshGeometry3D ReadObj(Stream stream) {
        var mesh=new MeshGeometry3D();
        using(var reader=new StreamReader(stream)) {
            string line;
            while((line=reader.ReadLine())!=null) {
                if(!line.StartsWith("v ") && !line.StartsWith("f ")) continue;
                var fields=line.Split((char[])null,StringSplitOptions.RemoveEmptyEntries);
                if(fields.Length<4) continue;
                if(fields[0]=="v") {
                    mesh.Positions.Add(new Point3D(Double.Parse(fields[1],CultureInfo.InvariantCulture),Double.Parse(fields[2],CultureInfo.InvariantCulture),Double.Parse(fields[3],CultureInfo.InvariantCulture)));
                } else {
                    int first=0,prev=0;
                    for(int k=1;k<fields.Length && !fields[k].StartsWith("#");k++) {
                        int idx=Int32.Parse(fields[k].Split('/')[0]);
                        idx=idx<0 ? mesh.Positions.Count+idx : idx-1;
                        if(k==1) first=idx;
                        if(k>2) { mesh.TriangleIndices.Add(first); mesh.TriangleIndices.Add(prev); mesh.TriangleIndices.Add(idx); }
                        prev=idx;
                    }
                }
            }
        }
        mesh.Freeze(); return mesh;
    }
    bool AddModel(Model3DGroup group,PlacedItem item,double elevation) {
        var spec=Spec(item); if(spec.modelPath==null) return false;
        MeshGeometry3D mesh;
        if(!meshes.TryGetValue(spec.id,out mesh)) {
            using(var pack=CatalogPack()) mesh=ReadObj(pack.GetEntry(spec.modelPath).Open());
            meshes.Add(spec.id,mesh);
        }
        var b=mesh.Bounds;
        if(b.IsEmpty || b.SizeX*b.SizeY*b.SizeZ==0) return false;
        var matrix=Matrix3D.Identity;
        matrix.Translate(new Vector3D(-b.X-b.SizeX/2,-b.Y,-b.Z-b.SizeZ/2));
        double s=item.scale/100;
        matrix.Scale(new Vector3D(spec.widthCm*s/b.SizeX,spec.heightCm*s/b.SizeY,spec.depthCm*s/b.SizeZ));
        matrix.Rotate(new Quaternion(new Vector3D(0,1,0),-item.rotationDeg));
        matrix.Translate(new Vector3D(item.x,elevation+item.yOffset,item.z));
        var mat=new DiffuseMaterial(ColorOf("#B7A48C"));
        group.Children.Add(new GeometryModel3D(mesh,mat){BackMaterial=mat,Transform=new MatrixTransform3D(matrix)});
        return true;
    }
}
