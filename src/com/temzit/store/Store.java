package com.temzit.store;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** The state the screens show: installed versions, newest releases, last check. */
public final class Store {

    public static class Item {
        public Catalog.App app;
        public boolean installed;
        /** The lookup failed and the system may be hiding packages, so absence is unproven. */
        public boolean installedUnreadable;
        public String installedName = "";
        public int installedCode = 0;
        public Feed.Release release;
        public boolean notNewer;
        public String error;
        public boolean checked;
        public long attempted, checkedAt, retryAfter;

        public boolean previouslyHadUpdate() {
            if (!installed || release == null || release.version.isEmpty() || notNewer) return false;
            return release.codeLike() ? release.number() > installedCode
                    : Feed.compare(release.version, Feed.numeric(installedName)) > 0;
        }

        public long nextRequest() {
            return Math.max(retryAfter, attempted == 0 ? 0 : attempted + MIN_REQUEST_INTERVAL);
        }

        public String waitText(Context c) {
            return "الفحص التالي بعد " + android.text.format.DateFormat.getTimeFormat(c)
                    .format(new java.util.Date(nextRequest())) + ".";
        }

        public boolean noRelease() { return checked && release == null && error == null; }

        public String problemText() {
            if ("rate".equals(error)) return "بلغ GitHub الحد المسموح للطلبات.";
            if ("timeout".equals(error)) return "انتهت مهلة الاتصال. أعد المحاولة.";
            if ("server".equals(error)) return "خادم GitHub غير متاح مؤقتًا. أعد المحاولة.";
            if (error != null && error.startsWith("http-")) return "تعذر الوصول إلى GitHub (" + error.substring(5) + ").";
            if ("network".equals(error)) return "تعذر الاتصال بـ GitHub. تحقق من اتصالك وأعد المحاولة.";
            return "تعذّر فحص الإصدار. أعد المحاولة.";
        }

        public boolean hasUpdate() {
            return error == null && previouslyHadUpdate();
        }
    }

    private static final long MIN_REQUEST_INTERVAL = 30 * 60_000L;
    private static final long FRESHNESS = 3 * 60 * 60_000L;
    /**
     * A repository with no release can get one at any moment, so "no release" is not held for
     * three hours like a real answer: it is looked at again on the next open after half an hour.
     */
    private static final long NO_RELEASE_FRESHNESS = 30 * 60_000L;
    private static final String PREFS = "store";
    private static final String KEY_APPS = "apps3";
    private static final String KEY_BACKOFF = "release-backoff";
    private static final String KEY_CHECKED = "checked";
    private static final String KEY_NOT_NEWER = "notNewer:";

    public static void markNotNewer(Context c, String pkg, String version) {
        prefs(c).edit().putString(KEY_NOT_NEWER + pkg, version == null ? "" : version).apply();
    }

    public static boolean isNotNewer(Context c, String pkg, String version) {
        return version != null && version.equals(prefs(c).getString(KEY_NOT_NEWER + pkg, ""));
    }

    public static long lastCheck(Context c) {
        return prefs(c).getLong(KEY_CHECKED, 0L);
    }

    /** Installed state plus whatever the last successful check saved. */
    public static List<Item> cached(Context c) {
        List<Item> out = new ArrayList<>();
        JSONObject saved = readSaved(c);
        for (Catalog.App app : Catalog.APPS) {
            Item it = new Item();
            it.app = app;
            Installed.Info info = Installed.info(c, app.pkg);
            if (info != null) {
                it.installed = true;
                it.installedName = info.versionName;
                it.installedCode = info.versionCode;
            } else {
                it.installedUnreadable = !Installed.seesEveryPackage(c);
            }
            JSONObject o = app.localOnly() ? null : saved.optJSONObject(app.pkg);
            if (!app.localOnly()) it.retryAfter = prefs(c).getLong(KEY_BACKOFF, 0);
            if (o != null) {
                Feed.Release r = new Feed.Release();
                r.tag = o.optString("tag");
                r.version = o.optString("version");
                r.url = o.optString("url");
                r.asset = o.optString("asset");
                r.size = o.optLong("size");
                r.notes = o.optString("notes");
                r.published = o.optString("published");
                if (!r.url.isEmpty()) { it.release = r; it.notNewer = isNotNewer(c, app.pkg, r.version); }
                it.checked = o.optBoolean("checked", it.release != null);
                it.attempted = o.optLong("attempted");
                it.checkedAt = o.optLong("checkedAt");
                String error = o.optString("error");
                it.error = error.isEmpty() ? null : error;
            }
            out.add(it);
        }
        return out;
    }

    /** Asks GitHub for every app, keeps what worked, saves the result. */
    public static List<Item> refresh(Context c) { return refresh(c, null, true); }
    public static List<Item> refresh(Context c, String onlyPackage) { return refresh(c, onlyPackage, true); }
    public static List<Item> refreshIfStale(Context c) { return refresh(c, null, false); }

    private static List<Item> refresh(Context c, String pkg, boolean manual) {
        return refresh(c, pkg, manual, new ReleaseLoader() {
            @Override public Feed.Release load(Catalog.App app) throws Exception { return Feed.latest(app); }
        });
    }

    interface ReleaseLoader { Feed.Release load(Catalog.App app) throws Exception; }

    static synchronized List<Item> refresh(Context c, String onlyPackage, boolean manual, final ReleaseLoader loader) {
        final Context ctx = c.getApplicationContext();
        List<Item> items = cached(ctx);
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Future<?>> jobs = new ArrayList<>();
        final java.util.concurrent.atomic.AtomicLong limit = new java.util.concurrent.atomic.AtomicLong(
                prefs(ctx).getLong(KEY_BACKOFF, 0));
        final long now = System.currentTimeMillis();
        boolean started = false;
        for (final Item it : items) {
            if (it.app.localOnly() || (onlyPackage != null && !onlyPackage.equals(it.app.pkg))) continue;
            if (it.attempted != 0 && now < it.attempted + MIN_REQUEST_INTERVAL) continue;
            long fresh = (it.checked && it.release == null && it.error == null) ? NO_RELEASE_FRESHNESS : FRESHNESS;
            if (!manual && it.error == null && it.checkedAt != 0 && now < it.checkedAt + fresh) continue;
            started = true;
            jobs.add(pool.submit(new Callable<Void>() {
                @Override public Void call() {
                    scan(ctx, it, loader, limit);
                    return null;
                }
            }));
        }
        for (Future<?> f : jobs) {
            try { f.get(); } catch (Exception ignored) { }
        }
        pool.shutdown();
        save(ctx, items);
        SharedPreferences.Editor result = prefs(ctx).edit().putLong(KEY_BACKOFF, limit.get());
        if (onlyPackage == null && started && now >= limit.get()) result.putLong(KEY_CHECKED, now);
        result.apply();
        for (Item it : items) if (!it.app.localOnly()) it.retryAfter = limit.get();
        return items;
    }

    private static void scan(Context c, Item it, ReleaseLoader loader, java.util.concurrent.atomic.AtomicLong limit) {
        long now = System.currentTimeMillis();
        if (now < limit.get()) {
            if (!it.checked) it.error = "rate";
            return;
        }
        it.attempted = now;
        try {
            Feed.Release r = loader.load(it.app);
            it.release = r;
            it.notNewer = r != null && isNotNewer(c, it.app.pkg, r.version);
            it.checked = true;
            it.checkedAt = now;
            it.error = null;
        } catch (Feed.FetchError e) {
            it.error = e.kind;
            if ("rate".equals(e.kind)) {
                long before;
                do { before = limit.get(); }
                while (e.retryAfter > before && !limit.compareAndSet(before, e.retryAfter));
            }
        } catch (java.io.IOException e) {
            it.error = "network";
        } catch (Exception e) {
            it.error = "parse";
        }
    }

    private static void save(Context c, List<Item> items) {
        JSONObject root = new JSONObject();
        for (Item it : items) {
            if (it.app.localOnly() || (!it.checked && it.error == null)) continue;
            try {
                JSONObject o = new JSONObject();
                o.put("checked", it.checked);
                o.put("attempted", it.attempted);
                o.put("checkedAt", it.checkedAt);
                if (it.error != null) o.put("error", it.error);
                if (it.release != null) {
                o.put("tag", it.release.tag);
                o.put("version", it.release.version);
                o.put("url", it.release.url);
                o.put("asset", it.release.asset);
                o.put("size", it.release.size);
                o.put("notes", it.release.notes);
                o.put("published", it.release.published);
                }
                root.put(it.app.pkg, o);
            } catch (Exception ignored) { }
        }
        prefs(c).edit().putString(KEY_APPS, root.toString()).apply();
    }

    private static JSONObject readSaved(Context c) {
        try {
            return new JSONObject(prefs(c).getString(KEY_APPS, "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private Store() {}
}
