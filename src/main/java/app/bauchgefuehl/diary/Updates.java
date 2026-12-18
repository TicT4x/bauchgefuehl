package app.bauchgefuehl.diary;

import android.content.Context;
import java.io.*;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Read release metadata only. Never fetch an APK or request installation. */
final class Updates {
    private static final String API="https://api.github.com/repos/TicT4x/bauchgefuehl/releases/latest";
    private final String current;
    Updates(Context context)throws Exception{
        current=context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionName;
    }
    String check()throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)new URL(API).openConnection();
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setConnectTimeout(12000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent","Bauchgefuehl-Android");
        try{
            int status=c.getResponseCode();
            if(status==404)return null;
            if(status!=200)throw new IOException();
            StringBuilder json=new StringBuilder();
            try(Reader in=new InputStreamReader(c.getInputStream(),"UTF-8")){
                char[] buf=new char[4096];
                int n;
                while((n=in.read(buf))!=-1){
                    if(json.length()+n>1000000)throw new IOException();
                    json.append(buf,0,n);
                }
            }
            JSONObject release=new JSONObject(json.toString());
            String tag=release.getString("tag_name");
            if(release.optBoolean("draft")||release.optBoolean("prerelease")||
               !tag.matches("v[0-9]+[.][0-9]+[.][0-9]+"))throw new IOException();
            return Version.newer(tag.substring(1),current)?tag:null;
        }finally{c.disconnect();}
    }
}
