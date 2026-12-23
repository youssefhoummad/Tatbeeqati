package com.temzit.store;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.SocketTimeoutException;

/** Reads the newest published release of one app from GitHub. */
public final class Feed {

    public static class Release {
        public String tag = "";
        public String version = "";
        public String url = "";
        public String asset = "";
        public String notes = "";
        public long size = 0;
        public String published = "";

        /** The tag carries a bare number, i.e. the versionCode the phone compares against. */
        public boolean codeLike() { return isPlainInteger(version); }

        public int number() { return asInt(version); }
    }

    private static final String API = "https://api.github.com/repos/youssefhoummad/";
    /** GitHub wants a caller that names itself; the app's version number does not belong here. */
    static final String USER_AGENT = "Tatbeeqati (github.com/youssefhoummad/Tatbeeqati)";

    public static Release latest(Catalog.App app) throws Exception {
        return pick(get(API + app.repo + "/releases?per_page=5"));
    }

    /** The newest usable release out of a GitHub releases list body, or null when there is none. */
    public static Release pick(String body) throws Exception {
        JSONArray arr = new JSONArray(body);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject rel = arr.getJSONObject(i);
            if (rel.optBoolean("draft", false) || rel.optBoolean("prerelease", false)) continue;
            JSONArray assets = rel.optJSONArray("assets");
            if (assets == null) continue;
            JSONObject pick = null;
            for (int j = 0; j < assets.length(); j++) {
                JSONObject a = assets.getJSONObject(j);
                String name = a.optString("name", "");
                if (!name.toLowerCase().endsWith(".apk")) continue;
                if (name.contains("-source")) continue;
                if (name.contains("no-packs")) continue;
                if (a.optString("browser_download_url", "").isEmpty()) continue;
                pick = a;
                break;
            }
            if (pick == null) continue;
            Release r = new Release();
            r.tag = rel.optString("tag_name", "");
            r.version = normalize(r.tag);
            r.notes = rel.optString("body", "");
            r.published = rel.optString("published_at", "");
            r.asset = pick.optString("name", "");
            r.url = pick.optString("browser_download_url", "");
            r.size = pick.optLong("size", 0);
            return r;
        }
        return null;
    }

    static final class FetchError extends java.io.IOException {
        final String kind;
        final long retryAfter;
        FetchError(String kind, long retryAfter) {
            super(kind);
            this.kind = kind;
            this.retryAfter = retryAfter;
        }
    }

    /** What the last response said about the hour's budget; -1 until a header has been read. */
    public static volatile int limitRemaining = -1;
    public static volatile long limitReset = 0L;

    public static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(7000);
            c.setReadTimeout(10000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", USER_AGENT);
            c.setInstanceFollowRedirects(true);
            int code = c.getResponseCode();
            String left = c.getHeaderField("X-RateLimit-Remaining");
            String resetAt = c.getHeaderField("X-RateLimit-Reset");
            try { if (left != null) limitRemaining = Integer.parseInt(left.trim()); } catch (NumberFormatException ignored) { }
            try { if (resetAt != null) limitReset = Long.parseLong(resetAt.trim()) * 1000L; } catch (NumberFormatException ignored) { }
            String retry = c.getHeaderField("Retry-After");
            boolean exhausted = "0".equals(c.getHeaderField("X-RateLimit-Remaining"));
            boolean secondaryLimit = false;
            if (code == 403 && !exhausted && retry == null) {
                try (InputStream err = c.getErrorStream()) {
                    if (err != null) {
                        byte[] sample = new byte[4096];
                        int n = err.read(sample);
                        if (n > 0) secondaryLimit = new String(sample, 0, n, "UTF-8")
                                .toLowerCase(java.util.Locale.ROOT).contains("rate limit");
                    }
                }
            }
            if (code == 429 || (code == 403 && (exhausted || retry != null || secondaryLimit))) {
                long now = System.currentTimeMillis(), until = now + 60_000;
                try {
                    until = Math.max(until, now + Long.parseLong(retry) * 1000);
                } catch (NumberFormatException ignored) { }
                if (exhausted) {
                    try { until = Math.max(until, Long.parseLong(c.getHeaderField("X-RateLimit-Reset")) * 1000); }
                    catch (NumberFormatException ignored) { }
                }
                throw new FetchError("rate", until);
            }
            if (code == 408 || code == 504) throw new FetchError("timeout", 0);
            if (code >= 500) throw new FetchError("server", 0);
            if (code >= 400) throw new FetchError("http-" + code, 0);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), "UTF-8");
        } catch (SocketTimeoutException e) {
            throw new FetchError("timeout", 0);
        } finally {
            c.disconnect();
        }
    }

    /** "v2.22" -> "2.22"; "v80" -> "80". */
    public static String normalize(String tag) {
        String s = tag == null ? "" : tag.trim();
        int start = -1;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') { start = i; break; }
        }
        if (start < 0) return "";
        StringBuilder b = new StringBuilder();
        for (int i = start; i < s.length(); i++) {
            char ch = s.charAt(i);
            if ((ch >= '0' && ch <= '9') || ch == '.') b.append(ch);
            else break;
        }
        String out = b.toString();
        while (out.endsWith(".")) out = out.substring(0, out.length() - 1);
        if (out.indexOf('.') < 0) {
            int k = 0;
            while (k < out.length() - 1 && out.charAt(k) == '0') k++;
            out = out.substring(k);
        }
        return out;
    }

    /** Numeric comparison of dotted versions: 1 if a is newer than b. */
    /** True when the tag carries a bare number, which on these repos is the versionCode. */
    public static boolean isPlainInteger(String v) {
        if (v == null || v.isEmpty()) return false;
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    public static int asInt(String v) {
        try { return Integer.parseInt(v); } catch (Exception e) { return 0; }
    }

    /** Drops any non-numeric prefix, so "test-1.90" is measured as 1.90. */
    public static String numeric(String s) {
        if (s == null) return "";
        int i = 0;
        while (i < s.length() && (s.charAt(i) < '0' || s.charAt(i) > '9')) i++;
        return s.substring(i);
    }

    public static int compare(String a, String b) {
        String[] x = a == null ? new String[0] : a.split("\\.");
        String[] y = b == null ? new String[0] : b.split("\\.");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = i < x.length ? num(x[i]) : 0;
            int yi = i < y.length ? num(y[i]) : 0;
            if (xi != yi) return xi > yi ? 1 : -1;
        }
        return 0;
    }

    private static int num(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); } catch (Exception e) { return 0; }
    }

    private Feed() {}
}
