package com.temzit.store;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * The copy of an app's published APK that the store keeps on the phone.
 *
 * It lives in the store's own external files folder, so it needs no storage permission and no
 * picker, it survives a restart and an update of the store itself, and Android removes it only
 * when the store is uninstalled or its storage is cleared. One copy per app: saving a newer
 * release replaces the older file instead of piling versions up.
 */
public final class Saved {

    public static class Entry {
        public String pkg = "";
        public String version = "";
        public File file;
        public long size;
        public long savedAt;

        public boolean present() { return file != null && file.isFile(); }
    }

    /** Where the copies live: apk/ under the store's own external folder. */
    public static File dir(Context c) {
        File base = c.getExternalFilesDir(null);
        if (base == null) base = c.getFilesDir();
        File d = new File(base, "apk");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** The newest copy kept for this app, or null when none is. */
    public static Entry find(Context c, String pkg) {
        File[] files = dir(c).listFiles();
        if (files == null) return null;
        String prefix = pkg + "-";
        Entry best = null;
        for (File f : files) {
            String n = f.getName();
            if (!n.startsWith(prefix) || !n.endsWith(".apk") || !f.isFile()) continue;
            String v = n.substring(prefix.length(), n.length() - 4);
            if (best == null || Feed.compare(v, best.version) > 0) {
                Entry e = new Entry();
                e.pkg = pkg;
                e.version = v;
                e.file = f;
                e.size = f.length();
                e.savedAt = f.lastModified();
                best = e;
            }
        }
        return best;
    }

    /** Replaces whatever was kept for this app with this file, so one copy per app is kept. */
    public static Entry keep(Context c, String pkg, File apk, String version) throws Exception {
        File d = dir(c);
        deleteAll(d, pkg);
        File part = new File(d, pkg + "-" + version + ".part");
        File out = new File(d, pkg + "-" + version + ".apk");
        copy(apk, part);
        if (!part.renameTo(out)) {
            copy(part, out);
            part.delete();
        }
        Entry e = new Entry();
        e.pkg = pkg;
        e.version = version;
        e.file = out;
        e.size = out.length();
        e.savedAt = out.lastModified();
        return e;
    }

    /** Removes every copy kept for this app. The installed app is not touched. */
    public static boolean remove(Context c, String pkg) {
        return deleteAll(dir(c), pkg);
    }

    private static boolean deleteAll(File d, String pkg) {
        File[] files = d.listFiles();
        if (files == null) return false;
        boolean any = false;
        String prefix = pkg + "-";
        for (File f : files) {
            String n = f.getName();
            if (n.startsWith(prefix) && (n.endsWith(".apk") || n.endsWith(".part"))) {
                if (f.delete()) any = true;
            }
        }
        return any;
    }

    private static void copy(File from, File to) throws Exception {
        InputStream in = new FileInputStream(from);
        try {
            FileOutputStream out = new FileOutputStream(to);
            try {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.flush();
                out.getFD().sync();
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }

    private Saved() {}
}
