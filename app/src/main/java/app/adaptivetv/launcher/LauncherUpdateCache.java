package app.adaptivetv.launcher;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

final class LauncherUpdateCache {
    private static final Pattern READY = Pattern.compile("verified-[0-9a-f]{32}[.]apk");
    private static final Pattern PART = Pattern.compile("download-[0-9a-f]{32}[.]apk");

    private LauncherUpdateCache() {}

    static boolean verifiedName(String name) {
        return name != null && READY.matcher(name).matches();
    }

    /** Publish only after validation; a failed move never removes the previous APK. */
    static synchronized void publish(File partial, String name) throws IOException {
        if (!verifiedName(name) || !PART.matcher(partial.getName()).matches()
                || Thread.currentThread().isInterrupted())
            throw new IOException("Invalid or cancelled update");
        File folder=partial.getParentFile();
        if (folder==null) throw new IOException("Missing update cache");
        File ready=new File(folder,name);
        if (ready.exists() || !partial.isFile() || !partial.renameTo(ready))
            throw new IOException("Could not save checked update");
        File[] entries=folder.listFiles();
        if (entries==null) return;
        // Unique names also ensure that an old installer URI never serves new bytes.
        for (File entry:entries)
            if (entry.isFile() && !entry.equals(ready) && verifiedName(entry.getName())) entry.delete();
    }

    static void prunePartials(File folder) {
        File[] entries=folder.listFiles();
        if (entries==null) return;
        long older=System.currentTimeMillis()-TimeUnit.DAYS.toMillis(1);
        for (File entry:entries)
            if (entry.isFile() && entry.lastModified()<older && PART.matcher(entry.getName()).matches())
                entry.delete();
    }
}