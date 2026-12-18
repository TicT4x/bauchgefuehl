package app.bauchgefuehl.diary;

import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

final class Updates {
    private static final String REPO="TicT4x/bauchgefuehl";
    private static final String API="https://api.github.com/repos/"+REPO+"/releases/latest";
    private static final int LIMIT=80*1024*1024;
    private final Context app;
    private final PackageInfo installed;
    private String version,url,digest;
    private long size;

    Updates(Context context)throws Exception{
        app=context;
        installed=app.getPackageManager().getPackageInfo(app.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
    }
    private static HttpsURLConnection connect(String address)throws Exception{
        URL target=new URL(address);
        for(int i=0;i<5;i++){
            String host=target.getHost();
            if(!"https".equals(target.getProtocol())||target.getUserInfo()!=null||
               (target.getPort()!=-1&&target.getPort()!=443)||
               !(host.equals("github.com")||host.equals("api.github.com")||
                 host.equals("release-assets.githubusercontent.com")||host.equals("objects.githubusercontent.com")))
                throw new IOException();
            HttpsURLConnection c=(HttpsURLConnection)target.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setConnectTimeout(12000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent","Bauchgefuehl-Android");
            int status=c.getResponseCode();
            if(status==200)return c;
            String location=c.getHeaderField("Location");
            c.disconnect();
            if(status<300||status>=400||location==null)throw new IOException();
            target=new URL(target,location);
        }
        throw new IOException();
    }
    String check()throws Exception{
        HttpsURLConnection c=connect(API);
        StringBuilder json=new StringBuilder();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
            String line;
            while((line=in.readLine())!=null){
                json.append(line);
                if(json.length()>1000000)throw new IOException();
            }
        }finally{c.disconnect();}
        JSONObject release=new JSONObject(json.toString());
        String tag=release.getString("tag_name");
        if(release.optBoolean("draft")||release.optBoolean("prerelease")||!tag.matches("v[0-9]+[.][0-9]+[.][0-9]+"))throw new IOException();
        version=tag.substring(1);
        if(!Version.newer(version,installed.versionName))return null;
        JSONArray assets=release.getJSONArray("assets");
        String expected="Bauchgefuehl-"+version+".apk";
        for(int i=0;i<assets.length();i++){
            JSONObject a=assets.getJSONObject(i);
            if(!expected.equals(a.getString("name")))continue;
            size=a.getLong("size");
            digest=a.getString("digest");
            if(size<=0||size>LIMIT||!digest.matches("sha256:[a-f0-9]{64}"))throw new IOException();
            url="https://github.com/"+REPO+"/releases/download/"+tag+"/"+expected;
            return tag;
        }
        throw new IOException();
    }
    private File file(){return new File(app.getCacheDir(),"updates/Bauchgefuehl.apk");}
    void download()throws Exception{
        File apk=file();
        if(!apk.getParentFile().isDirectory()&&!apk.getParentFile().mkdirs())throw new IOException();
        HttpsURLConnection c=connect(url);
        try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(apk)){
            byte[] buf=new byte[32768];
            long count=0;
            int n;
            while((n=in.read(buf))!=-1){
                count+=n;
                if(count>size)throw new IOException();
                out.write(buf,0,n);
            }
            if(count!=size)throw new IOException();
        }finally{c.disconnect();}
        verify();
    }
    private void verify()throws Exception{
        File apk=file();
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(apk)){
            byte[] buffer=new byte[32768];
            int n;
            while((n=in.read(buffer))!=-1)sha.update(buffer,0,n);
        }
        StringBuilder hash=new StringBuilder("sha256:");
        for(byte b:sha.digest())hash.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
        if(!hash.toString().equals(digest))throw new IOException();
        PackageInfo next=app.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
        if(next==null||!installed.packageName.equals(next.packageName)||
           !version.equals(next.versionName)||next.getLongVersionCode()<=installed.getLongVersionCode()||
           next.signingInfo==null||installed.signingInfo==null||
           !Arrays.equals(installed.signingInfo.getApkContentsSigners(),next.signingInfo.getApkContentsSigners()))
            throw new IOException();
    }
    Intent installer()throws Exception{
        verify();
        Uri uri=androidx.core.content.FileProvider.getUriForFile(app,app.getPackageName()+".camera",file());
        return new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }
}
