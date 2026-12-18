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
        JSONObject res=request(p,url,key,body);
        if(p==0)return res.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
        JSONArray result=p==1?res.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts"):res.getJSONArray("content");
        StringBuilder textParts=new StringBuilder();
        for(int i=0;i<result.length();i++){
            JSONObject part=result.getJSONObject(i);
            if(part.has("text")&&!part.optBoolean("thought"))textParts.append(part.getString("text"));
        }
        if(textParts.length()==0)throw new Failure("Keine Textantwort erhalten.");
        return textParts.toString();
    }

    static String models(int p,String key)throws Exception{
        if(key.isEmpty())throw new Failure("Bitte einen API-Schlüssel eingeben.");
        String base=switch(p){
            case 0 -> "https://api.openai.com/v1/models";
            case 1 -> "https://generativelanguage.googleapis.com/v1beta/models?pageSize=100";
            case 2 -> "https://api.anthropic.com/v1/models?limit=100";
            default -> throw new Failure("Unbekannter Anbieter");
        };
        java.util.Set<String> ids=new java.util.TreeSet<>();
        String url=base;
        for(int page=0;page<20;page++){
            JSONObject response=request(p,url,key,null);
            JSONArray list=response.getJSONArray(p==1?"models":"data");
            for(int i=0;i<list.length();i++){
                JSONObject m=list.getJSONObject(i);
                String id=m.getString(p==1?"name":"id").replaceFirst("^models/","");
                if(!id.matches("[a-zA-Z0-9._-]{1,100}"))continue;
                if(p==1){
                    JSONArray actions=m.optJSONArray("supportedGenerationMethods");
                    boolean ok=actions==null;
                    if(actions!=null)for(int j=0;j<actions.length();j++)
                        if("generateContent".equals(actions.getString(j)))ok=true;
                    if(!ok)continue;
                }
                ids.add(id);
            }
            String next=p==1?response.optString("nextPageToken",""):
                p==2&&response.optBoolean("has_more")?response.getString("last_id"):"";
            if(next.isEmpty())break;
            url=base+(p==1?"&pageToken=":"&after_id=")+URLEncoder.encode(next,"UTF-8");
        }
        return new JSONArray(ids).toString();
    }

    private static Failure failure(int status){
        String reason=switch(status){
            case 400 -> "Anfrage abgelehnt. Bitte Modell und Bildunterstützung prüfen.";
            case 401,403 -> "Bitte API-Schlüssel und Zugriffsrechte prüfen.";
            case 404 -> "Modell nicht verfügbar. Modellliste aktualisieren.";
            case 429 -> "Anfragelimit erreicht. Bitte später versuchen oder Kontingent prüfen.";
            case 503,529 -> "Dienst vorübergehend überlastet. Bitte später erneut versuchen.";
            default -> "Anbieterfehler. Bitte später erneut versuchen.";
        };
        return new Failure("HTTP "+status+" · "+reason);
    }

    private static JSONObject request(int p,String url,String key,JSONObject body)throws Exception{
        for(int attempt=0;;attempt++){
            if(Thread.interrupted())throw new InterruptedException();
            HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(75000);
            c.setUseCaches(false);
            c.setRequestMethod(body==null?"GET":"POST");
            c.setDoOutput(body!=null);
            c.setRequestProperty("Content-Type","application/json");
            if(p==0)c.setRequestProperty("Authorization","Bearer "+key);
            if(p==1)c.setRequestProperty("x-goog-api-key",key);
            if(p==2){
                c.setRequestProperty("x-api-key",key);
                c.setRequestProperty("anthropic-version","2023-06-01");
            }
            try{
                if(body!=null){
                    byte[] bytes=body.toString().getBytes("UTF-8");
                    c.setFixedLengthStreamingMode(bytes.length);
                    try(OutputStream out=c.getOutputStream()){out.write(bytes);}
                }
                int status=c.getResponseCode();
                if((status==503||status==529)&&attempt<2){
                    int seconds=c.getHeaderFieldInt("Retry-After",0);
                    if(seconds>12)throw failure(status);
                    c.disconnect();
                    Thread.sleep(Math.max(1<<attempt,seconds)*1000L);
                    continue;
                }
                if(status!=200)throw failure(status);
                StringBuilder sb=new StringBuilder();
                try(BufferedReader in=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"))){
                    String line;
                    while((line=in.readLine())!=null){
                        sb.append(line);
                        if(sb.length()>2000000)throw new Failure("Antwort zu lang");
                    }
                }
                return new JSONObject(sb.toString());
            }finally{c.disconnect();}
        }
    }
}
