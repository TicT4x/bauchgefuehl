package app.bauchgefuehl.diary;

import android.util.Base64;
import org.json.*;
import java.net.*;
import java.io.*;
import javax.net.ssl.HttpsURLConnection;

final class Providers {
    static class Failure extends Exception { Failure(String message){super(message);} }
    static JSONObject obj(Object... fields)throws JSONException{
        JSONObject o=new JSONObject();
        for(int i=0;i<fields.length;i+=2)o.put((String)fields[i],fields[i+1]);
        return o;
    }
    static String send(int p,String model,String key,String text,byte[] image)throws Exception{
        if(key.isEmpty()||!model.matches("[a-zA-Z0-9._-]{1,100}"))
            throw new Failure("Schlüssel oder Modell fehlt oder ist ungültig.");
        if(image!=null&&image.length==0)throw new Failure("Foto ist nicht verfügbar.");
        String data=image==null?null:Base64.encodeToString(image,Base64.NO_WRAP);
        String url;
        JSONObject body;
        JSONArray parts=new JSONArray();
        switch(p){
            case 0:
                url="https://api.openai.com/v1/chat/completions";
                parts.put(obj("type","text","text",text));
                if(data!=null)parts.put(obj("type","image_url","image_url",obj("url","data:image/jpeg;base64,"+data)));
                body=obj("model",model,"store",false,"messages",new JSONArray().put(obj("role","user","content",parts)));
                break;
            case 1:
                url="https://generativelanguage.googleapis.com/v1beta/models/"+model+":generateContent";
                parts.put(obj("text",text));
                if(data!=null)parts.put(obj("inlineData",obj("mimeType","image/jpeg","data",data)));
                body=obj("contents",new JSONArray().put(obj("parts",parts)));
                break;
            case 2:
                url="https://api.anthropic.com/v1/messages";
                if(data!=null)parts.put(obj("type","image","source",obj("type","base64","media_type","image/jpeg","data",data)));
                parts.put(obj("type","text","text",text));
                body=obj("model",model,"max_tokens",1500,"messages",new JSONArray().put(obj("role","user","content",parts)));
                break;
            default: throw new Failure("Unbekannter Anbieter");
        }
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(15000);
        c.setReadTimeout(75000);
        c.setUseCaches(false);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type","application/json");
        if(p==0)c.setRequestProperty("Authorization","Bearer "+key);
        if(p==1)c.setRequestProperty("x-goog-api-key",key);
        if(p==2){
            c.setRequestProperty("x-api-key",key);
            c.setRequestProperty("anthropic-version","2023-06-01");
        }
        try{
            byte[] bytes=body.toString().getBytes("UTF-8");
            c.setFixedLengthStreamingMode(bytes.length);
            try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            int status=c.getResponseCode();
            if(status!=200)throw new Failure("HTTP "+status+" · Bitte Schlüssel, Modell und API-Guthaben prüfen.");
            StringBuilder sb=new StringBuilder();
            try(BufferedReader in=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
                String line;
                while((line=in.readLine())!=null){
                    sb.append(line);
                    if(sb.length()>1000000)throw new Failure("Antwort zu lang");
                }
            }
            JSONObject res=new JSONObject(sb.toString());
            if(p==0)return res.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
            JSONArray result=p==1?res.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts"):res.getJSONArray("content");
            for(int i=0;i<result.length();i++){
                JSONObject part=result.getJSONObject(i);
                if(part.has("text")&&!part.optBoolean("thought"))return part.getString("text");
            }
            throw new Failure("Keine Textantwort erhalten.");
        }finally{c.disconnect();}
    }
}
