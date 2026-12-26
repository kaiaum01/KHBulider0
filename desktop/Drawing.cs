using System;
using System.Linq;
using System.Globalization;
using System.Windows;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Controls;

public partial class Studio {
    Point Screen(Point p){return new Point(ActualWidth/2+pan.X+p.X*scale,ActualHeight/2+pan.Y+p.Y*scale);}
    Point World(Point s){return new Point((s.X-ActualWidth/2-pan.X)/scale,(s.Y-ActualHeight/2-pan.Y)/scale);}
    Point Snap(Point s){
        var p=World(s);
        if(Get<CheckBox>("Snap").IsChecked==true)p=new Point(Math.Round(p.X*4)/4,Math.Round(p.Y*4)/4);
        foreach(var v in plan.outline)if((Screen(v.Value())-s).Length<9)return v.Value();
        return p;
    }
    void Down(object sender,MouseButtonEventArgs e){
        last=e.GetPosition(stage);Keyboard.ClearFocus();
        if(orbit||e.ChangedButton!=MouseButton.Left){panning=true;stage.CaptureMouse();return;}
        var p=Snap(last);var before=plan.Json();var f=plan.Floor();
        if(mode=="Mover canto"){
            for(int i=0;i<plan.outline.Count;i++)if((Screen(plan.P(i))-last).Length<14){
                drag=i;dragState=before;stage.CaptureMouse();return;
            }
            return;
        }
        if(!closed){
            if(plan.outline.Count>2 && (Screen(plan.P(0))-last).Length<12){Safe(Finish);return;}
            if(!plan.outline.Any(a=>a.Value()==p))plan.outline.Add(XY.From(p));
        }else if(mode=="Divisória"||mode=="Cota"){
            if(anchor==null){anchor=p;InvalidateVisual();return;}
            Point a=anchor.Value;anchor=null;
            if((a-p).Length<.2){Hint("Escolha pontos separados por pelo menos 20 cm.");return;}
            if(mode=="Cota")f.dimensions.Add(new Dimension{id=Guid.NewGuid().ToString(),x1=a.X,z1=a.Y,x2=p.X,z2=p.Y,offsetM=.35});
            else f.walls.Add(Wall.Make(a,p,plan.heightM));
        }else{
            var raw=World(last);double t=0,nearest=14/scale;Wall hit=null;
            foreach(var w in f.walls){
                double u;double d=Plan.Near(raw,w.A(),w.B(),out u);
                if(d<nearest){nearest=d;t=u;hit=w;}
            }
            if(mode=="Remover"){
                foreach(var dim in f.dimensions.ToArray()){
                    var a=new Point(dim.x1,dim.z1);var b=new Point(dim.x2,dim.z2);
                    var v=Normal(a,b)*dim.offsetM;double u;
                    if(Plan.Near(raw,a+v,b+v,out u)*scale<12){f.dimensions.Remove(dim);Commit(before);return;}
                }
            }
            if(hit==null){Hint("Clique sobre uma parede.");return;}
            if(mode=="Remover"){
                var op=f.openings.FirstOrDefault(o=>o.wallId==hit.id&&Math.Abs(o.t-t)*(hit.B()-hit.A()).Length<o.widthM/2);
                if(op!=null)f.openings.Remove(op);
                else if(!Enumerable.Range(0,plan.outline.Count).Any(i=>(plan.P(i)==hit.A()&&plan.P(i+1)==hit.B())||(plan.P(i)==hit.B()&&plan.P(i+1)==hit.A()))){
                    f.openings.RemoveAll(o=>o.wallId==hit.id);f.walls.Remove(hit);
                }else Hint("Para alterar o perímetro use Mover canto.");
            }else{
                bool door=mode=="Porta";
                f.openings.Add(new Opening{id=Guid.NewGuid().ToString(),wallId=hit.id,type=door?"DOOR":"WINDOW",t=t,widthM=door?.9:1.2,heightM=door?2.1:1.2,elevationM=door?0:.95});
            }
        }
        Commit(before);
    }
    void Move(object sender,MouseEventArgs e){
        var at=e.GetPosition(stage);var d=at-last;last=at;
        if(panning){
            if(orbit){yaw+=d.X*.012;tilt=Math.Max(.08,Math.Min(1.52,tilt+d.Y*.01));Camera();}
            else{pan+=d;InvalidateVisual();}
            return;
        }
        if(orbit)return;
        cursor=Snap(at);
        if(drag>=0){
            var raw=World(at);
            cursor=Get<CheckBox>("Snap").IsChecked==true?new Point(Math.Round(raw.X*4)/4,Math.Round(raw.Y*4)/4):raw;
            plan.Move(drag,cursor);
        }
        Get<TextBlock>("ScaleInfo").Text=string.Format("X {0:N2} m    Z {1:N2} m",cursor.X,cursor.Y);
        InvalidateVisual();
    }
    void Up(object sender,MouseButtonEventArgs e){
        panning=false;stage.ReleaseMouseCapture();
        if(drag>=0){drag=-1;Commit(dragState);}
    }
    static Vector Normal(Point a,Point b){
        var d=b-a;return new Vector(-d.Y,d.X)/Math.Max(.000001,d.Length);
    }
    static void Label(DrawingContext dc,string s,Point p,Brush fill,double size){
        var text=new FormattedText(s,CultureInfo.CurrentCulture,FlowDirection.LeftToRight,new Typeface("Segoe UI Semibold"),size,accent,1.0);
        dc.DrawRoundedRectangle(fill,null,new Rect(p.X-text.Width/2-5,p.Y-text.Height/2-2,text.Width+10,text.Height+4),4,4);
        dc.DrawText(text,new Point(p.X-text.Width/2,p.Y-text.Height/2));
    }
    static void Ruler(DrawingContext dc,Point a,Point b,double shift,string text){
        if((a-b).Length<.001)return;
        var n=Normal(a,b);var offset=n*shift;
        var pen=new Pen(accent,1.1);var tick=new Vector(n.Y-n.X,-n.X-n.Y)*3;
        dc.DrawLine(pen,a,a+offset);dc.DrawLine(pen,b,b+offset);
        a+=offset;b+=offset;dc.DrawLine(pen,a,b);
        dc.DrawLine(pen,a-tick,a+tick);dc.DrawLine(pen,b-tick,b+tick);
        var mid=a+(b-a)*.5;double angle=Math.Atan2(b.Y-a.Y,b.X-a.X)*180/Math.PI;
        if(angle>=90)angle-=180;if(angle< -90)angle+=180;
        dc.PushTransform(new RotateTransform(angle,mid.X,mid.Y));
        Label(dc,text,mid+new Vector(0,(a-b).Length<66?-14:0),Brushes.White,12);dc.Pop();
    }
    protected override void OnRender(DrawingContext dc){Draw(dc,false);}
    void Draw(DrawingContext dc,bool export){
        var origin=Screen(new Point());var f=plan.Floor();
        dc.DrawRectangle(ColorOf("#F6F9FA"),null,new Rect(RenderSize));
        if(!export){
            double step=scale;while(step<18)step*=2;
            for(int i=0;i<2;i++){
                var pen=new Pen(ColorOf(i==0?"#E9EFF0":"#D4DFE2"),1);
                double span=i==0?step/4:step;
                for(double x=origin.X%span;x<ActualWidth;x+=span)dc.DrawLine(pen,new Point(x,0),new Point(x,ActualHeight));
                for(double z=origin.Y%span;z<ActualHeight;z+=span)dc.DrawLine(pen,new Point(0,z),new Point(ActualWidth,z));
            }
        }
        int n=plan.outline.Count;
        if(n>=3){
            var shape=new StreamGeometry();
            using(var c=shape.Open()){
                c.BeginFigure(Screen(plan.P(0)),true,true);
                for(int i=1;i<n;i++)c.LineTo(Screen(plan.P(i)),true,false);
            }
            dc.DrawGeometry(ColorOf("#45A2D5C0"),null,shape);
        }
        foreach(var w in f.walls){
            var a=Screen(w.A());var b=Screen(w.B());double width=Math.Max(3,w.thickness*scale);
            dc.DrawLine(new Pen(ink,width){StartLineCap=PenLineCap.Square,EndLineCap=PenLineCap.Square},a,b);
            foreach(var o in f.openings.Where(q=>q.wallId==w.id)){
                var v=b-a;if(v.Length<.001)continue;var center=a+v*o.t;
                v.Normalize();v*=scale*o.widthM;
                var edge=center-v*.5;
                dc.DrawLine(new Pen(Brushes.White,width+1),edge,edge+v);
                if(!o.Door())dc.DrawLine(new Pen(Brushes.SteelBlue,2),edge,edge+v);
                else{
                    var pen=new Pen(accent,1.4);var side=Normal(a,b)*v.Length;
                    dc.DrawLine(pen,edge,edge+side);
                    for(int k=0;k<16;k++){
                        double r=Math.PI/32;
                        dc.DrawLine(pen,edge+v*Math.Cos(k*r)+side*Math.Sin(k*r),edge+v*Math.Cos((k+1)*r)+side*Math.Sin((k+1)*r));
                    }
                }
            }
        }
        bool dims=Get<CheckBox>("Dims").IsChecked==true;
        double signed=0;
        for(int i=0;i<n;i++)signed+=plan.P(i).X*plan.P(i+1).Y-plan.P(i).Y*plan.P(i+1).X;
        for(int i=0;i<(closed?n:n-1);i++){
            Point a=Screen(plan.P(i)),b=Screen(plan.P(i+1));
            if(!closed)dc.DrawLine(new Pen(ink,5),a,b);
            if(dims)Ruler(dc,a,b,signed<0?24:-24,(plan.P(i)-plan.P(i+1)).Length.ToString("N2")+" m");
        }
        if(dims)foreach(var d in f.dimensions){
            var a=new Point(d.x1,d.z1);var b=new Point(d.x2,d.z2);
            double factor=d.unit=="MM"?1000:d.unit=="CM"?100:1;
            Ruler(dc,Screen(a),Screen(b),d.offsetM*scale,((a-b).Length*factor).ToString(factor==1?"N2":"N0")+" "+d.unit.ToLower());
        }
        if(export){Label(dc,plan.name+"    •    "+plan.Area().ToString("N2")+" m²",new Point(ActualWidth/2,ActualHeight-22),Brushes.White,16);return;}
        if(!closed||mode=="Mover canto")for(int i=0;i<n;i++)
            dc.DrawEllipse(Brushes.White,new Pen(accent,3),Screen(plan.P(i)),i==0?7:5,i==0?7:5);
        Point? start=anchor;
        if(!closed&&n>0&&mode=="Contorno")start=plan.P(n-1);
        if(start!=null && IsMouseOver && !panning){
            dc.DrawLine(new Pen(accent,2){DashStyle=DashStyles.Dash},Screen(start.Value),Screen(cursor));
            Label(dc,(start.Value-cursor).Length.ToString("N2")+" m",Screen(cursor)+new Vector(0,-22),Brushes.White,13);
        }
    }
}
