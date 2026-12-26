using System;
using System.Linq;
using System.Collections.Generic;
using System.Windows;
using System.Web.Script.Serialization;

public class XY {
    public double x,z;
    public Point Value() { return new Point(x,z); }
    public static XY From(Point p) { return new XY{x=p.X,z=p.Y}; }
}
public class Wall {
    public string id;
    public double x1,z1,x2,z2,thickness=.14,height=2.7;
    public Point A() { return new Point(x1,z1); }
    public Point B() { return new Point(x2,z2); }
    public static Wall Make(Point a, Point b, double h) {
        return new Wall{id=Guid.NewGuid().ToString(),x1=a.X,z1=a.Y,x2=b.X,z2=b.Y,height=h};
    }
}
public class Opening {
    public string id,wallId,type;
    public double t,widthM,heightM,elevationM;
    public bool Door() {return type.Contains("DOOR");}
}
public class Dimension {
    public string id,unit="M";
    public double x1,z1,x2,z2,offsetM;
}
public class Level {
    public string id="ground",name="Térreo";
    public double heightM=2.7;
    public List<Wall> walls=new List<Wall>();
    public List<Opening> openings=new List<Opening>();
    public List<Dimension> dimensions=new List<Dimension>();
}
public class Plan {
    public string id=Guid.NewGuid().ToString(),name="Minha casa",activeLevelId="ground";
    public double heightM=2.7,widthM,depthM;
    public List<XY> outline=new List<XY>();
    public List<Level> levels=new List<Level>{new Level()};
    public Level Floor() { return levels.First(l=>l.id==activeLevelId); }
    public Point P(int i) {return outline[i%outline.Count].Value();}
    public double Area() {
        double sum=0;
        for(int i=0;i<outline.Count;i++) sum+=P(i).X*P(i+1).Y-P(i+1).X*P(i).Y;
        return Math.Abs(sum)/2;
    }
    public static double Cross(Point a,Point b,Point c){return Vector.CrossProduct(b-a,c-a);}
    public static double Near(Point p, Point a, Point b,out double t) {
        Vector v=b-a;
        t=Math.Max(0,Math.Min(1,Vector.Multiply(p-a,v)/Math.Max(.000001,v.LengthSquared)));
        return (a+t*v-p).Length;
    }
    public bool Valid() {
        int n=outline.Count;
        if(n<3 || Area()<1) return false;
        for(int i=0;i<n;i++){
            Point a=P(i),b=P(i+1),next=P(i+2);
            if((b-a).Length<.24999 || (Math.Abs(Cross(a,b,next))<1e-7 && (b-a)*(next-b)<0))return false;
            for(int j=i+2;j<n;j++){
                if(i==0 && j==n-1) continue;
                Point c=P(j),d=P(j+1);
                if(new Rect(a,b).IntersectsWith(new Rect(c,d)) && Cross(a,b,c)*Cross(a,b,d)<=0 && Cross(c,d,a)*Cross(c,d,b)<=0)return false;
            }
        }
        return true;
    }
    public void Close(){
        if(!Valid())throw new Exception("Corrija os cantos cruzados ou muito próximos. Área mínima de 1 m².");
        for(int i=0;i<outline.Count;i++)Floor().walls.Add(Wall.Make(P(i),P(i+1),heightM));
    }
    public void Move(int index,Point p) {
        var before=P(index);
        foreach(var w in Floor().walls){
            if(w.A()==before){w.x1=p.X;w.z1=p.Y;}
            if(w.B()==before){w.x2=p.X;w.z2=p.Y;}
        }
        outline[index]=XY.From(p);
    }
    public void ValidateOpenings(){
        foreach(var w in Floor().walls){
            double length=(w.B()-w.A()).Length,last=0;
            if(length<.01) throw new Exception("Parede sem comprimento.");
            foreach(var o in Floor().openings.Where(a=>a.wallId==w.id).OrderBy(a=>a.t)){
                if(o.t*length-o.widthM/2<last-.00001 || o.t*length+o.widthM/2>length+.00001 ||
                   o.heightM+o.elevationM>w.height+.00001 || o.widthM<=0)throw new Exception("O vão não cabe ou coincide com outra abertura.");
                last=o.t*length+o.widthM/2;
            }
        }
    }
    public string Json(){return new JavaScriptSerializer().Serialize(this);}
    public static Plan Read(string json){return new JavaScriptSerializer().Deserialize<Plan>(json);}
    public string Backup(){
        Plan p=Read(Json());
        if(!p.Valid() || p.Floor().walls.Count==0)throw new Exception("Feche o contorno antes de salvar.");
        p.ValidateOpenings();
        double left=p.outline.Min(a=>a.x),top=p.outline.Min(a=>a.z);
        p.widthM=p.outline.Max(a=>a.x)-left;
        p.depthM=p.outline.Max(a=>a.z)-top;
        double x=left+p.widthM/2,z=top+p.depthM/2;
        foreach(var pt in p.outline){pt.x-=x;pt.z-=z;}
        foreach(var w in p.Floor().walls){w.x1-=x;w.z1-=z;w.x2-=x;w.z2-=z;}
        foreach(var d in p.Floor().dimensions){d.x1-=x;d.z1-=z;d.x2-=x;d.z2-=z;}
        return p.Json();
    }
    public static Plan Import(string json){
        var p=Read(json);
        if(p==null || p.levels==null || p.levels.Count!=1 || p.outline==null || p.outline.Count>1500)
            throw new Exception("Abra um projeto de um único andar.");
        p.activeLevelId=p.levels[0].id;
        if(p.outline.Count==0 && p.widthM>0 && p.depthM>0){
            double x=p.widthM/2,z=p.depthM/2;
            foreach(Point pt in new[]{new Point(-x,-z),new Point(x,-z),new Point(x,z),new Point(-x,z)})p.outline.Add(XY.From(pt));
        }
        if(!p.Valid() || p.Floor().walls.Count==0 || p.outline.Any(v=>Math.Abs(v.x)>1000 || Math.Abs(v.z)>1000))
            throw new Exception("Contorno inválido ou projeto sem paredes.");
        foreach(var o in p.Floor().openings){
            if(o.widthM==0)o.widthM=o.type=="DOUBLE_DOOR"?1.5:o.type=="SLIDING_DOOR"?1.6:o.type=="WIDE_WINDOW"?2:o.Door()?.9:1.2;
            if(o.heightM==0)o.heightM=o.type=="SLIDING_DOOR"?2.15:o.Door()?2.1:o.type=="WIDE_WINDOW"?1.25:1.2;
            if(!o.Door() && o.elevationM==0)o.elevationM=o.type=="WIDE_WINDOW"?.9:.95;
            if(o.t==0)o.t=.5;
        }
        return p;
    }
}
