using Microsoft.Web.WebView2.WinForms;
using Microsoft.Web.WebView2.Core;
using System.Text.Json;
using System.Text;
using System.Security.Cryptography;
using System.IO;
using System.Net.Http;

static class Program {
    [STAThread]
    static void Main() {
        ApplicationConfiguration.Initialize();
        using var single = new Mutex(true, @"Local\LeeToDo-Desktop", out bool first);
        if(!first)return;
        var form = new Form {Text="LeeToDo",StartPosition=FormStartPosition.CenterScreen};
        form.Icon=Icon.ExtractAssociatedIcon(Application.ExecutablePath);
        var scale=form.DeviceDpi/96.0;
        var area=Screen.PrimaryScreen.WorkingArea;
        form.MinimumSize=new Size((int)(370*scale),(int)(480*scale));
        form.Size=new Size(Math.Min((int)(1090*scale),area.Width),Math.Min((int)(855*scale),area.Height));
        var browser=new WebView2 {Dock=DockStyle.Fill};
        form.Controls.Add(browser);
        form.Load+=async (_,_)=>{
            var profile=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"LeeToDo");
            var env=await CoreWebView2Environment.CreateAsync(null,profile);
            await browser.EnsureCoreWebView2Async(env);
            var view=browser.CoreWebView2;
            const string home="https://app.leetodo.local/index.html";
            view.SetVirtualHostNameToFolderMapping("app.leetodo.local",Path.Combine(AppContext.BaseDirectory,"web"),CoreWebView2HostResourceAccessKind.Deny);
            view.NavigationStarting+=(_,e)=>e.Cancel=e.Uri!=home;
            view.NewWindowRequested+=(_,e)=>e.Handled=true;
            view.WebMessageReceived+=async (_,e)=>{
                if(e.Source!=home)return;
                using var doc=JsonDocument.Parse(e.TryGetWebMessageAsString());
                var msg=doc.RootElement;
                var action=msg.GetProperty("action").GetString();
                if(action=="bell")System.Media.SystemSounds.Exclamation.Play();
                if(action!="sync")return;
                string result="null";
                try{
                    var pair=msg.GetProperty("pair").GetString().Split('|');
                    var url=new Uri(pair[0]+"/sync");
                    if(url.Scheme!="https")throw new InvalidDataException();
                    using var handler=new HttpClientHandler {AllowAutoRedirect=false};
                    handler.ServerCertificateCustomValidationCallback=(_,cert,_,_)=>cert!=null &&
                        cert.GetCertHashString(HashAlgorithmName.SHA256).Equals(pair[1],StringComparison.OrdinalIgnoreCase);
                    using var http=new HttpClient(handler){Timeout=TimeSpan.FromSeconds(15),MaxResponseContentBufferSize=4194304};
                    http.DefaultRequestHeaders.Authorization=new("Bearer",pair[2]);
                    using var response=await http.PostAsync(url,new StringContent(msg.GetProperty("tasks").GetRawText(),Encoding.UTF8,"application/json"));
                    if(response.IsSuccessStatusCode){
                        using var data=JsonDocument.Parse(await response.Content.ReadAsStringAsync());
                        result=data.RootElement.GetRawText();
                    }
                }catch(Exception){ }
                if(!browser.IsDisposed)view.PostWebMessageAsJson(result);
            };
            view.Navigate(home);
        };
        Application.Run(form);
    }
}
