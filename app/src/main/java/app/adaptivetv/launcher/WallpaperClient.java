package app.adaptivetv.launcher;

import org.json.JSONObject;
import org.json.JSONArray;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URL;
import java.net.HttpURLConnection;

/** Preset-only sources. No arbitrary URLs, proxies or unauthenticated Reddit scraping. */
final class WallpaperClient {
    static final class Photo {final String title,credit,url,link;Photo(String title,String credit,String url,String link){this.title=title;this.credit=credit;this.url=url;this.link=link;}}
    private volatile HttpURLConnection connection;
    private volatile boolean cancelled;
    private String redditUser="";
    void redditUser(String user){redditUser=user.matches("[A-Za-z0-9_-]{1,32}")?user:"";}
    void cancel(){cancelled=true;HttpURLConnection current=connection;if(current!=null)current.disconnect();}
    private byte[] read(String url,int limit,String token)throws Exception{
        if(cancelled)throw new IOException("Загрузка отменена");URL target=new URL(url);if(!target.getProtocol().equals("https")||!(target.getHost().equals("www.bing.com")||target.getHost().equals("oauth.reddit.com")||target.getHost().equals("i.redd.it")))throw new IOException("Недопустимый сервер изображения");
        HttpURLConnection request=(HttpURLConnection)target.openConnection();connection=request;request.setInstanceFollowRedirects(false);request.setConnectTimeout(6000);request.setReadTimeout(10000);request.setRequestProperty("User-Agent","android:app.adaptivetv.launcher:v0.6.0"+(target.getHost().equals("oauth.reddit.com")?" (by /u/"+redditUser+")":""));if(!token.isEmpty())request.setRequestProperty("Authorization","bearer "+token);
        try{int status=request.getResponseCode();if(status!=200)throw new IOException("Источник ответил HTTP "+status);if(request.getContentLengthLong()>limit)throw new IOException("Изображение слишком большое");try(InputStream input=request.getInputStream();ByteArrayOutputStream output=new ByteArrayOutputStream()){byte[] buffer=new byte[8192];int count;long deadline=System.nanoTime()+20_000_000_000L;while((count=input.read(buffer))!=-1){if(cancelled||Thread.currentThread().isInterrupted())throw new IOException("Загрузка отменена");if(output.size()+count>limit||System.nanoTime()>deadline)throw new IOException("Превышен лимит загрузки");output.write(buffer,0,count);}return output.toByteArray();}}
        finally{request.disconnect();connection=null;}
    }
    Photo photo(String source,String redditToken)throws Exception{
        if(source.equals("bing"))return bing(new JSONObject(new String(read("https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=1&mkt=en-US",262144,""),java.nio.charset.StandardCharsets.UTF_8)));
        if(!source.equals("reddit_earth")&&!source.equals("reddit_space"))throw new IOException("Источник выключен");
        if(redditToken.isEmpty())throw new IOException("Reddit требует одобренный OAuth-токен; выберите Bing или настройте доступ через веб");
        if(redditUser.isEmpty())throw new IOException("Для Reddit укажите имя пользователя для User-Agent в настройках доступа");
        String community=source.equals("reddit_earth")?"EarthPorn":"SpacePorn";
        return reddit(new JSONObject(new String(read("https://oauth.reddit.com/r/"+community+"/top?t=day&limit=25&raw_json=1",262144,redditToken),java.nio.charset.StandardCharsets.UTF_8)));
    }
    static Photo bing(JSONObject root)throws Exception{
        JSONObject row=root.getJSONArray("images").getJSONObject(0);if(!row.optBoolean("wp",false))throw new IOException("Bing не разрешает использовать сегодняшнее фото как обои");String path=row.getString("url");if(!path.startsWith("/th?")||path.contains("\r")||path.contains("\n"))throw new IOException("Неожиданный адрес Bing");return new Photo(row.optString("title","Bing · изображение дня"),row.optString("copyright"),"https://www.bing.com"+path,row.optString("copyrightlink","https://www.bing.com"));
    }
    static Photo reddit(JSONObject root)throws Exception{
        JSONArray children=root.getJSONObject("data").getJSONArray("children");for(int i=0;i<children.length();i++){JSONObject row=children.getJSONObject(i).getJSONObject("data");String url=row.optString("url_overridden_by_dest",row.optString("url"));URL parsed;try{parsed=new URL(url);}catch(Exception ignored){continue;}
            if(row.optBoolean("over_18")||row.optBoolean("is_video")||row.optBoolean("is_self")||!parsed.getProtocol().equals("https")||!parsed.getHost().equals("i.redd.it")||!(parsed.getPath().endsWith(".jpg")||parsed.getPath().endsWith(".png")))continue;
            return new Photo(row.optString("title","Reddit"),"u/"+row.optString("author","unknown"),url,"https://www.reddit.com"+row.optString("permalink"));
        }throw new IOException("Подходящего фото за день не найдено");
    }
    byte[] image(Photo photo)throws Exception{return read(photo.url,8*1024*1024,"");}
}
