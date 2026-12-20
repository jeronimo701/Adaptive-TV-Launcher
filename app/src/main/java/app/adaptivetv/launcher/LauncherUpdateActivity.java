package app.adaptivetv.launcher;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class LauncherUpdateActivity extends Activity {
    private static final int INSTALL_ACCESS = 39301;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private ScreenStyle style;
    private TextView status;
    private ProgressBar progress;
    private Button primary;
    private Future<?> future;
    private int generation;
    private boolean foreground;
    private boolean busy;
    private boolean awaitingPermission;
    private boolean openOnResume;
    private String readyName;
    private String readyVersion;
    private boolean readyReinstall;
    private LauncherReleaseCheck.Release offer;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        style = new ScreenStyle(this);
        if (state != null) {
            String name = state.getString("update-ready");
            String version = LauncherReleaseCheck.normalized(state.getString("update-version"));
            if (LauncherApkProvider.safeName(name) && version!=null) {
                readyName = name;
                readyVersion = version;
                readyReinstall = state.getBoolean("update-reinstall");
            }
            awaitingPermission = state.getBoolean("update-awaiting");
            openOnResume = state.getBoolean("update-open");
        }
        LinearLayout content=new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(style.dp(32),style.dp(24),style.dp(32),style.dp(28));
        TextView title=new TextView(this);
        title.setText("Обновления Adaptive TV");
        title.setTextSize(25);
        content.addView(title);
        TextView from=new TextView(this);
        from.setText("Текущая версия: " + currentVersion() + "  ·  GitHub");
        from.setTextSize(16);
        style.muted(from);
        add(content,from);
        status=new TextView(this);
        status.setTextSize(18);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(content,status);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        add(content,progress);
        primary=new Button(this);
        primary.setTextSize(17);
        primary.setOnClickListener(v->{
            if (busy) cancelTask();
            else if (readyName != null) installReady();
            else if (offer != null) download(offer);
            else check();
        });
        add(content,primary);
        Button back=new Button(this);
        back.setText("Назад");
        back.setOnClickListener(v->finish());
        add(content,back);
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(content);
        setContentView(scroll);
        style.attach(scroll);
        primary.requestFocus();
        if(readyName!=null && new File(LauncherApkProvider.folder(this),readyName).isFile()){
            message("Обновление скачано.", "Открыть установщик");
        }else{
            readyName=null;
            awaitingPermission=false;
            openOnResume=false;
            message("Проверить последний стабильный релиз на GitHub.", "Проверить обновления");
            if(state==null) check();
        }
    }

    private void add(LinearLayout root, View child) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=style.dp(12);
        root.addView(child,lp);
    }

    private String currentVersion() {
        try { return getPackageManager().getPackageInfo(getPackageName(),0).versionName; }
        catch (PackageManager.NameNotFoundException ignored) { return ""; }
    }

    private void message(String text,String button) {
        status.setText(text);
        primary.setText(button);
    }

    private int startTask(String text,boolean downloading) {
        cancelWorker();
        busy=true;
        message(text,"Отменить");
        progress.setIndeterminate(!downloading);
        progress.setProgress(0);
        progress.setVisibility(View.VISIBLE);
        return generation;
    }
    private boolean active(int token) { return generation==token && !isDestroyed() && !isFinishing(); }
    private void complete(int token, Runnable result) {
        runOnUiThread(()->{
            if (!active(token)) return;
            busy=false;
            progress.setVisibility(View.GONE);
            result.run();
        });
    }

    private void check() {
        final int token=startTask("Проверяю GitHub…",false);
        future=worker.submit(()->{
            try {
                LauncherReleaseCheck.Release release=LauncherReleaseCheck.check(currentVersion());
                complete(token,()->{
                    offer=release;
                    if(release==null) message("Обновлений нет. У тебя актуальная версия.", "Проверить снова");
                    else {
                        String size=String.format(java.util.Locale.forLanguageTag("ru-RU"),"%.1f МБ",release.size()/1048576.0);
                        String text=release.reinstall()?"Версии совпадают: "+release.version()+". Можно переустановить приложение."
                                :"Доступна версия "+release.version()+".";
                        message(text+" Размер: "+size,release.reinstall()?"Скачать и переустановить":"Скачать");
                    }
                });
            } catch(Exception error) { complete(token,()->message(errorText(error),"Проверить снова")); }
        });
    }

    private void download(LauncherReleaseCheck.Release release) {
        final int token=startTask("Скачиваю обновление…",true);
        future=worker.submit(()->{
            File partial=null;
            try {
                File folder=LauncherApkProvider.folder(this);
                if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("Не удалось создать временную папку.");
                LauncherUpdateCache.prunePartials(folder);
                String random=UUID.randomUUID().toString().replace("-","");
                partial=new File(folder,"download-"+random+".apk");
                LauncherReleaseCheck.download(release,partial,percent->runOnUiThread(()->{
                    if(active(token)) progress.setProgress(percent);
                }));
                verify(partial,release.version(),release.reinstall());
                if (Thread.currentThread().isInterrupted()) return;
                String name="verified-"+random+".apk";
                LauncherUpdateCache.publish(partial,name);
                complete(token,()->{
                    offer=null;
                    readyName=name;
                    readyVersion=release.version();
                    readyReinstall=release.reinstall();
                    message("Обновление скачано и проверено.", "Открыть установщик");
                    if(foreground && hasWindowFocus()) installReady();
                    else openOnResume=true;
                });
            }catch(Exception error){complete(token,()->message(errorText(error),release.reinstall()?"Скачать и переустановить":"Скачать снова"));}
            finally { if(partial!=null)partial.delete(); }
        });
    }

    private void verify(File apk,String expectedVersion,boolean allowReinstall) throws Exception {
        PackageManager pm=getPackageManager();
        int flags=Build.VERSION.SDK_INT>=28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageInfo old=pm.getPackageInfo(getPackageName(),flags);
        PackageInfo loaded=pm.getPackageArchiveInfo(apk.getAbsolutePath(),flags);
        if(loaded==null || !getPackageName().equals(loaded.packageName))
            throw new IOException("Этот APK не является обновлением Adaptive TV.");
        String downloadedVersion=LauncherReleaseCheck.normalized(loaded.versionName);
        if(expectedVersion==null || !expectedVersion.equals(downloadedVersion))
            throw new IOException("Версия внутри APK не совпадает с релизом.");
        if(!LauncherReleaseCheck.versionAllowed(code(old),LauncherReleaseCheck.normalized(old.versionName),
                code(loaded),downloadedVersion,allowReinstall))
            throw new IOException("APK нельзя поставить поверх установленной версии.");
        Signature[] a=signers(old), b=signers(loaded);
        if(a==null || b==null || a.length==0 || b.length==0 || a.length!=b.length
                || !new HashSet<>(Arrays.asList(a)).equals(new HashSet<>(Arrays.asList(b))))
            throw new IOException("Подпись APK не совпадает с установленным приложением.");
    }

    private static long code(PackageInfo info) {
        return Build.VERSION.SDK_INT>=28 ? info.getLongVersionCode() : info.versionCode;
    }

    private static Signature[] signers(PackageInfo info) {
        return Build.VERSION.SDK_INT>=28
                ? (info.signingInfo==null ? null : info.signingInfo.getApkContentsSigners()) : info.signatures;
    }

    private void installReady() {
        if(readyName==null || busy || awaitingPermission) return;
        openOnResume=false;
        if(!new File(LauncherApkProvider.folder(this),readyName).isFile()){
            readyName=null;
            message("Файл обновления больше недоступен. Проверь обновления ещё раз.", "Проверить снова");
            return;
        }
        if(!getPackageManager().canRequestPackageInstalls()){
            style.show(style.dialog("Разрешение Android")
                    .setMessage("Разреши установку приложений из этого источника для Adaptive TV. После возврата откроется системное окно установки.")
                    .setNegativeButton("Позже",null)
                    .setPositiveButton("Открыть настройки",(dialog,which)->{
                        try{
                            awaitingPermission=true;
                            startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:"+getPackageName())),INSTALL_ACCESS);
                        }catch(ActivityNotFoundException|SecurityException ex){
                            awaitingPermission=false;
                            message("Разреши установку для Adaptive TV в настройках безопасности Android, затем повтори.", "Открыть установщик");
                        }
                    }).create());
            return;
        }
        String name=readyName;
        String version=readyVersion;
        boolean reinstall=readyReinstall;
        final int token=startTask("Проверяю APK перед установкой…",false);
        future=worker.submit(()->{
            try {
                verify(new File(LauncherApkProvider.folder(this),name),version,reinstall);
                complete(token,()->launchInstaller(name));
            }catch(Exception error){
                complete(token,()->{
                    readyName=null;
                    message(errorText(error),"Проверить снова");
                });
            }
        });
    }

    private void launchInstaller(String name) {
        if (!foreground || !hasWindowFocus()) {
            openOnResume=true;
            message("Обновление скачано и проверено.", "Открыть установщик");
            return;
        }
        Uri uri=LauncherApkProvider.uri(this,name);
        Intent install=new Intent(Intent.ACTION_VIEW);
        install.setDataAndType(uri,LauncherApkProvider.MIME);
        install.setClipData(ClipData.newRawUri("APK",uri));
        install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{
            // Only a system package installer should receive the grant and confirmation request.
            java.util.List<ResolveInfo> system=getPackageManager().queryIntentActivities(install,
                    PackageManager.MATCH_DEFAULT_ONLY | PackageManager.MATCH_SYSTEM_ONLY);
            if(system.isEmpty()) throw new ActivityNotFoundException();
            ResolveInfo target=system.get(0);
            install.setComponent(new ComponentName(target.activityInfo.packageName,target.activityInfo.name));
            startActivity(install);
            message("Подтверди установку в системном окне Android.", "Открыть установщик");
        }catch(ActivityNotFoundException|SecurityException error){
            message("Не удалось открыть системный установщик Android.", "Открыть установщик");
        }
    }

    private void maybeInstall() {
        if(openOnResume && foreground && hasWindowFocus() && !awaitingPermission && !busy) installReady();
    }

    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus && primary!=null) maybeInstall();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=INSTALL_ACCESS)return;
        awaitingPermission=false;
        if(getPackageManager().canRequestPackageInstalls()) openOnResume=true;
        else message("Android не разрешил установку. Скачанный файл сохранён.", "Открыть установщик");
        maybeInstall();
    }

    @Override protected void onResume(){super.onResume();foreground=true;style.resume();maybeInstall();}
    @Override protected void onPause(){foreground=false;style.pause();super.onPause();}
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        out.putString("update-ready",readyName);
        out.putString("update-version",readyVersion);
        out.putBoolean("update-reinstall",readyReinstall);
        out.putBoolean("update-awaiting",awaitingPermission);
        out.putBoolean("update-open",openOnResume);
    }

    private void cancelWorker() {
        generation++;
        if(future!=null){future.cancel(true);future=null;}
    }
    private void cancelTask() {
        cancelWorker();
        busy=false;
        progress.setVisibility(View.GONE);
        message("Отменено.", readyName!=null?"Открыть установщик":offer==null?"Проверить снова":offer.reinstall()?"Скачать и переустановить":"Скачать");
    }
    @Override protected void onDestroy() {
        cancelWorker();
        worker.shutdownNow();
        style.close();
        super.onDestroy();
    }
    private static String errorText(Exception error) {
        if(error instanceof SocketTimeoutException) return "GitHub долго не отвечает. Попробуй ещё раз.";
        if(error instanceof UnknownHostException) return "Нет связи с GitHub. Проверь подключение.";
        if(error instanceof IOException){
            String m=error.getMessage();
            if(m!=null && !m.trim().isEmpty() && m.length()<=140 && m.matches("^[А-Яа-яЁё].*")) return m;
        }
        return "Не удалось получить или проверить обновление. Попробуй ещё раз.";
    }
}
