package io.striumve.leetodo;
import android.app.Activity;
import android.os.Bundle;
import android.view.*;
import android.widget.FrameLayout;
import android.webkit.*;
import android.media.*;
import android.content.*;
import java.io.*;
import java.net.URL;
import java.security.*;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import javax.net.ssl.*;
import org.json.*;
import java.nio.charset.StandardCharsets;

public class Main extends Activity {
    private volatile int requestedPage=-1;
    private void readPage(Intent intent){
        if("show.ddl".equals(intent.getAction()))requestedPage=1;
        if("show.todo".equals(intent.getAction()))requestedPage=0;
    }
    protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        readPage(intent);
        notifyPage();
    }
    private WebView view;
    private static final String HOME="https://app.leetodo.local/";
    public void onCreate(Bundle state){
        super.onCreate(state);
        if(state==null)readPage(getIntent());
        view=new WebView(this);
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(0xfff7f8f5);
        root.addView(view,FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.MATCH_PARENT);
        if(android.os.Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v,insets)->{
                android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars()
                    |WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(safe.left,safe.top,safe.right,safe.bottom);
                return WindowInsets.CONSUMED;
            });
        }else{
            getWindow().setStatusBarColor(0xfff7f8f5);
            getWindow().setNavigationBarColor(0xfff7f8f5);
        }
        setContentView(root);
        if(android.os.Build.VERSION.SDK_INT>=30){
            int light=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(light,light);
            root.requestApplyInsets();
        }else{
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setAllowContentAccess(false);
        view.setWebChromeClient(new WebChromeClient());
        view.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req){return true;}
            public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                String url=req.getUrl().toString();
                if(url.startsWith(HOME)){
                    String name=url.substring(HOME.length());
                    if(name.matches("index[.]html|style[.]css|hills[.]svg|core[.]js|app[.]js")){
                        String type=name.endsWith(".js")?"application/javascript":name.endsWith(".svg")?"image/svg+xml":
                            name.endsWith(".css")?"text/css":"text/html";
                        try{return new WebResourceResponse(type,"UTF-8",getAssets().open(name));}
                        catch(IOException ignored){}
                    }
                }
                return new WebResourceResponse("text/plain","UTF-8",null);
            }
        });
        view.addJavascriptInterface(new Bridge(),"Lee");
        view.loadUrl(HOME+"index.html");
        Widget.refresh(this);
    }
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,key)->{
        if("tasks".equals(key))notifyPage();
    };
    private void notifyPage(){
        view.post(()->{
            if(!isDestroyed())view.evaluateJavascript("window.refreshNative?.()",null);
        });
    }
    protected void onResume(){
        super.onResume();
        Store.prefs(this).registerOnSharedPreferenceChangeListener(listener);
        notifyPage();
    }
    protected void onPause(){
        Store.prefs(this).unregisterOnSharedPreferenceChangeListener(listener);
        super.onPause();
    }
    public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused&&view!=null)notifyPage();
    }
    public class Bridge {
        @JavascriptInterface public int takePage(){
            int page=requestedPage;
            requestedPage=-1;
            return page;
        }
        @JavascriptInterface public void sortTasks(String mode,String order){
            SharedPreferences p=Store.prefs(Main.this);
            if(mode.equals(p.getString("sort","due"))&&order.equals(p.getString("order","[]")))return;
            p.edit().putString("sort",mode).putString("order",order).apply();
            Widget.refresh(Main.this);
        }
        @JavascriptInterface public String snapshot(){
            return Store.prefs(Main.this).getString("tasks","[]");
        }
        @JavascriptInterface public String exchange(String tasks,String pair){
            try{return Store.exchange(Main.this,new JSONArray(tasks),pair);}
            catch(JSONException e){return "[]";}
        }
        @JavascriptInterface public void send(String text){
            try {
                JSONObject data=new JSONObject(text);
                switch(data.getString("action")){
                    case "bell":
                        Ringtone sound=RingtoneManager.getRingtone(Main.this,RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
                        if(sound!=null)sound.play();
                        break;
                    case "sync":
                        new Thread(()->{
                            String response="null";
                            try{response=new JSONArray(sync(data)).toString();}catch(Exception ignored){}
                            String js="reply(JSON.parse("+JSONObject.quote(response)+"))";
                            runOnUiThread(()->{if(!isDestroyed())view.evaluateJavascript(js,null);});
                        }).start();
                }
            } catch(Exception ignored){}
        }
    }
    static String sync(JSONObject msg)throws Exception{
        String[] pair=msg.getString("pair").split("[|]");
        SSLContext context=SSLContext.getInstance("TLS");
        context.init(null,new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] c,String s)throws CertificateException{throw new CertificateException();}
            public void checkServerTrusted(X509Certificate[] c,String s)throws CertificateException{
                if(c==null||c.length==0)throw new CertificateException();
                try{
                    StringBuilder hex=new StringBuilder();
                    for(byte b:MessageDigest.getInstance("SHA-256").digest(c[0].getEncoded()))
                        hex.append(String.format("%02X",b&255));
                    if(!pair[1].equalsIgnoreCase(hex.toString()))throw new CertificateException();
                }catch(GeneralSecurityException e){throw new CertificateException(e);}
            }
        }},null);
        HttpsURLConnection conn=(HttpsURLConnection)new URL(pair[0]+"/sync").openConnection();
        // The exact certificate fingerprint from the private pairing file identifies this server.
        conn.setSSLSocketFactory(context.getSocketFactory());
        conn.setHostnameVerifier((name,session)->name.equalsIgnoreCase(conn.getURL().getHost()));
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(9000);conn.setReadTimeout(15000);
        conn.setRequestMethod("POST");conn.setDoOutput(true);
        conn.setRequestProperty("Authorization","Bearer "+pair[2]);
        conn.setRequestProperty("Content-Type","application/json");
        try{
            try(OutputStream out=conn.getOutputStream()){
                out.write(msg.getJSONArray("tasks").toString().getBytes(StandardCharsets.UTF_8));
            }
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1){
                    bytes.write(buf,0,n);
                    if(bytes.size()>4194304)throw new IOException();
                }
                return bytes.toString("UTF-8");
            }
        }finally{conn.disconnect();}
    }
    protected void onDestroy(){view.destroy();super.onDestroy();}
}
