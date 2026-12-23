package com.temzit.store;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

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

    /**
     * One answer per screen. Android answers on the session it was given, so the session id is
     * the key: two screens can never take each other's verdict, and a closed screen is dropped
     * instead of being written to.
     */
    private static final Map<Integer, InstallStatus> listeners = new HashMap<>();

    static void deliverStatus(int sessionId, int status, String message) {
        InstallStatus l;
        synchronized (listeners) {
            l = listeners.get(sessionId);
            if (l == null) return;
            if (status != PackageInstaller.STATUS_PENDING_USER_ACTION) listeners.remove(sessionId);
        }
        l.onStatus(status, message);
    }

    /** The screen is gone: stop listening, so a late answer has nowhere to land. */
    public static void forget(InstallStatus listener) {
        if (listener == null) return;
        synchronized (listeners) {
            for (Iterator<Map.Entry<Integer, InstallStatus>> it = listeners.entrySet().iterator(); it.hasNext(); ) {
                if (it.next().getValue() == listener) it.remove();
            }
        }
    }

    /**
     * Streams the file into a PackageInstaller session and commits it. Android answers with
     * STATUS_PENDING_USER_ACTION while its installer window is up, then with the real outcome,
     * so the screen never has to guess or time out.
     */
    public static void startInstall(Context c, File apk, String pkg, InstallStatus listener) throws Exception {
        PackageInstaller installer = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(pkg);
        int id = installer.createSession(params);
        synchronized (listeners) {
            listeners.put(id, listener);
        }
        boolean committed = false;
        PackageInstaller.Session session = null;
        try {
            session = installer.openSession(id);
            InputStream in = new FileInputStream(apk);
            try {
                OutputStream out = session.openWrite("base.apk", 0, apk.length());
                try {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    session.fsync(out);
                } finally {
                    out.close();
                }
            } finally {
                in.close();
            }
            Intent callback = new Intent(c, InstallReceiver.class)
                    .setAction(InstallReceiver.ACTION)
                    .putExtra(InstallReceiver.EXTRA_SESSION, id);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pending = PendingIntent.getBroadcast(c, id, callback, flags);
            session.commit(pending.getIntentSender());
            committed = true;
        } finally {
            if (session != null) session.close();
            if (!committed) {
                // Nothing reached Android: drop the half-written session instead of leaving it
                // open with a copy of the file inside it.
                synchronized (listeners) {
                    listeners.remove(id);
                }
                try {
                    installer.abandonSession(id);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    /**
     * Downloads one APK into the cache and returns the file.
     *
     * Each download gets its own name: a copy saved from the app page and an install running
     * from the update page must never write over each other's file, and a download that dies
     * leaves no file behind.
     */
    public static File download(Context c, Feed.Release r, Progress p) throws Exception {
        File dir = new File(c.getCacheDir(), "updates");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("no cache");
        prune(dir);
        File out = new File(dir, "download-" + System.nanoTime() + ".apk");
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(r.url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", Feed.USER_AGENT);
            int code = conn.getResponseCode();
            if (code >= 400) throw new Exception("HTTP " + code);
            long total = conn.getContentLengthLong();
            if (total <= 0) total = r.size;
            InputStream in = conn.getInputStream();
            try {
                FileOutputStream fos = new FileOutputStream(out);
                try {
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
                    if (p != null) p.onProgress(100, done, total);
                    if (total > 0 && done < total) throw new Exception("incomplete " + done + "/" + total);
                } finally {
                    fos.close();
                }
            } finally {
                in.close();
            }
            if (r.size > 0 && out.length() != r.size) throw new Exception("size " + out.length() + "/" + r.size);
            return out;
        } catch (Exception e) {
            out.delete();
            throw e;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** A download whose screen was closed an hour ago is nobody's file any more. */
    private static void prune(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return;
        long cutoff = System.currentTimeMillis() - 60 * 60_000L;
        for (File f : files) {
            String n = f.getName();
            if (n.startsWith("download-") && n.endsWith(".apk") && f.lastModified() < cutoff) f.delete();
        }
    }

    /** Deletes one downloaded file, when the screen is done with it. */
    public static void discard(File apk) {
        if (apk != null && apk.exists()) apk.delete();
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
            int code = (int) (Build.VERSION.SDK_INT >= 28 ? ai.getLongVersionCode() : ai.versionCode);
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
