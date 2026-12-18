package app.bauchgefuehl.diary;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.security.keystore.*;
import android.util.*;
import android.view.*;
import android.webkit.*;
import java.io.*;
import java.security.KeyStore;
import java.util.concurrent.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

public class MainActivity extends Activity {
    private WebView web;
    private SecretKey key;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private String pendingCsv;
    private static final String ORIGIN="https://app.invalid/";
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        web=new WebView(this);
        web.setBackgroundColor(Color.rgb(250,248,241));
        web.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        web.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i.consumeSystemWindowInsets();
        });
        getWindow().getDecorView().setSystemUiVisibility(0);
        setContentView(web);
        WebSettings settings=web.getSettings();
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setJavaScriptEnabled(true);
        settings.setBlockNetworkLoads(true);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
            public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
                String url=r.getUrl().toString();
                if(url.startsWith(ORIGIN)){
                    String name=url.substring(ORIGIN.length());
                    if(name.matches("index[.]html|style[.]css|app[.]js|logic[.]js")){
                        String mime=name.endsWith("js")?"application/javascript":name.endsWith("css")?"text/css":"text/html";
                        try{return new WebResourceResponse(mime,"UTF-8",getAssets().open(name));}
                        catch(IOException ignored){}
                    }
                }
                return new WebResourceResponse("text/plain","UTF-8",null);
            }
        });
        try{
            KeyStore ks=KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            key=(SecretKey)ks.getKey("diary",null);
            if(key==null){
                KeyGenerator kg=KeyGenerator.getInstance("AES","AndroidKeyStore");
                kg.init(new KeyGenParameterSpec.Builder("diary",KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
                key=kg.generateKey();
            }
        }catch(Exception e){finish();return;}
        web.addJavascriptInterface(new Bridge(),"Device");
        web.loadUrl(ORIGIN+"index.html");
    }
    private AtomicFile file(String name){
        if(!name.matches("[a-zA-Z0-9_-]{1,80}"))throw new IllegalArgumentException();
        return new AtomicFile(new File(getNoBackupFilesDir(),name));
    }
    private synchronized void put(String name,byte[] data)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key);
        c.updateAAD(name.getBytes());
        AtomicFile a=file(name);
        FileOutputStream out=a.startWrite();
        try{
            out.write(c.getIV());
            out.write(c.doFinal(data));
            a.finishWrite(out);
        }catch(Exception e){a.failWrite(out);throw e;}
    }
    private synchronized byte[] get(String name)throws Exception{
        AtomicFile a=file(name);
        if(!a.getBaseFile().exists()&&!new File(a.getBaseFile()+".bak").exists())return new byte[0];
        byte[] data=a.readFully();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,data,0,12));
        c.updateAAD(name.getBytes());
        return c.doFinal(data,12,data.length-12);
    }
    private void event(String type,String data){
        runOnUiThread(()->web.evaluateJavascript("receive("+JSONObject.quote(type)+","+JSONObject.quote(data)+")",null));
    }
    public class Bridge{
        // Remove abandoned photo drafts only after successfully reading the journal.
        @JavascriptInterface public void cleanup(){
            try{
                String json=new String(get("journal"));
                if(json.isEmpty())return;
                JSONArray rows=new JSONObject(json).getJSONArray("rows");
                java.util.Set<String> used=new java.util.HashSet<>();
                for(int i=0;i<rows.length();i++)used.add("img_"+rows.getJSONObject(i).optString("photo"));
                for(String name:getNoBackupFilesDir().list()){
                    if(name.matches("img_[a-f0-9-]{36}")&&!used.contains(name))file(name).delete();
                }
            }catch(Exception ignored){}
        }
        @JavascriptInterface public void minimize(){runOnUiThread(()->moveTaskToBack(true));}
        @JavascriptInterface public String load(){
            try{return new String(get("journal"));}catch(Exception e){return "ERROR";}
        }
        @JavascriptInterface public boolean save(String json){
            try{put("journal",json.getBytes());return true;}catch(Exception e){return false;}
        }
        @JavascriptInterface public String photo(String id){
            try{return Base64.encodeToString(get("img_"+id),Base64.NO_WRAP);}catch(Exception e){return "";}
        }
        @JavascriptInterface public void discard(String id){file("img_"+id).delete();}
        @JavascriptInterface public void pick(){
            runOnUiThread(()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),1));
        }
        @JavascriptInterface public boolean hasKey(int p){
            try{return get("key_"+p).length>0;}catch(Exception e){return false;}
        }
        @JavascriptInterface public boolean setKey(int p,String value){
            try{if(value.isEmpty())file("key_"+p).delete();else put("key_"+p,value.getBytes());return true;}
            catch(Exception e){return false;}
        }
        @JavascriptInterface public void ask(int p,String model,String prompt,String photo,String token){
            worker.execute(()->{
                try{
                    String answer=Providers.send(p,model,new String(get("key_"+p)),prompt,
                        photo.isEmpty()?null:get("img_"+photo));
                    event("ai"+token,answer);
                }catch(Providers.Failure f){event("fail"+token,f.getMessage());}
                catch(Exception e){event("fail"+token,"Anfrage fehlgeschlagen. Verbindung und Modell prüfen.");}
            });
        }
        @JavascriptInterface public void exportCsv(String csv){
            runOnUiThread(()->{
                pendingCsv=csv;
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/csv")
                    .putExtra(Intent.EXTRA_TITLE,"Bauchgefuehl.csv"),2);
            });
        }
    }
    @Override protected void onActivityResult(int code,int result,Intent i){
        super.onActivityResult(code,result,i);
        String csv=pendingCsv;
        pendingCsv=null;
        if(result!=RESULT_OK||i==null||i.getData()==null)return;
        Uri uri=i.getData();
        worker.execute(()->{
            try{
                if(code==1){
                    Bitmap image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(d,info,s)->{
                        int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                        double f=Math.min(1,1800.0/Math.max(w,h));
                        d.setTargetSize(Math.max(1,(int)(w*f)),Math.max(1,(int)(h*f)));
                        d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    });
                    ByteArrayOutputStream out=new ByteArrayOutputStream();
                    if(!image.compress(Bitmap.CompressFormat.JPEG,88,out))throw new IOException();
                    image.recycle();
                    String id=java.util.UUID.randomUUID().toString();
                    put("img_"+id,out.toByteArray());
                    event("photo",id);
                }else if(code==2&&csv!=null){
                    try(OutputStream out=getContentResolver().openOutputStream(uri)){out.write(csv.getBytes("UTF-8"));}
                    event("info","CSV gespeichert");
                }
            }catch(Exception e){event("info","Datei konnte nicht verarbeitet werden.");}
        });
    }
    @Override public void onBackPressed(){web.evaluateJavascript("back()",null);}
    @Override protected void onDestroy(){worker.shutdownNow();web.destroy();super.onDestroy();}
}
