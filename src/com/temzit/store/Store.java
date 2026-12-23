package com.temzit.store;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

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
            if ("rate".equals(error)) return "تجاوزنا حد غيتهاب مؤقتا.";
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

    /** He asked for ten minutes between one check and the next: per app and for the whole scan. */
    static final long INTERVAL = 10 * 60_000L;
    private static final long MIN_REQUEST_INTERVAL = INTERVAL;
    private static final long FRESHNESS = INTERVAL;
    private static final long NO_RELEASE_FRESHNESS = INTERVAL;
    /**
     * GitHub answers an unauthenticated caller 60 times an hour. Seventeen apps every ten minutes
     * would be 102, so the hour's budget is spread over the window instead of being spent at once.
     */
    private static final int RESERVE = 5;
    private static final int UNKNOWN_REMAINING = 60;
    private static final String KEY_RL_REMAINING = "rl-remaining";
    private static final String KEY_RL_RESET = "rl-reset";
    /** A short gap between two requests of the same scan, so a scan is not a burst. */
    static long spacingMs = 1200L;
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

    /** How long an answer stays fresh: the interval he set. */
    public static long interval() { return INTERVAL; }

    static int remaining(Context c) { return prefs(c).getInt(KEY_RL_REMAINING, -1); }

    static long reset(Context c) { return prefs(c).getLong(KEY_RL_RESET, 0L); }

    /** When the hour's budget is spent, no request goes out before this moment. */
    public static long limitUntil(Context c) {
        int left = remaining(c);
        long reset = reset(c);
        if (left >= 0 && left <= RESERVE && reset > System.currentTimeMillis()) return reset;
        return 0L;
    }

    /**
     * How many requests this scan may spend: what is left of the hour's budget, shared out over the
     * ten minutes until the next scan would be due, so the budget lasts the whole hour.
     */
    static int budgetFor(Context c) {
        long now = System.currentTimeMillis();
        int left = remaining(c);
        long reset = reset(c);
        if (left < 0 || reset <= now) { left = UNKNOWN_REMAINING; reset = now + 60 * 60_000L; }
        int usable = left - RESERVE;
        if (usable <= 0) return 0;
        long window = Math.max(reset - now, 60_000L);
        int share = (int) Math.round((double) usable * INTERVAL / window);
        if (share < 1) share = 1;
        return Math.min(share, Catalog.APPS.length);
    }

    /** One request leaves: keep the local count in step, even before a header has been read. */
    private static void spendOne(Context c) {
        int left = prefs(c).getInt(KEY_RL_REMAINING, -1);
        if (left > 0) prefs(c).edit().putInt(KEY_RL_REMAINING, left - 1).apply();
    }

    /** The response headers are the truth about what is left of the hour. */
    private static void rememberLimit(Context c) {
        int left = Feed.limitRemaining;
        if (left < 0) return;
        prefs(c).edit().putInt(KEY_RL_REMAINING, left).putLong(KEY_RL_RESET, Feed.limitReset).apply();
    }

    private static final String KEY_THEME = "theme";

    /** "light", "dark" or "auto" (the system's own day/night). */
    public static String theme(Context c) {
        String v = prefs(c).getString(KEY_THEME, "auto");
        return "light".equals(v) || "dark".equals(v) ? v : "auto";
    }

    public static void setTheme(Context c, String mode) {
        prefs(c).edit().putString(KEY_THEME, mode).apply();
    }

    private static final String KEY_CHECK_ON_OPEN = "check-on-open";
    private static final String KEY_SCAN_REQUESTED = "scan-requested";

    /** «فحص الآن» in الإعدادات closes that page; the list runs the scan when it comes back. */
    public static void requestScan(Context c) {
        prefs(c).edit().putBoolean(KEY_SCAN_REQUESTED, true).apply();
    }

    /** True once per request: the flag is cleared as it is read. */
    public static boolean consumeScanRequest(Context c) {
        if (!prefs(c).getBoolean(KEY_SCAN_REQUESTED, false)) return false;
        prefs(c).edit().putBoolean(KEY_SCAN_REQUESTED, false).apply();
        return true;
    }

    /** Whether opening the store asks GitHub for the newest release of every app. */
    public static boolean checkOnOpen(Context c) {
        return prefs(c).getBoolean(KEY_CHECK_ON_OPEN, true);
    }

    public static void setCheckOnOpen(Context c, boolean on) {
        prefs(c).edit().putBoolean(KEY_CHECK_ON_OPEN, on).apply();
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

    /**
     * One app, asked now, whatever the store remembers: no freshness window, no per-app interval,
     * no hourly budget held back. This is what «البحث عن التحديثات» on the app page runs, so a
     * release published a minute ago is visible without waiting for the next scan and without a
     * cache in the way. One request, and GitHub's own answer if it refuses.
     */
    public static List<Item> checkNow(Context c, String pkg) {
        return refresh(c, pkg, true, true, new ReleaseLoader() {
            @Override public Feed.Release load(Catalog.App app) throws Exception { return Feed.latest(app); }
        });
    }

    private static List<Item> refresh(Context c, String pkg, boolean manual) {
        return refresh(c, pkg, manual, false, new ReleaseLoader() {
            @Override public Feed.Release load(Catalog.App app) throws Exception { return Feed.latest(app); }
        });
    }

    interface ReleaseLoader { Feed.Release load(Catalog.App app) throws Exception; }

    static synchronized List<Item> refresh(Context c, String onlyPackage, boolean manual, final ReleaseLoader loader) {
        return refresh(c, onlyPackage, manual, false, loader);
    }

    static synchronized List<Item> refresh(Context c, String onlyPackage, boolean manual, boolean forced,
                                           final ReleaseLoader loader) {
        final Context ctx = c.getApplicationContext();
        List<Item> items = cached(ctx);
        final long now = System.currentTimeMillis();
        final java.util.concurrent.atomic.AtomicLong limit = new java.util.concurrent.atomic.AtomicLong(
                prefs(ctx).getLong(KEY_BACKOFF, 0L));
        long blockedUntil = Math.max(limit.get(), limitUntil(ctx));
        // A forced single-app check spends its one request even when the hour's budget is gone:
        // he pressed the button, so GitHub answers him, including with a rate limit of its own.
        int budget = forced ? 1 : (blockedUntil > now ? 0 : budgetFor(ctx));

        List<Item> queue = new ArrayList<>();
        for (Item it : items) {
            if (it.app.localOnly() || (onlyPackage != null && !onlyPackage.equals(it.app.pkg))) continue;
            if (!forced && it.attempted != 0 && now < it.attempted + MIN_REQUEST_INTERVAL) continue;
            long fresh = (it.checked && it.release == null && it.error == null) ? NO_RELEASE_FRESHNESS : FRESHNESS;
            if (!manual && !forced && it.error == null && it.checkedAt != 0 && now < it.checkedAt + fresh) continue;
            queue.add(it);
        }
        // The oldest answer goes first, so a short budget never starves the same app twice.
        java.util.Collections.sort(queue, new java.util.Comparator<Item>() {
            @Override public int compare(Item a, Item b) { return Long.compare(a.checkedAt, b.checkedAt); }
        });

        boolean started = false;
        int spent = 0;
        for (Item it : queue) {
            if (spent >= budget) break;
            if (spent > 0 && spacingMs > 0) {
                try { Thread.sleep(spacingMs); } catch (InterruptedException ignored) { }
            }
            scan(ctx, it, loader, limit, forced);
            spent++;
            started = true;
            if (limit.get() > now) break;
        }
        // Out of budget: the apps that never had an answer say so in words, the rest keep theirs.
        if (budget == 0) {
            for (Item it : queue) if (!it.checked && it.error == null) it.error = "rate";
        }
        save(ctx, items);
        long backoff = Math.max(limit.get(), limitUntil(ctx));
        SharedPreferences.Editor result = prefs(ctx).edit().putLong(KEY_BACKOFF, backoff);
        if (onlyPackage == null && started && now >= backoff) result.putLong(KEY_CHECKED, now);
        result.apply();
        for (Item it : items) if (!it.app.localOnly()) it.retryAfter = backoff;
        return items;
    }

    private static void scan(Context c, Item it, ReleaseLoader loader, java.util.concurrent.atomic.AtomicLong limit,
                             boolean forced) {
        long now = System.currentTimeMillis();
        // A stored backoff is the store's own bookkeeping, not GitHub's answer to this request.
        if (!forced && now < limit.get()) {
            if (!it.checked) it.error = "rate";
            return;
        }
        it.attempted = now;
        spendOne(c);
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
        } finally {
            rememberLimit(c);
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
