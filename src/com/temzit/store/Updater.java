package com.temzit.store;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Downloads an update, checks it, and hands it to Android's installer. */
public final class Updater {

    public static final String APK_MIME = "application/vnd.android.package-archive";

    public interface Progress {
        void onProgress(int percent, long done, long total);
    }

    /** The installer's own verdict, exactly as Android reports it. */
    public interface InstallStatus {
        void onStatus(int status, String message);
    }

    private static InstallStatus statusListener;

    static void deliverStatus(int status, String message) {
        InstallStatus l = statusListener;
        if (l != null) l.onStatus(status, message);
    }

    /**
     * Streams the file into a PackageInstaller session and commits it. Android answers with
     * STATUS_PENDING_USER_ACTION while its installer window is up, then with the real outcome,
     * so the screen never has to guess or time out.
     */
    public static void startInstall(Context c, File apk, String pkg, InstallStatus listener) throws Exception {
        statusListener = listener;
        PackageInstaller installer = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(pkg);
        int id = installer.createSession(params);
        PackageInstaller.Session session = installer.openSession(id);
        InputStream in = new FileInputStream(apk);
        OutputStream out = session.openWrite("base.apk", 0, apk.length());
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        session.fsync(out);
        in.close();
        out.close();
        Intent callback = new Intent(c, InstallReceiver.class).setAction(InstallReceiver.ACTION);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (android.os.Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
        PendingIntent pending = PendingIntent.getBroadcast(c, id, callback, flags);
        session.commit(pending.getIntentSender());
        session.close();
    }

    public static File download(Context c, Feed.Release r, Progress p) throws Exception {
        File dir = new File(c.getCacheDir(), "updates");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("no cache");
        File out = new File(dir, "update.apk");
        if (out.exists() && !out.delete()) throw new Exception("cannot clear old file");

        HttpURLConnection conn = (HttpURLConnection) new URL(r.url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "Tatbeeqati/1.0");
        int code = conn.getResponseCode();
        if (code >= 400) throw new Exception("HTTP " + code);
        long total = conn.getContentLengthLong();
        if (total <= 0) total = r.size;
        InputStream in = conn.getInputStream();
        FileOutputStream fos = new FileOutputStream(out);
        byte[] buf = new byte[32768];
        long done = 0;
        int n;
        long last = 0;
        while ((n = in.read(buf)) > 0) {
            fos.write(buf, 0, n);
            done += n;
            long now = System.currentTimeMillis();
            if (p != null && now - last > 120) {
                last = now;
                p.onProgress((int) Math.min(100, done * 100 / Math.max(total, 1)), done, total);
            }
        }
        fos.flush();
        fos.getFD().sync();
        fos.close();
        in.close();
        conn.disconnect();
        if (p != null) p.onProgress(100, done, total);
        if (total > 0 && done < total) throw new Exception("incomplete " + done + "/" + total);
        if (r.size > 0 && out.length() != r.size) throw new Exception("size " + out.length() + "/" + r.size);
        return out;
    }

    /**
     * Everything that must hold before the file is offered to the installer.
     * Returns an Arabic reason when it must not be installed, else null.
     *
     * installed is null when the app is not on the phone at all: then there is no version to beat
     * and no key to match, and only the file itself has to be sound.
     */
    public static String check(Context c, File apk, Catalog.App app, Installed.Info installed) {
        PackageInfo ai = Installed.archiveInfo(c, apk.getPath());
        if (ai == null) return "الملف غير صالح";
        if (!app.pkg.equals(ai.packageName)) return "الملف لا يخص هذا التطبيق";
        String sigApk = Installed.signatureOfArchive(c, apk.getPath());
        if (sigApk.isEmpty()) return "الملف غير موقّع";
        if (installed != null) {
            int code = (int) (android.os.Build.VERSION.SDK_INT >= 28 ? ai.getLongVersionCode() : ai.versionCode);
            if (code <= installed.versionCode) return "الملف ليس أحدث من نسختك";
            if (!installed.signature.isEmpty() && !installed.signature.equals(sigApk)) return "التوقيع مختلف";
        }
        return null;
    }

    /** True when Android will let this app hand an APK to the installer at all. */
    public static boolean canInstall(Context c) {
        try {
            return c.getPackageManager().canRequestPackageInstalls();
        } catch (Throwable t) {
            return false;
        }
    }

    /** The intent that hands this file to Android's installer, before anyone checks it resolves. */
    public static Intent viewIntent(File apk) {
        Uri uri = ApkProvider.uriFor(apk);
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, APK_MIME);
        // No FLAG_ACTIVITY_NEW_TASK here: an activity started for a result in a new task comes
        // straight back as RESULT_CANCELED, which is what made the installer look like it never opened.
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return i;
    }

    /** The same intent, or null when nothing on this device can take it. */
    public static Intent installerIntent(Context c, File apk) {
        Intent i = viewIntent(apk);
        try {
            if (c.getPackageManager().resolveActivity(i, 0) == null) return null;
        } catch (Throwable t) {
            return null;
        }
        return i;
    }

    private Updater() {}
}
