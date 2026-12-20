package app.adaptivetv.launcher;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/** Only verified, named update APKs can be shared, and only through a read URI grant. */
public final class LauncherApkProvider extends ContentProvider {
    static final String MIME = "application/vnd.android.package-archive";

    static File folder(Context context) { return new File(context.getCacheDir(), "launcher-updates"); }
    static String authority(Context context) { return context.getPackageName()+".update-apk"; }
    static boolean safeName(String name) { return LauncherUpdateCache.verifiedName(name); }
    static Uri uri(Context context, String name) {
        if (!safeName(name)) throw new IllegalArgumentException("Invalid update file");
        return new Uri.Builder().scheme("content").authority(authority(context)).appendPath(name).build();
    }
    private File resolve(Uri uri) {
        Context context = getContext();
        List<String> path = uri.getPathSegments();
        if (context == null || !"content".equals(uri.getScheme()) || !authority(context).equals(uri.getAuthority())
                || uri.getQuery()!=null || uri.getFragment()!=null || path.size()!=1 || !safeName(path.get(0)))
            throw new IllegalArgumentException("Invalid update URI");
        return new File(folder(context), path.get(0));
    }
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { resolve(uri); return MIME; }
    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("Read-only update APK");
        return ParcelFileDescriptor.open(resolve(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri uri, String[] columns, String selection, String[] args, String order) {
        File apk=resolve(uri);
        if(columns==null) columns=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor cursor=new MatrixCursor(columns,1);
        if(apk.isFile()){
            Object[] row=new Object[columns.length];
            for(int i=0;i<columns.length;i++){
                if(OpenableColumns.DISPLAY_NAME.equals(columns[i])) row[i]="Adaptive-TV-Launcher.apk";
                if(OpenableColumns.SIZE.equals(columns[i])) row[i]=apk.length();
            }
            cursor.addRow(row);
        }
        return cursor;
    }
    @Override public Uri insert(Uri uri, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues v,String s,String[] a) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri,String s,String[] a) { throw new UnsupportedOperationException(); }
}
