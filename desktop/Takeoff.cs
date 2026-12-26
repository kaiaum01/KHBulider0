using System;
using System.Collections.Generic;
using System.Linq;
using System.Text;

public class OpeningCountLine {
    public string typeCode, labelPt;
    public int quantity;
    public double areaSqM, unitPrice;
    public double Subtotal() { return quantity * unitPrice; }
}

public class TakeoffResult {
    public double furnitureCost;
    public int levelCount, doorCount, windowCount, paintCans36L, itemCount;
    public double floorAreaSqM, floorAreaWithWasteSqM, wallLinearM, baseboardLinearM;
    public double grossWallAreaSqM, openingsAreaSqM, netWallAreaSqM, paintLitersNeeded;
    public double floorCost, wallPaintCost, openingsCost, baseTotal, bdiPercent, bdiValue, grandTotal;
    public List<OpeningCountLine> openingLines = new List<OpeningCountLine>();
}

public static class Takeoff {
    public static TakeoffResult Calculate(Plan plan, double bdiPercent) {
        BudgetData b = plan.budget ?? new BudgetData();
        double safeBdi = Math.Max(0.0, Math.Min(200.0, bdiPercent));
        int levelCount = Math.Max(1, plan.levels.Count);
        double floorArea = plan.Area() * levelCount;
        double floorWaste = floorArea * (1.0 + b.floorWastePercent / 100.0);

        double wallLinear = 0.0, grossWall = 0.0, opArea = 0.0, doorLinSub = 0.0;
        int doors = 0, windows = 0, items = 0;
        var groups = new Dictionary<string, List<double>>();

        foreach (Level lvl in plan.levels) {
            foreach (Wall w in lvl.walls) {
                double len = w.Length();
                wallLinear += len;
                grossWall += len * w.height;
            }
            foreach (Opening o in lvl.openings) {
                double area = o.widthM * o.heightM;
                opArea += area;
                if (o.Door()) { doors++; doorLinSub += o.widthM; }
                else { windows++; }
                List<double> list;
                if (!groups.TryGetValue(o.type, out list)) {
                    list = new List<double>();
                    groups[o.type] = list;
                }
                list.Add(area);
            }
            items += lvl.items != null ? lvl.items.Count : 0;
        }
        if (items == 0 && plan.items != null) items = plan.items.Count;

        double netWall = Math.Max(0.0, grossWall - opArea);
        double baseboard = Math.Max(0.0, wallLinear - doorLinSub);
        double coverage = Math.Max(1.0, b.paintCoverageSqMPerLiter);
        double liters = (netWall * Math.Max(1, b.paintCoats)) / coverage;
        int cans = liters > 0.0 ? (int)Math.Ceiling(liters / 3.6) : 0;

        var opLines = new List<OpeningCountLine>();
        foreach (OpeningSpec spec in Styles.Openings) {
            List<double> list;
            if (!groups.TryGetValue(spec.code, out list)) continue;
            opLines.Add(new OpeningCountLine {
                typeCode = spec.code,
                labelPt = spec.labelPt,
                quantity = list.Count,
                areaSqM = list.Sum(),
                unitPrice = spec.isDoor ? b.doorUnitPrice : b.windowUnitPrice
            });
        }
        foreach (var kv in groups) {
            if (Styles.OpeningByCode(kv.Key) != null) continue;
            bool isDoor = kv.Key.Contains("DOOR");
            opLines.Add(new OpeningCountLine {
                typeCode = kv.Key,
                labelPt = kv.Key,
                quantity = kv.Value.Count,
                areaSqM = kv.Value.Sum(),
                unitPrice = isDoor ? b.doorUnitPrice : b.windowUnitPrice
            });
        }

        double floorCost = floorWaste * b.floorPricePerSqM;
        double paintCost = netWall * b.wallPaintPricePerSqM;
        double openingsCost = opLines.Sum(l => l.Subtotal());
        double furniture = plan.levels.SelectMany(l => l.items).Sum(i =>
            i.modelId != null && b.customItemPrices.ContainsKey(i.modelId) ? b.customItemPrices[i.modelId] : 0);
        double baseTotal = floorCost + paintCost + openingsCost + furniture;
        double bdiValue = baseTotal * (safeBdi / 100.0);

        return new TakeoffResult {
            levelCount = levelCount,
            floorAreaSqM = floorArea,
            floorAreaWithWasteSqM = floorWaste,
            wallLinearM = wallLinear,
            baseboardLinearM = baseboard,
            grossWallAreaSqM = grossWall,
            openingsAreaSqM = opArea,
            netWallAreaSqM = netWall,
            paintLitersNeeded = liters,
            paintCans36L = cans,
            doorCount = doors,
            windowCount = windows,
            itemCount = items,
            openingLines = opLines,
            floorCost = floorCost,
            wallPaintCost = paintCost,
            openingsCost = openingsCost,
            baseTotal = baseTotal,
            furnitureCost = furniture,
            bdiPercent = safeBdi,
            bdiValue = bdiValue,
            grandTotal = baseTotal + bdiValue
        };
    }

    public static string BuildTextReport(Plan plan, DesktopSettings cfg, TakeoffResult t) {
        var sb = new StringBuilder();
        sb.AppendLine("==========================================================");
        sb.AppendLine("  KH ENGENHARIA — QUANTITATIVO E ORÇAMENTO ESTIMADO");
        sb.AppendLine("  " + cfg.OrganizationDisplay() + " | " + cfg.cityState);
        sb.AppendLine("==========================================================");
        sb.AppendLine("Projeto: " + plan.name);
        if (!string.IsNullOrWhiteSpace(plan.clientName)) sb.AppendLine("Cliente: " + plan.clientName);
        sb.AppendLine("Responsável técnico: " + cfg.AuthorDisplay());
        sb.AppendLine("Data: " + DateTime.Now.ToString("dd/MM/yyyy HH:mm", Styles.PtBr));
        sb.AppendLine("Validade da proposta: " + cfg.defaultProposalValidityDays + " dias");
        sb.AppendLine("Acabamentos: Piso " + Styles.FloorByCode(plan.floorStyle).labelPt + " | Parede " + Styles.WallByCode(plan.wallStyle).labelPt);
        sb.AppendLine();
        sb.AppendLine("LEVANTAMENTO DE ÁREAS E QUANTIDADES");
        sb.AppendLine("  Pavimentos: " + t.levelCount);
        sb.AppendLine("  Área total de piso: " + t.floorAreaSqM.ToString("N2", Styles.PtBr) + " m²");
        sb.AppendLine("  Área com perda (" + plan.budget.floorWastePercent + "%): " + t.floorAreaWithWasteSqM.ToString("N2", Styles.PtBr) + " m²");
        sb.AppendLine("  Extensão linear de paredes: " + t.wallLinearM.ToString("N2", Styles.PtBr) + " m");
        sb.AppendLine("  Rodapé estimado: " + t.baseboardLinearM.ToString("N2", Styles.PtBr) + " m");
        sb.AppendLine("  Área bruta de paredes: " + t.grossWallAreaSqM.ToString("N2", Styles.PtBr) + " m²");
        sb.AppendLine("  Desconto de vãos: " + t.openingsAreaSqM.ToString("N2", Styles.PtBr) + " m²");
        sb.AppendLine("  Área líquida pintável: " + t.netWallAreaSqM.ToString("N2", Styles.PtBr) + " m²");
        sb.AppendLine("  Tinta (" + plan.budget.paintCoats + " demãos): " + t.paintLitersNeeded.ToString("N1", Styles.PtBr) + " L (" + t.paintCans36L + " galões de 3,6 L)");
        sb.AppendLine("  Portas: " + t.doorCount + "  |  Janelas: " + t.windowCount);
        sb.AppendLine();
        sb.AppendLine("ORÇAMENTO ESTIMADO (R$)");
        sb.AppendLine("  Mobiliário: R$ " + t.furnitureCost.ToString("N2", Styles.PtBr));
        sb.AppendLine("  Revestimento de piso: R$ " + t.floorCost.ToString("N2", Styles.PtBr));
        sb.AppendLine("  Pintura de paredes:   R$ " + t.wallPaintCost.ToString("N2", Styles.PtBr));
        foreach (OpeningCountLine l in t.openingLines) {
            sb.AppendLine("  " + l.labelPt + " (" + l.quantity + " un · " + l.areaSqM.ToString("N2", Styles.PtBr) + " m²): R$ " + l.Subtotal().ToString("N2", Styles.PtBr));
        }
        sb.AppendLine("----------------------------------------------------------");
        sb.AppendLine("  Subtotal direto:      R$ " + t.baseTotal.ToString("N2", Styles.PtBr));
        sb.AppendLine("  BDI (" + t.bdiPercent.ToString("0.##", Styles.PtBr) + "%):           R$ " + t.bdiValue.ToString("N2", Styles.PtBr));
        sb.AppendLine("  TOTAL ESTIMADO:       R$ " + t.grandTotal.ToString("N2", Styles.PtBr));
        sb.AppendLine("==========================================================");
        return sb.ToString();
    }

    public static string BuildCsvReport(Plan plan, DesktopSettings cfg, TakeoffResult t) {
        var sb = new StringBuilder();
        sb.AppendLine("Categoria;Item;Quantidade;Unidade;Valor_Unitario_BRL;Subtotal_BRL");
        sb.AppendLine("Piso;Revestimento com perda (" + Styles.FloorByCode(plan.floorStyle).labelPt + ");" +
            t.floorAreaWithWasteSqM.ToString("0.00", Styles.PtBr) + ";m2;" +
            plan.budget.floorPricePerSqM.ToString("0.00", Styles.PtBr) + ";" +
            t.floorCost.ToString("0.00", Styles.PtBr));
        sb.AppendLine("Pintura;Area liquida pintavel (" + plan.budget.paintCoats + " demaos);" +
            t.netWallAreaSqM.ToString("0.00", Styles.PtBr) + ";m2;" +
            plan.budget.wallPaintPricePerSqM.ToString("0.00", Styles.PtBr) + ";" +
            t.wallPaintCost.ToString("0.00", Styles.PtBr));
        foreach (OpeningCountLine l in t.openingLines) {
            sb.AppendLine("Esquadrias;" + l.labelPt + ";" + l.quantity + ";un;" +
                l.unitPrice.ToString("0.00", Styles.PtBr) + ";" + l.Subtotal().ToString("0.00", Styles.PtBr));
        }
        sb.AppendLine("Mobiliário;Itens;" + t.itemCount + ";un;;" + t.furnitureCost.ToString("0.00", Styles.PtBr));
        sb.AppendLine("Resumo;Subtotal direto;1;vb;;" + t.baseTotal.ToString("0.00", Styles.PtBr));
        sb.AppendLine("Resumo;BDI (" + t.bdiPercent.ToString("0.##", Styles.PtBr) + "%);1;vb;;" + t.bdiValue.ToString("0.00", Styles.PtBr));
        sb.AppendLine("Resumo;TOTAL ESTIMADO;1;vb;;" + t.grandTotal.ToString("0.00", Styles.PtBr));
        return sb.ToString();
    }
}
