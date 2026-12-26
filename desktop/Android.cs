using System;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;

public partial class Studio {
    static string Sdk(){
        return new[]{Environment.GetEnvironmentVariable("ANDROID_HOME"),Environment.GetEnvironmentVariable("ANDROID_SDK_ROOT"),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Android","Sdk")}
            .FirstOrDefault(s=>!String.IsNullOrWhiteSpace(s) && Path.IsPathRooted(s) &&
                File.Exists(Path.Combine(s,"platform-tools","adb.exe")) && File.Exists(Path.Combine(s,"emulator","emulator.exe")));
    }
    static string Run(string file,string args,int seconds=35){
        var info=new ProcessStartInfo(file,args){UseShellExecute=false,CreateNoWindow=true,RedirectStandardOutput=true,RedirectStandardError=true};
        using(var p=Process.Start(info)){
            var output=p.StandardOutput.ReadToEndAsync();var error=p.StandardError.ReadToEndAsync();
            if(!p.WaitForExit(seconds*1000)){p.Kill();throw new Exception("Tempo esgotado. Verifique o emulador.");}
            if(p.ExitCode!=0)throw new Exception(error.Result+" "+output.Result);
            return output.Result.Trim();
        }
    }
    static string Running(string adb,string name){
        foreach(Match match in Regex.Matches(Run(adb,"devices"),@"(?m)^(emulator-\d+)\s+device\b")){
            string serial=match.Groups[1].Value;
            if(Run(adb,"-s "+serial+" emu avd name").Split('\n')[0].Trim()==name)return serial;
        }
        return null;
    }
    static async Task Install(string sdk,string name,string apk){
        if(!Regex.IsMatch(name,@"^[a-zA-Z0-9_.-]+$"))throw new Exception("Escolha um dispositivo válido.");
        string adb=Path.Combine(sdk,"platform-tools","adb.exe");
        string serial=Running(adb,name);
        if(serial==null){
            Process.Start(new ProcessStartInfo(Path.Combine(sdk,"emulator","emulator.exe"),"-avd "+name){UseShellExecute=false});
        }
        for(int i=0;i<90;i++){
            serial=Running(adb,name);
            if(serial!=null && Run(adb,"-s "+serial+" shell getprop sys.boot_completed")=="1")break;
            await Task.Delay(2000);
        }
        if(serial==null || Run(adb,"-s "+serial+" shell getprop sys.boot_completed")!="1")throw new Exception("O Android não iniciou. Verifique o Device Manager.");
        var result=Run(adb,"-s "+serial+" install -r \""+apk+"\"",180);
        if(!result.Contains("Success"))throw new Exception(result);
        var launched=Run(adb,"-s "+serial+" shell am start -W -n com.aistudio.khbuilder.mrxvpk/com.example.MainActivity");
        if(!launched.Contains("Status: ok"))throw new Exception(launched);
    }
    async void OpenAndroid(){
        try{
            string sdk=Sdk();
            string apk=Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"KH-Engenharia.apk");
            var devices=sdk==null?new string[0]:Run(Path.Combine(sdk,"emulator","emulator.exe"),"-list-avds")
                .Split(new[]{'\r','\n'},StringSplitOptions.RemoveEmptyEntries).Where(x=>Regex.IsMatch(x,@"^[a-zA-Z0-9_.-]+$")).ToArray();
            if(devices.Length==0){
                if(MessageBox.Show(win,"Para o app completo, instale o Android Studio com Android Emulator e Platform-Tools. No Device Manager, crie um tablet com Google Play (Android 8 ou superior). Depois volte a este botão.\n\nAbrir o guia oficial?","Preparar Android no PC",MessageBoxButton.YesNo)==MessageBoxResult.Yes)
                    Process.Start("https://developer.android.com/studio/run/managing-avds");
                return;
            }
            if(!File.Exists(apk))throw new Exception("Extraia o ZIP inteiro. Deixe KH-Engenharia.apk na mesma pasta do editor.");
            var choose=new Window{Owner=win,Title="KH Engenharia • App completo",Width=420,Height=234,WindowStartupLocation=WindowStartupLocation.CenterOwner,ResizeMode=ResizeMode.NoResize};
            var panel=new StackPanel{Margin=new Thickness(18)};
            var combo=new ComboBox{ItemsSource=devices,SelectedIndex=0,Padding=new Thickness(6),Margin=new Thickness(0,14,0,14)};
            var ok=new Button{Content="Instalar ou atualizar e abrir",Padding=new Thickness(8)};
            panel.Children.Add(new TextBlock{Text="Escolha o emulador Android. Para o login Google, use uma imagem com Google Play.",TextWrapping=TextWrapping.Wrap});
            panel.Children.Add(combo);panel.Children.Add(ok);choose.Content=panel;
            ok.Click+=delegate{choose.DialogResult=true;};
            if(choose.ShowDialog()!=true)return;
            string selected=(string)combo.SelectedItem;
            Btn("Android").IsEnabled=false;Hint("Iniciando Android em "+selected+"…");
            await Task.Run(()=>Install(sdk,selected,apk));
            Hint("App completo aberto em "+selected+".");
        }catch(Exception e){MessageBox.Show(win,e.Message,"Android no PC");Hint("Verifique o dispositivo virtual e tente novamente.");}
        finally{Btn("Android").IsEnabled=true;}
    }
}
