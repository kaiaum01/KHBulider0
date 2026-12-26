using System;
using System.Linq;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Media3D;

public partial class Studio {
    Point3D target;
    double span;
    void Camera(){
        double dist=span*1.65/zoom;
        var v=new Vector3D(Math.Sin(yaw)*Math.Cos(tilt),Math.Sin(tilt),Math.Cos(yaw)*Math.Cos(tilt));
        scene.Camera=new PerspectiveCamera(target+dist*v,-v,new Vector3D(0,1,0),52){FarPlaneDistance=span*100};
    }
    static void Face(MeshGeometry3D m,Point a,double h,Point b,double k,Point c,double l,Point d,double r){
        int n=m.Positions.Count;
        m.Positions.Add(new Point3D(a.X,h,a.Y));m.Positions.Add(new Point3D(b.X,k,b.Y));
        m.Positions.Add(new Point3D(c.X,l,c.Y));m.Positions.Add(new Point3D(d.X,r,d.Y));
        foreach(int index in new[]{0,1,2,0,2,3})m.TriangleIndices.Add(n+index);
    }
    static void Piece(MeshGeometry3D m,Point a,Point b,double low,double high,double width){
        if(high<=low || (a-b).Length<.00001)return;
        var h=Normal(a,b)*width*.5;
        var p=new[]{a-h,b-h,b+h,a+h};
        for(int i=0;i<4;i++){
            var j=(i+1)%4;
            Face(m,p[i],low,p[i],high,p[j],high,p[j],low);
        }
        Face(m,p[0],high,p[3],high,p[2],high,p[1],high);
        Face(m,p[0],low,p[1],low,p[2],low,p[3],low);
    }
    static void Mesh(Model3DGroup models,MeshGeometry3D mesh,string color){
        if(mesh.Positions.Count==0)return;
        var mat=new DiffuseMaterial(ColorOf(color));
        models.Children.Add(new GeometryModel3D(mesh,mat){BackMaterial=mat});
    }
    static double At(Point a,Point b,double z){return a.X+(b.X-a.X)*(z-a.Y)/(b.Y-a.Y);}
    void BuildScene(){
        var models=new Model3DGroup();
        models.Children.Add(new AmbientLight(Colors.Gray));
        models.Children.Add(new DirectionalLight(Colors.White,new Vector3D(-.5,-1,-.4)));
        var floor=new MeshGeometry3D();var walls=new MeshGeometry3D();var glass=new MeshGeometry3D();
        var xs=plan.outline.Select(p=>p.x);var zs=plan.outline.Select(p=>p.z).Distinct().OrderBy(z=>z).ToArray();
        target=new Point3D((xs.Min()+xs.Max())/2,plan.heightM*.35,(zs.Min()+zs.Max())/2);
        span=Math.Max(plan.heightM,Math.Max(xs.Max()-xs.Min(),zs.Max()-zs.Min()));
        for(int row=1;row<zs.Length;row++){
            double a=zs[row-1],b=zs[row],mid=(a+b)/2;
            var edges=Enumerable.Range(0,plan.outline.Count).Where(i=>(plan.P(i).Y<mid)!=(plan.P(i+1).Y<mid))
                .OrderBy(i=>At(plan.P(i),plan.P(i+1),mid)).ToArray();
            for(int j=0;j+1<edges.Length;j+=2){
                var x=edges[j];var y=edges[j+1];
                Face(floor,new Point(At(plan.P(x),plan.P(x+1),a),a),0,new Point(At(plan.P(x),plan.P(x+1),b),b),0,
                    new Point(At(plan.P(y),plan.P(y+1),b),b),0,new Point(At(plan.P(y),plan.P(y+1),a),a),0);
            }
        }
        var f=plan.Floor();
        foreach(var w in f.walls){
            var a=w.A();var v=w.B()-a;double len=v.Length;v.Normalize();var prev=a;
            foreach(var o in f.openings.Where(q=>q.wallId==w.id).OrderBy(q=>q.t)){
                var left=a+v*(len*o.t-o.widthM/2);var right=left+v*o.widthM;
                Piece(walls,prev,left,0,w.height,w.thickness);
                Piece(walls,left,right,0,o.elevationM,w.thickness);
                Piece(walls,left,right,o.elevationM+o.heightM,w.height,w.thickness);
                if(!o.Door())Piece(glass,left,right,o.elevationM,o.elevationM+o.heightM,.02);
                prev=right;
            }
            Piece(walls,prev,w.B(),0,w.height,w.thickness);
        }
        Mesh(models,floor,"#D1B38D");Mesh(models,walls,"#E9E7DE");Mesh(models,glass,"#899BD5DF");
        scene.Children.Clear();scene.Children.Add(new ModelVisual3D{Content=models});Camera();
    }
}
