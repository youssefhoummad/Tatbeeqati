package com.temzit.store;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Downloads an update, checks it, and hands it to Android's installer. */
public final class Updater {

    public interface Progress {
        void onProgress(int percent, long done, long total);
    }

    public interface Result {
        void onInstallResult(boolean ok, String message);
    }

    static Result listener;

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

    /** Returns an Arabic reason when the file must not be installed, else null. */
    public static String check(Context c, File apk, Catalog.App app, Installed.Info installed) {
        PackageInfo ai = Installed.archiveInfo(c, apk.getPath());
        if (ai == null) return "الملف غير صالح";
        if (!app.pkg.equals(ai.packageName)) return "الملف لا يخص هذا التطبيق";
        int code = (int) (android.os.Build.VERSION.SDK_INT >= 28 ? ai.getLongVersionCode() : ai.versionCode);
        if (installed != null && code <= installed.versionCode) return "الملف ليس أحدث من نسختك";
        String sigApk = Installed.signatureOfArchive(c, apk.getPath());
        if (installed != null && !installed.signature.isEmpty() && !sigApk.isEmpty()
                && !installed.signature.equals(sigApk)) {
            return "التوقيع مختلف";
        }
        return null;
    }

    public static void install(Context c, File apk, Result r) throws Exception {
        listener = r;
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        int id = pi.createSession(params);
        PackageInstaller.Session session = pi.openSession(id);
        InputStream in = new java.io.FileInputStream(apk);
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

    static void deliver(boolean ok, String message) {
        Result r = listener;
        listener = null;
        if (r != null) r.onInstallResult(ok, message);
    }

    private Updater() {}
}
