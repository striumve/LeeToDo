using System.Net;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Text.Json;

var root = Path.Combine(AppContext.BaseDirectory, "data");
Directory.CreateDirectory(root);
string FileAt(string name) => Path.Combine(root, name);
var secret = FileAt("token.secret");
if (!File.Exists(secret)) File.WriteAllText(secret, Convert.ToHexString(RandomNumberGenerator.GetBytes(24)));
var token = File.ReadAllText(secret).Trim();
if (token.Length != 48) throw new InvalidDataException("Invalid sync token");
var key = FileAt("sync.pfx");
if (!File.Exists(key)) {
    using var rsa = RSA.Create(3072);
    var req = new CertificateRequest("CN=LeeSync", rsa, HashAlgorithmName.SHA256, RSASignaturePadding.Pkcs1);
    using var cert = req.CreateSelfSigned(DateTimeOffset.UtcNow.AddDays(-1), DateTimeOffset.UtcNow.AddYears(10));
    File.WriteAllBytes(key, cert.Export(X509ContentType.Pfx));
}
using var tls = X509CertificateLoader.LoadPkcs12FromFile(key, null, X509KeyStorageFlags.UserKeySet);
var host = Environment.GetEnvironmentVariable("LEE_HOST") ?? "YOUR_SERVER_IP";
var port = int.Parse(Environment.GetEnvironmentVariable("LEE_PORT") ?? "18443");
var builder = WebApplication.CreateBuilder(args);
builder.WebHost.ConfigureKestrel(o => {
    o.Limits.MaxRequestBodySize = 4_194_304;
    o.Listen(Environment.GetEnvironmentVariable("LEE_LOCAL") == "1" ? IPAddress.Loopback : IPAddress.Any,
        port, l => l.UseHttps(tls));
});
var app = builder.Build();
var db = FileAt("tasks.json");
var json = new JsonSerializerOptions(JsonSerializerDefaults.Web);
var tasks = File.Exists(db) ? JsonSerializer.Deserialize<TaskItem[]>(File.ReadAllBytes(db),json)!.ToDictionary(t=>t.Id) : new Dictionary<Guid,TaskItem>();
var gate = new object();
app.Use(async (ctx,next) => {
    var auth = ctx.Request.Headers.Authorization.ToString();
    if (!CryptographicOperations.FixedTimeEquals(System.Text.Encoding.UTF8.GetBytes(auth),
            System.Text.Encoding.UTF8.GetBytes("Bearer " + token))) {
        ctx.Response.StatusCode = 401;
        return;
    }
    await next();
});
app.MapPost("/sync", (TaskItem[] incoming) => {
    if (incoming.Any(x=>x is null || x.Id == Guid.Empty || x.Title is null || x.Title.Length>200 ||
        x.Note is null || x.Note.Length>2000 || x.Due is <0 or >253402300799999 ||
        x.Updated < 1 || x.Updated > DateTimeOffset.UtcNow.ToUnixTimeMilliseconds()+300000 ||
        x.Device is null || x.Device.Length>64)) return Results.BadRequest();
    lock(gate) {
        var merged = new Dictionary<Guid,TaskItem>(tasks);
        bool changed = false;
        foreach(var item in incoming) {
            if (!merged.TryGetValue(item.Id,out var old) || item.Updated>old.Updated ||
                (item.Updated==old.Updated && string.CompareOrdinal(item.Device,old.Device)>0)) {
                merged[item.Id]=item;
                changed=true;
            }
        }
        if(changed) {
            var bytes=JsonSerializer.SerializeToUtf8Bytes(merged.Values,json);
            if(bytes.Length>4_000_000) return Results.StatusCode(413);
            File.WriteAllBytes(db+".tmp",bytes);
            File.Move(db+".tmp",db,true);
            tasks=merged;
        }
        return Results.Json(tasks.Values.ToArray());
    }
});
await app.StartAsync();
File.WriteAllText(FileAt("pair.txt"), $"https://{host}:{port}|{tls.GetCertHashString(HashAlgorithmName.SHA256)}|{token}");
Console.WriteLine("Pair using data/pair.txt (replace YOUR_SERVER_IP with the public IP). Keep this folder private.");
await app.WaitForShutdownAsync();

record TaskItem(Guid Id,string Title,string Note,long Due,bool Done,bool Deleted,long Updated,string Device);

