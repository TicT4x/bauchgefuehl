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
    private File capture;
    private final ExecutorService updates=Executors.newSingleThreadExecutor();
    private volatile Updates available;
    private volatile boolean downloading;
    private void installUpdate(){
        updates.execute(()->{
            try{
                if(!getPackageManager().canRequestPackageInstalls()){
                    event("installPermission","");
                    return;
                }
                Intent installer=available.installer();
                runOnUiThread(()->{
                    try{startActivity(installer);}
                    catch(Exception e){event("updateInfo","Android konnte die Installation nicht öffnen.");}
                });
            }catch(Exception e){event("updateInfo","Die Update-Datei konnte nicht verifiziert werden.");}
        });
    }
    private final ExecutorService catalog=Executors.newSingleThreadExecutor();
    private void startCamera(){
        try{
            File dir=new File(getCacheDir(),"capture");
            if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
            capture=File.createTempFile("meal-", ".jpg",dir);
            Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".camera",capture);
            Intent intent=new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
                .putExtra(android.provider.MediaStore.EXTRA_OUTPUT,uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            intent.setClipData(ClipData.newRawUri("Mahlzeit",uri));
            startActivityForResult(intent,5);
        }catch(Exception e){
            if(capture!=null)capture.delete();
            capture=null;
            event("info","Keine Kamera verfügbar. Bitte ein Foto auswählen.");
        }
    }
    private char[] pendingPassword;
    private volatile String staged;
    private void backup(Uri uri,char[] pass)throws Exception{
        byte[] journal=get("journal");
        JSONArray rows=new JSONObject(new String(journal,"UTF-8")).getJSONArray("rows");
        try(DataOutputStream out=new DataOutputStream(getContentResolver().openOutputStream(uri,"wt"))){
            Archive a=Archive.create(out,pass);
            a.write(out,journal);
            for(int j=0;j<rows.length();j++){
                String id=rows.getJSONObject(j).optString("photo");
                if(!id.isEmpty())a.write(out,get("img_"+id));
            }
        }
    }
    // Never overwrite live photos. Only switch the journal after verification and confirmation.
    private void stage(Uri uri,char[] pass)throws Exception{
        staged=null;
        try(DataInputStream in=new DataInputStream(getContentResolver().openInputStream(uri))){
            Archive a=Archive.open(in,pass);
            JSONObject journal=new JSONObject(new String(a.read(in),"UTF-8"));
            JSONArray rows=journal.getJSONArray("rows");
            for(int j=0;j<rows.length();j++){
                JSONObject r=rows.getJSONObject(j);
                if(!r.optString("photo").isEmpty()){
                    byte[] image=a.read(in);
                    BitmapFactory.Options opts=new BitmapFactory.Options();
                    opts.inJustDecodeBounds=true;
                    BitmapFactory.decodeByteArray(image,0,image.length,opts);
                    if(opts.outWidth<1||opts.outHeight<1||opts.outWidth>1800||opts.outHeight>1800)
                        throw new IOException();
                    String id=java.util.UUID.randomUUID().toString();
                    put("img_"+id,image);
                    if(!java.util.Arrays.equals(image,get("img_"+id)))throw new IOException();
                    r.put("photo",id);
                }
            }
            a.finish(in);
            staged=journal.toString();
        }
    }
    private static final String ORIGIN="https://app.invalid/";
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        File directory=new File(getCacheDir(),"capture");
        if(b!=null&&b.containsKey("capture"))capture=new File(directory,b.getString("capture"));
        File[] abandoned=directory.listFiles();
        if(abandoned!=null)for(File f:abandoned)if(!f.equals(capture))f.delete();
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
        if(android.os.Build.VERSION.SDK_INT>=33){
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,()->web.evaluateJavascript("back()",null));
        }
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
                    if(name.matches("index[.]html|style[.]css|app[.]js|logic[.]js|smart[.]js|features[.]js")){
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
        @JavascriptInterface public void checkUpdate(boolean manual){
            if(downloading)return;
            updates.execute(()->{
                try{
                    Updates candidate=new Updates(MainActivity.this);
                    String tag=candidate.check();
                    if(tag!=null){
                        available=candidate;
                        event("newVersion",tag);
                    }else if(manual)event("updateInfo","Du nutzt die aktuelle Version.");
                }catch(Exception e){
                    if(manual)event("updateInfo","Update-Prüfung fehlgeschlagen. Bitte später versuchen.");
                }
            });
        }
        @JavascriptInterface public void downloadUpdate(){
            if(downloading||available==null)return;
            downloading=true;
            updates.execute(()->{
                try{available.download();installUpdate();}
                catch(Exception e){event("updateInfo","Download oder Signaturprüfung fehlgeschlagen. Bitte später erneut versuchen.");}
                finally{downloading=false;}
            });
        }
        @JavascriptInterface public void allowInstall(){
            runOnUiThread(()->{
                try{
                    startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:"+getPackageName())),6);
                }catch(Exception e){event("updateInfo","Bitte die Installation in Android erlauben.");}
            });
        }
        @JavascriptInterface public void camera(){runOnUiThread(MainActivity.this::startCamera);}
        @JavascriptInterface public void listModels(int p,String temporary,String token){
            catalog.execute(()->{
                try{
                    String secret=temporary.isEmpty()?new String(get("key_"+p)):temporary;
                    event("models"+token,Providers.models(p,secret));
                }catch(Providers.Failure f){event("modelError"+token,f.getMessage());}
                catch(Exception e){event("modelError"+token,"Modellliste nicht erreichbar. Bitte erneut versuchen.");}
            });
        }
        @JavascriptInterface public void archive(boolean restore,String password){
            runOnUiThread(()->{
                pendingPassword=password.toCharArray();
                Intent intent=new Intent(restore?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType(restore?"*/*":"application/octet-stream");
                if(!restore)intent.putExtra(Intent.EXTRA_TITLE,"Bauchgefuehl-"+System.currentTimeMillis()+".bgbackup");
                try{startActivityForResult(intent,restore?4:3);}
                catch(ActivityNotFoundException e){
                    java.util.Arrays.fill(pendingPassword,'\0');
                    pendingPassword=null;
                    event("archive","Dateiauswahl nicht verfügbar");
                }
            });
        }
        @JavascriptInterface public String stagedJournal(){return staged;}
        @JavascriptInterface public boolean finishRestore(boolean accept){
            String json=staged;
            staged=null;
            boolean ok=!accept||(json!=null&&save(json));
            cleanup();
            return ok;
        }
        // Remove abandoned photo drafts only after successfully reading the journal.
        @JavascriptInterface public void cleanup(){
            try{
                String json=new String(get("journal"));
                JSONArray rows=json.isEmpty()?new JSONArray():new JSONObject(json).getJSONArray("rows");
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
        if(code==6){
            if(available!=null&&getPackageManager().canRequestPackageInstalls())installUpdate();
            else event("updateInfo","Installation abgebrochen.");
            return;
        }
        String csv=pendingCsv;
        pendingCsv=null;
        if(code==3||code==4){
            char[] pass=pendingPassword;
            pendingPassword=null;
            if(pass==null)return;
            if(result!=RESULT_OK||i==null||i.getData()==null){
                java.util.Arrays.fill(pass,'\0');
                event("archive","Abgebrochen");
                return;
            }
            worker.execute(()->{
                try{
                    if(code==3){
                        backup(i.getData(),pass);
                        event("archive","Backup inklusive Fotos gespeichert");
                    }else{
                        stage(i.getData(),pass);
                        event("staged","");
                    }
                }catch(Exception e){
                    staged=null;
                    new Bridge().cleanup();
                    event("archive",code==3?"Backup fehlgeschlagen. Speicherplatz und Ziel prüfen.":
                        "Wiederherstellung fehlgeschlagen. Passwort, Datei und Speicherplatz prüfen.");
                }finally{java.util.Arrays.fill(pass,'\0');}
            });
            return;
        }
        File cameraFile=code==5?capture:null;
        if(code==5)capture=null;
        if(result!=RESULT_OK||(cameraFile==null&&(i==null||i.getData()==null))){
            if(cameraFile!=null)cameraFile.delete();
            return;
        }
        Uri uri=cameraFile==null?i.getData():null;
        worker.execute(()->{
            try{
                if(code==1||code==5){
                    ImageDecoder.Source source=cameraFile!=null?ImageDecoder.createSource(cameraFile):ImageDecoder.createSource(getContentResolver(),uri);
                    Bitmap image=ImageDecoder.decodeBitmap(source,(d,info,s)->{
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
            finally{if(cameraFile!=null)cameraFile.delete();}
        });
    }
    @Override public void onBackPressed(){web.evaluateJavascript("back()",null);}
    @Override protected void onSaveInstanceState(Bundle state){
        if(capture!=null)state.putString("capture",capture.getName());
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy(){updates.shutdownNow();catalog.shutdownNow();worker.shutdownNow();web.destroy();super.onDestroy();}
}
