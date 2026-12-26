using System;
using System.IO;
using System.Linq;
using System.Collections.Generic;
using System.Globalization;
using System.Web.Script.Serialization;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Documents;
using Microsoft.Win32;

public class OfficeEntry {
    public string kind, title, customer, project, notes, status;
    public decimal value;
    public DateTime date = DateTime.Today;
    public override string ToString() {
        return date.ToString("dd/MM/yyyy") + "    " + title + "    ·    " + status +
            (value == 0 ? "" : "    " + value.ToString("C", Styles.PtBr)) + "\n" + customer + "    " + project;
    }
    static JavaScriptSerializer Serializer() { return new JavaScriptSerializer { MaxJsonLength = 32000000 }; }
    public static List<OfficeEntry> Read(string path) {
        if (!File.Exists(path)) return new List<OfficeEntry>();
        var data = Serializer().Deserialize<List<OfficeEntry>>(File.ReadAllText(path));
        if (data == null || data.Any(r => r == null || String.IsNullOrEmpty(r.kind))) throw new IOException("Cadastro inválido.");
        return data;
    }
    public static void Write(string path, List<OfficeEntry> data) {
        Directory.CreateDirectory(Path.GetDirectoryName(path));
        string tmp = path + "." + Guid.NewGuid().ToString("N") + ".tmp";
        File.WriteAllText(tmp, Serializer().Serialize(data));
        if (File.Exists(path)) File.Replace(tmp, path, path + ".bak");
        else File.Move(tmp, path);
    }
    public static decimal Balance(IEnumerable<OfficeEntry> data) {
        return data.Where(x => x.status == "Pago").Sum(x => x.kind == "Receitas" ? x.value : x.kind == "Despesas" ? -x.value : 0m);
    }
}

public partial class Studio {
    Button CommandButton(Panel panel, string label, Action action, bool primary = false) {
        var b = DialogBtn(label, primary);
        b.Click += delegate { Safe(action); };
        panel.Children.Add(b);
        return b;
    }
    Window Workspace(string heading, double w, double h, Panel content) {
        var dialog = DarkDialog(heading, Math.Min(w, SystemParameters.WorkArea.Width), Math.Min(h, SystemParameters.WorkArea.Height));
        dialog.ResizeMode = ResizeMode.CanResize;
        content.Margin = new Thickness(18);
        dialog.Content = new ScrollViewer { Content = content, VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Auto };
        return dialog;
    }
    static TextBox Field(Panel parent, string label, string value) {
        parent.Children.Add(SectionTitle(label));
        var input = DarkInput(value ?? "");
        parent.Children.Add(input);
        return input;
    }
    static ComboBox Choice(Panel parent, string label, IEnumerable<string> options, string value, bool editable) {
        parent.Children.Add(SectionTitle(label));
        var combo = new ComboBox { ItemsSource = options, IsEditable = editable, MinHeight = 29, Padding = new Thickness(7,4,7,4) };
        if (editable) combo.Text = value ?? "";
        else { combo.SelectedItem = value; if (combo.SelectedIndex < 0) combo.SelectedIndex = 0; }
        parent.Children.Add(combo);
        return combo;
    }
    static StackPanel Actions(Panel parent) {
        var row = new StackPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0,12,0,0) };
        parent.Children.Add(row);
        return row;
    }
    static ListBox Results(Panel panel, double height) {
        var list = new ListBox { Height = height, Background = ColorOf("#151D19"), Foreground = Brushes.WhiteSmoke,
            BorderBrush = ColorOf("#35493C"), Padding = new Thickness(6), FontSize = 14 };
        var style = new Style(typeof(ListBoxItem));
        style.Setters.Add(new Setter(Control.PaddingProperty, new Thickness(10,7,10,7)));
        list.ItemContainerStyle = style;
        panel.Children.Add(list);
        return list;
    }
    static readonly string[] modules = { "Clientes","Obras","Tarefas","Visitas","Propostas","Contratos","Relatórios","Receitas","Despesas","Checklist" };
    static string[] States(string kind) {
        switch (kind) {
            case "Clientes": return new[]{"Ativo","Prospecto","Inativo"};
            case "Receitas": case "Despesas": return new[]{"Pendente","Pago","Cancelado"};
            case "Contratos": return new[]{"Minuta","Assinado","Encerrado","Cancelado"};
            case "Propostas": return new[]{"Rascunho","Enviada","Aprovada","Recusada"};
            case "Visitas": return new[]{"Agendada","Realizada","Cancelada"};
            case "Relatórios": return new[]{"Rascunho","Finalizado"};
            default: return new[]{"Pendente","Em andamento","Concluída","Cancelada"};
        }
    }
    OfficeEntry OfficeForm(string kind, OfficeEntry old, List<OfficeEntry> data) {
        bool isClient = kind == "Clientes", financial = kind == "Receitas" || kind == "Despesas";
        bool priced = financial || kind == "Propostas" || kind == "Contratos" || kind == "Obras";
        var t = Takeoff.Calculate(plan, settings.defaultBdiPercent);
        var r = old ?? new OfficeEntry { kind = kind, customer = plan.clientName, project = plan.name,
            title = kind == "Obras" ? plan.name : isClient ? plan.clientName : "",
            value = priced && !financial ? (decimal)Math.Round(t.grandTotal,2) : 0m,
            notes = kind == "Propostas" ? "Validade de " + settings.defaultProposalValidityDays + " dias.\r\n" + Takeoff.BuildTextReport(plan,settings,t) :
                kind == "Relatórios" ? plan.notes + "\r\n" + String.Join("\r\n",plan.checklist.Select(c => (c.done ? "[x] " : "[ ] ") + c.text)) : "" };
        var panel = new StackPanel();
        var dialog = Workspace(kind, 560, 680, panel);
        var name = Field(panel, isClient ? "NOME / RAZÃO SOCIAL" : "TÍTULO",r.title);
        var customer = isClient ? null : Choice(panel,"CLIENTE",data.Where(x=>x.kind=="Clientes").Select(x=>x.title).Distinct(),r.customer,true);
        var project = isClient ? null : Choice(panel,"OBRA / PROJETO",data.Where(x=>x.kind=="Obras").Select(x=>x.title).Concat(new[]{plan.name}).Distinct(),r.project,true);
        var date = Field(panel, financial ? "VENCIMENTO • DD/MM/AAAA" : "DATA • DD/MM/AAAA",r.date.ToString("dd/MM/yyyy"));
        var state = Choice(panel,"SITUAÇÃO",States(kind),r.status,false);
        var value = priced ? Field(panel, "VALOR EM R$ • 0,00",r.value.ToString("F2",Styles.PtBr)) : null;
        var notes = Field(panel,isClient ? "CONTATOS, DOCUMENTO E ENDEREÇO" : "DESCRIÇÃO E CONDIÇÕES",r.notes);
        notes.Height = 130; notes.AcceptsReturn = true; notes.TextWrapping = TextWrapping.Wrap;
        notes.VerticalScrollBarVisibility = ScrollBarVisibility.Auto;
        OfficeEntry result = null;
        var row = Actions(panel);
        CommandButton(row,"Cancelar",dialog.Close);
        CommandButton(row,"Salvar",delegate {
            DateTime when; decimal amount = 0;
            if (String.IsNullOrWhiteSpace(name.Text) || !DateTime.TryParseExact(date.Text.Trim(),"dd/MM/yyyy",Styles.PtBr,DateTimeStyles.None,out when))
                throw new Exception("Informe nome ou título e uma data válida.");
            if (priced && (!Decimal.TryParse(value.Text.Trim(),NumberStyles.AllowDecimalPoint,Styles.PtBr,out amount) || amount > 999999999999m || Decimal.Round(amount,2) != amount))
                throw new Exception("Use um valor positivo com vírgula e até duas casas decimais, como 1250,50.");
            result = new OfficeEntry { kind = kind, title = name.Text.Trim(), date = when, status = state.Text, value = amount,
                customer = isClient ? "" : customer.Text, project = isClient ? "" : project.Text, notes = notes.Text };
            dialog.Close();
        },true);
        PresentWorkspace(dialog,"form");
        return result;
    }
    string DocumentText(OfficeEntry record) {
        return settings.companyName + "\r\n" + settings.fullName + "    " + settings.creaNumber + "\r\n" +
            settings.phone + "    " + settings.email + "\r\n\r\n" + record.kind.ToUpper(Styles.PtBr) + "    /    " + record.status +
            "\r\n" + record.title + "    " + record.date.ToString("dd/MM/yyyy") + "\r\n" + record.customer + "    " + record.project +
            (record.value == 0 ? "" : "\r\nValor    " + record.value.ToString("C",Styles.PtBr)) +
            "\r\n\r\n" + record.notes + (record.kind == "Contratos" ? "\r\n\r\n________________________           ________________________\r\nContratante                                     Contratado" : "");
    }
    void Management() {
        string path = Path.Combine(testOfficeDir ?? Path.GetDirectoryName(DesktopSettings.DefaultPath()),"gestao.json");
        Directory.CreateDirectory(Path.GetDirectoryName(path));
        using (var guard = new FileStream(path + ".lock", FileMode.OpenOrCreate, FileAccess.ReadWrite, FileShare.None)) {
        var data = OfficeEntry.Read(path);
        var panel = new StackPanel();
        var dialog = Workspace("Gestão • " + plan.name, 890, 670, panel);
        var totals = new TextBlock { FontSize = 18, Foreground = ColorOf("#ADE1BA"), FontWeight = FontWeights.SemiBold };
        panel.Children.Add(totals);
        var nav = new WrapPanel { Width = 806, HorizontalAlignment = HorizontalAlignment.Left };
        panel.Children.Add(nav);
        string kind = modules[0];
        var search = Field(panel,"BUSCAR POR TÍTULO, CLIENTE, OBRA, DATA OU SITUAÇÃO","");
        var caption = SectionTitle(""); panel.Children.Add(caption);
        var list = Results(panel,265);
        var row = Actions(panel);
        var more = Actions(panel);
        Action refresh = delegate {
            totals.Text = "Saldo pago    " + OfficeEntry.Balance(data).ToString("C",Styles.PtBr) + "      •      " +
                data.Count(x=>x.kind=="Obras" && (x.status=="Pendente" || x.status=="Em andamento")) + " obras abertas      •      Entrega    " +
                plan.checklist.Count(c=>c.done) + "/" + plan.checklist.Count;
            foreach (Button b in nav.Children) b.Background = (string)b.Content == kind ? ColorOf("#326045") : ColorOf("#1C241E");
            string term = search.Text.Trim();
            if (kind == "Checklist") list.ItemsSource = plan.checklist.Where(c=>c.text.IndexOf(term,StringComparison.OrdinalIgnoreCase)>=0).Select(c=>new { Entry=c, Label=(c.done?"✓   ":"○   ")+c.text }).ToArray();
            else list.ItemsSource = data.Where(r=>r.kind==kind && (r.ToString()+" "+r.notes).IndexOf(term,StringComparison.OrdinalIgnoreCase)>=0).OrderBy(r=>r.date).ToList();
            list.DisplayMemberPath = kind == "Checklist" ? "Label" : "";
            list.SelectedValuePath = kind == "Checklist" ? "Entry" : "";
            caption.Text = kind.ToUpper(Styles.PtBr) + "   /   " + list.Items.Count + (kind=="Checklist" ? "     •     " + plan.name + "     •     Salve a planta para guardar a lista" : "     •     Todos os projetos neste PC");
            list.SelectedIndex = list.Items.Count>0 ? 0 : -1;
            more.Visibility = kind=="Checklist" ? Visibility.Collapsed : Visibility.Visible;
        };
        foreach (string module in modules) {
            var button = CommandButton(nav,module,delegate { kind=module; search.Clear(); refresh(); });
            button.Width=153;
            button.Margin = new Thickness(0,9,6,0);
        }
        search.TextChanged += delegate { refresh(); };
        Action<int> change = op => {
            if (op != 0 && list.SelectedIndex<0) throw new Exception("Selecione um registro.");
            if (op==2 && MessageBox.Show(dialog,"Excluir o registro selecionado?",kind,MessageBoxButton.YesNo)!=MessageBoxResult.Yes) return;
            if (kind=="Checklist") {
                var entry = list.SelectedValue as ChecklistEntry;
                string before = plan.Json();
                if(op==0) {
                    string label = PromptText("Entrega","Item a verificar","");
                    if(String.IsNullOrWhiteSpace(label)) return;
                    plan.checklist.Add(new ChecklistEntry { id=Guid.NewGuid().ToString("N"), text=label });
                } else if(op==2) plan.checklist.Remove(entry);
                else entry.done = !entry.done;
                Commit(before,"Checklist de entrega");
            } else {
                var old = op==0 ? null : (OfficeEntry)list.SelectedItem;
                var next = new List<OfficeEntry>(data);
                if(op==2) next.Remove(old);
                else {
                    var edited = OfficeForm(kind,old,data);
                    if (edited==null) return;
                    if(old==null) next.Add(edited); else next[next.IndexOf(old)] = edited;
                }
                OfficeEntry.Write(path,next); data=next;
            }
            refresh();
        };
        CommandButton(row,"+ Novo",()=>change(0),true);
        CommandButton(row,"Editar / Marcar",()=>change(1));
        CommandButton(row,"Excluir",()=>change(2));
        CommandButton(row,"Agenda",delegate {
            var page = new StackPanel();
            var schedule = Workspace("Agenda de obras",620,530,page);
            var filter = Field(page,"FILTRAR POR DATA, CLIENTE OU OBRA","");
            var events = Results(page,350);
            Action apply = delegate {
                events.ItemsSource = data.Where(r=>new[]{"Tarefas","Visitas","Receitas","Despesas"}.Contains(r.kind)
                    && !new[]{"Pago","Cancelado","Cancelada","Realizada","Concluída"}.Contains(r.status)
                    && r.ToString().IndexOf(filter.Text.Trim(),StringComparison.OrdinalIgnoreCase)>=0)
                    .OrderBy(r=>r.date).Select(r=>(r.date<DateTime.Today?"ATRASO    ":"")+r.kind+"    "+r).ToArray();
            };
            filter.TextChanged += delegate { apply(); };
            apply(); PresentWorkspace(schedule,"agenda");
        });
        CommandButton(row,"Calculadora",Calculator);
        list.MouseDoubleClick += delegate { Safe(()=>change(1)); };
        Func<OfficeEntry> selected = delegate {
            var r = list.SelectedItem as OfficeEntry;
            if (r==null) throw new Exception("Selecione um registro.");
            return r;
        };
        CommandButton(more,"Usar na planta",delegate {
            var r = selected();
            string before = plan.Json();
            plan.clientName = r.kind=="Clientes" ? r.title : r.customer;
            clientBox.Text = plan.clientName;
            Commit(before,"Associar cliente"); dialog.Close();
        });
        CommandButton(more,"Documento Word",delegate {
            var r = selected();
            var save = new SaveFileDialog { Filter="Documento Word|*.docx", FileName=kind+".docx" };
            if(save.ShowDialog(dialog)==true) WriteDocx(save.FileName,DocumentText(r));
        });
        CommandButton(more,"Imprimir / PDF",delegate {
            var r = selected();
            var printer = new PrintDialog();
            if(printer.ShowDialog()!=true) return;
            var doc = new FlowDocument(new Paragraph(new Run(DocumentText(r)))) { PageWidth=printer.PrintableAreaWidth, PageHeight=printer.PrintableAreaHeight, PagePadding=new Thickness(44), ColumnWidth=Double.PositiveInfinity, FontFamily=new FontFamily("Segoe UI"), FontSize=14 };
            printer.PrintDocument(((IDocumentPaginatorSource)doc).DocumentPaginator,r.title);
        });
        CommandButton(more,"Backup da gestão",delegate {
            var save = new SaveFileDialog { Filter="Gestão KH|*.json",FileName="Gestao-KH-"+DateTime.Today.ToString("yyyyMMdd")+".json" };
            if(save.ShowDialog(dialog)==true) OfficeEntry.Write(save.FileName,data);
        });
        CommandButton(more,"Restaurar",delegate {
            var pick = new OpenFileDialog { Filter="Backup de gestão|*.json;*.bak" };
            if(pick.ShowDialog(dialog)!=true) return;
            var backup = OfficeEntry.Read(pick.FileName);
            if(backup.Any(r=>!modules.Contains(r.kind) || String.IsNullOrWhiteSpace(r.title))) throw new Exception("Arquivo de gestão inválido.");
            if(MessageBox.Show(dialog,"Substituir os registros atuais pelos " + backup.Count + " registros do backup?","Restaurar",MessageBoxButton.YesNo)!=MessageBoxResult.Yes) return;
            OfficeEntry.Write(path,backup); data=backup; refresh();
        });
        refresh(); PresentWorkspace(dialog,"office");
        }
    }
}
