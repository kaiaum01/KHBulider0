using System;
using System.Windows;
using System.Windows.Controls;

public partial class Studio {
    void Calculator() {
        var panel=new StackPanel();
        var dlg=Workspace("Calculadora de ambientes",480,625,panel);
        var width=Field(panel,"LARGURA (m)","4,5");
        var length=Field(panel,"COMPRIMENTO (m)","5");
        var height=Field(panel,"ALTURA (m)",plan.heightM.ToString(Styles.PtBr));
        var waste=Field(panel,"PERDA DE PISO (%)",plan.budget.floorWastePercent.ToString());
        var price=Field(panel,"PREÇO DO PISO (R$/m²)",plan.budget.floorPricePerSqM.ToString(Styles.PtBr));
        var bdi=Field(panel,"BDI (%)",settings.defaultBdiPercent.ToString(Styles.PtBr));
        var result=new TextBlock { Margin=new Thickness(0,12,0,0), FontSize=15, Foreground=ColorOf("#ADE1BA") };
        panel.Children.Add(result);
        Action calculate=delegate {
            double w=ParseNum(width.Text,-1), l=ParseNum(length.Text,-1), h=ParseNum(height.Text,-1),
                loss=ParseNum(waste.Text,-1), cost=ParseNum(price.Text,-1), rate=ParseNum(bdi.Text,-1);
            if(!(w>0 && l>0 && h>0 && loss>=0 && cost>=0 && rate>=0 && rate<=200 && w+l+h+cost+loss<1e10)) {
                result.Text="Verifique as medidas e os preços. BDI de 0 a 200%."; return;
            }
            double floor=w*l, purchase=floor*(1+loss/100), perimeter=2*(w+l), wall=perimeter*h;
            result.Text=String.Format(Styles.PtBr,"Área    {0:N2} m²      •      Perímetro    {1:N2} m\nParedes    {2:N2} m²      •      Piso com perda    {3:N2} m²\nTinta para duas demãos    {4} latas (36 m²/lata)\nPiso com BDI    {5:C}",floor,perimeter,wall,purchase,Math.Ceiling(wall*2/36),purchase*cost*(1+rate/100));
        };
        foreach(var field in new[]{width,length,height,waste,price,bdi}) field.TextChanged+=delegate { calculate(); };
        calculate(); PresentWorkspace(dlg,"calculator");
    }
}
