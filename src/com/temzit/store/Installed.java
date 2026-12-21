package com.temzit.store;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import java.security.MessageDigest;

/** What the phone has installed right now. */
public final class Installed {

    public static class Info {
        public String versionName = "";
        public int versionCode = 0;
        public String signature = "";
    }

    public static Info info(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            PackageInfo pi = pm.getPackageInfo(pkg, 0);
            Info i = new Info();
            i.versionName = pi.versionName == null ? String.valueOf(pi.versionCode) : pi.versionName;
            i.versionCode = (int) (Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode);
            i.signature = signatureOf(c, pkg);
            return i;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * False when the system may be hiding packages from this app: a package that exists but is
     * filtered out answers exactly like a package that is not installed, so a failed lookup is
     * not proof of absence until this is true.
     */
    public static boolean seesEveryPackage(Context c) {
        if (Build.VERSION.SDK_INT < 30) return true;
        try {
            return c.checkSelfPermission("android.permission.QUERY_ALL_PACKAGES")
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String signatureOf(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
            Signature[] sigs = Build.VERSION.SDK_INT >= 28
                    ? pi.signingInfo.getApkContentsSigners()
                    : pi.signatures;
            return sha256(sigs[0].toByteArray());
        } catch (Throwable t) {
            try {
                PackageInfo pi = c.getPackageManager().getPackageInfo(pkg, PackageManager.GET_SIGNATURES);
                return sha256(pi.signatures[0].toByteArray());
            } catch (Throwable t2) {
                return "";
            }
        }
    }

    /** The signature of an APK file that is not installed yet. */
    public static String signatureOfArchive(Context c, String path) {
        try {
            PackageManager pm = c.getPackageManager();
            PackageInfo pi = pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES);
            Signature[] sigs = Build.VERSION.SDK_INT >= 28
                    ? pi.signingInfo.getApkContentsSigners()
                    : pi.signatures;
            return sha256(sigs[0].toByteArray());
        } catch (Throwable t) {
            return "";
        }
    }

    public static PackageInfo archiveInfo(Context c, String path) {
        try {
            return c.getPackageManager().getPackageArchiveInfo(path, 0);
        } catch (Throwable t) {
            return null;
        }
    }

    public static String sha256(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private Installed() {}
}
