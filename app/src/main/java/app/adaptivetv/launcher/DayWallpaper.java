package app.adaptivetv.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.AtomicFile;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One shared sampled bitmap. Cache/network IO never runs while constructing a screen. */
final class DayWallpaper implements SharedPreferences.OnSharedPreferenceChangeListener {
    private static DayWallpaper instance;
    static synchronized DayWallpaper get(Context context){if(instance==null)instance=new DayWallpaper(context.getApplicationContext());return instance;}
    private final Context context;private final SharedPreferences prefs;private final Handler main=new Handler(Looper.getMainLooper());
    private final WeakHashMap<android.view.View,Drawable> roots=new WeakHashMap<>();
    private ExecutorService worker;private WallpaperClient client;private int generation;private boolean running,cacheRequested;private Bitmap bitmap;private String bitmapSource="";
    private DayWallpaper(Context context){this.context=context;prefs=context.getSharedPreferences("launcher",Context.MODE_PRIVATE);prefs.registerOnSharedPreferenceChangeListener(this);}
    void bind(android.view.View view,Drawable fallback){roots.put(view,fallback);paint(view,fallback);String source=prefs.getString("wallpaperSource","off");if(!source.equals("off")&&!cacheRequested){cacheRequested=true;refresh(false,null);}}
    private void paint(android.view.View view,Drawable fallback){String source=prefs.getString("wallpaperSource","off");ThemePalette theme=new ThemePalette(prefs);view.setBackground(bitmap!=null&&source.equals(bitmapSource)&&!source.equals("off")?new PhotoDrawable(bitmap,ThemePalette.photoOverlay(theme.ink,theme.muted,theme.bg,prefs.getInt("backgroundDim",0))):fallback);}
    private void redraw(){for(java.util.Map.Entry<android.view.View,Drawable> entry:roots.entrySet())paint(entry.getKey(),entry.getValue());}
    String status(){if(prefs.getString("wallpaperSource","off").equals("off"))return "Сетевые обои выключены";String status=prefs.getString("wallpaperStatus","Изображение ещё не загружено"),credit=prefs.getString("wallpaperCredit","");return status.startsWith("Не обновлено")&&!credit.isEmpty()?credit+"\n"+status:status;}
    synchronized void sync(){String source=prefs.getString("wallpaperSource","off");android.app.job.JobScheduler scheduler=context.getSystemService(android.app.job.JobScheduler.class);if(scheduler!=null){if(source.equals("off")||!prefs.getBoolean("wallpaperAuto",false))scheduler.cancel(6060);else{long hours=prefs.getInt("wallpaperHours",24);android.app.job.JobInfo job=new android.app.job.JobInfo.Builder(6060,new android.content.ComponentName(context,WallpaperJob.class)).setRequiredNetworkType(android.app.job.JobInfo.NETWORK_TYPE_ANY).setPeriodic(hours*3600000L).setPersisted(true).build();scheduler.schedule(job);}}
        if(source.equals("off")){cancel();cacheRequested=false;bitmap=null;bitmapSource="";main.post(this::redraw);}
    }
    @Override public void onSharedPreferenceChanged(SharedPreferences p,String key){if(key!=null&&(key.equals("wallpaperSource")||key.equals("wallpaperAuto")||key.equals("wallpaperHours"))){cancel();cacheRequested=false;sync();main.post(()->{redraw();if(!prefs.getString("wallpaperSource","off").equals("off")){cacheRequested=true;refresh("wallpaperSource".equals(key),null);}});}else if("backgroundDim".equals(key))main.post(this::redraw);}
    synchronized void cancel(){generation++;if(client!=null)client.cancel();client=null;running=false;if(worker!=null){worker.shutdownNow();worker=null;}}
    synchronized void refresh(boolean force,Runnable finished){
        String source=prefs.getString("wallpaperSource","off");if(source.equals("off")||running){if(finished!=null)main.post(finished);return;}
        running=true;int ticket=generation;if(worker==null)worker=Executors.newSingleThreadExecutor(task->{Thread thread=new Thread(task,"AdaptiveTV-wallpaper");thread.setDaemon(true);return thread;});WallpaperClient request=new WallpaperClient();request.redditUser(context.getSharedPreferences("wallpaper-auth",Context.MODE_PRIVATE).getString("user",""));client=request;
        worker.execute(()->{try{
            File folder=new File(context.getFilesDir(),"day-wallpaper");if(!folder.exists()&&!folder.mkdirs())throw new java.io.IOException("Нет места для обоев");AtomicFile manifest=new AtomicFile(new File(folder,"current.json"));JSONObject metadata=null;Bitmap cached=null;
            try{metadata=new JSONObject(SettingsBackup.read(manifest.openRead()));if(metadata.optString("image").matches("[a-f0-9]{64}\\.jpg")){File file=new File(folder,metadata.getString("image"));if(file.length()<=8*1024*1024)cached=decode(java.nio.file.Files.readAllBytes(file.toPath()));}}catch(Exception ignored){}
            if(cached!=null){Bitmap ready=cached;String credit=metadata.optString("title")+"\n"+metadata.optString("credit");main.post(()->{publish(ticket,source,ready);if(ticket==generation)prefs.edit().putString("wallpaperCredit",credit).apply();});}
            boolean stale=metadata==null||!metadata.optString("source").equals(source)||System.currentTimeMillis()-metadata.optLong("updatedAt")>=prefs.getInt("wallpaperHours",24)*3600000L;
            if(force||(prefs.getBoolean("wallpaperAuto",false)&&stale)||cached==null){
                WallpaperClient.Photo photo=request.photo(source,context.getSharedPreferences("wallpaper-auth",Context.MODE_PRIVATE).getString("token",""));Bitmap ready=decode(request.image(photo));java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();ready.compress(Bitmap.CompressFormat.JPEG,85,bytes);byte[] data=bytes.toByteArray();StringBuilder name=new StringBuilder();for(byte b:java.security.MessageDigest.getInstance("SHA-256").digest(data))name.append(String.format(java.util.Locale.ROOT,"%02x",b&255));String filename=name+".jpg";
                synchronized(this){if(ticket!=generation)return;write(new AtomicFile(new File(folder,filename)),data);JSONObject next=new JSONObject().put("source",source).put("image",filename).put("title",photo.title).put("credit",photo.credit).put("link",photo.link).put("updatedAt",System.currentTimeMillis());write(manifest,next.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));for(File old:folder.listFiles())if(old.getName().matches("[a-f0-9]{64}\\.jpg")&&!old.getName().equals(filename))old.delete();}
                main.post(()->{if(ticket==generation){publish(ticket,source,ready);prefs.edit().putString("wallpaperStatus",photo.title+"\n"+photo.credit).putString("wallpaperCredit",photo.title+"\n"+photo.credit).apply();}});
            }
        }catch(Exception error){main.post(()->{if(ticket==generation)prefs.edit().putString("wallpaperStatus","Не обновлено: "+(error.getMessage()==null?"ошибка источника":error.getMessage())).apply();});}
        finally{synchronized(this){if(ticket==generation){running=false;client=null;if(worker!=null){worker.shutdown();worker=null;}}}if(finished!=null)main.post(finished);}});
    }
    private void publish(int ticket,String source,Bitmap ready){if(ticket==generation&&source.equals(prefs.getString("wallpaperSource","off"))){bitmap=ready;bitmapSource=source;redraw();}}
    private static void write(AtomicFile file,byte[] data)throws Exception{FileOutputStream output=null;try{output=file.startWrite();output.write(data);file.finishWrite(output);}catch(Exception error){file.failWrite(output);throw error;}}
    private static Bitmap decode(byte[] data)throws Exception{BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,bounds);if(bounds.outWidth<=0||bounds.outHeight<=0||(long)bounds.outWidth*bounds.outHeight>32000000L)throw new java.io.IOException("Неподдерживаемый размер изображения");BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=1;while(bounds.outWidth/options.inSampleSize>1920||bounds.outHeight/options.inSampleSize>1080)options.inSampleSize*=2;options.inPreferredConfig=Bitmap.Config.RGB_565;Bitmap bitmap=BitmapFactory.decodeByteArray(data,0,data.length,options);if(bitmap==null)throw new java.io.IOException("Формат изображения не поддерживается");return bitmap;}
    private static final class PhotoDrawable extends Drawable {private final Bitmap bitmap;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG),overlay=new Paint();PhotoDrawable(Bitmap bitmap,int color){this.bitmap=bitmap;overlay.setColor(color);}
        @Override public void draw(Canvas canvas){android.graphics.Rect bounds=getBounds();float scale=Math.max(bounds.width()/(float)bitmap.getWidth(),bounds.height()/(float)bitmap.getHeight()),w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;canvas.drawBitmap(bitmap,null,new RectF(bounds.exactCenterX()-w/2,bounds.exactCenterY()-h/2,bounds.exactCenterX()+w/2,bounds.exactCenterY()+h/2),paint);canvas.drawRect(bounds,overlay);}
        @Override public void setAlpha(int alpha){}@Override public void setColorFilter(ColorFilter filter){}@Override public int getOpacity(){return android.graphics.PixelFormat.OPAQUE;}
    }
}
