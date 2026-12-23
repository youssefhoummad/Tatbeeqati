package com.temzit.store;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.List;

/** One app: what is installed, what is published, and the update button. */
public class DetailActivity extends Activity {

    private Store.Item item;
    private boolean retrying;
    /** The copy of this app's APK kept on the phone, if any. */
    private Saved.Entry saved;
    private boolean saving;
    private int savePercent;
    private String saveError;
    private boolean installing;
    /** He pressed install before Android had been told this app may install packages. */
    private boolean needsPermission;
    private Updater.InstallStatus listener;
    private UpdateActivity.Bar saveBar;
    private android.widget.TextView saveLabel;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.use(this);
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        Ui.paintSystemBars(this);
        String pkg = getIntent().getStringExtra("pkg");
        for (Store.Item it : Store.cached(this)) {
            if (it.app.pkg.equals(pkg)) item = it;
        }
        if (item == null) { finish(); return; }
        // onResume builds the page: doing it here too built every view twice on every open.
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.use(this);
        Ui.paintSystemBars(this);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.BG));
        if (item == null) return;
        for (Store.Item it : Store.cached(this)) {
            if (it.app.pkg.equals(item.app.pkg)) item = it;
        }
        build();
    }

    private FrameLayout.LayoutParams center() {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.gravity = Gravity.CENTER;
        return p;
    }

    private void build() {
        saved = Saved.find(this, item.app.pkg);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout column = Ui.v(this);
        column.setPadding(0, Ui.statusBarHeight(this), 0, 0);
        root.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout head = Ui.h(this);
        head.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        TextView title = Ui.text(this, item.app.name, 20, Ui.INK, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout back = new FrameLayout(this);
        back.setBackground(Ui.ripple(this, Ui.shape(Ui.SURFACE, 13, this)));
        back.setElevation(Ui.dp(this, 1.5f));
        back.addView(new Glyph(this, "back", Ui.PRIMARY, Ui.dp(this, 20)), center());
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        head.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        column.addView(head);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.v(this);
        content.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), Ui.dp(this, 42));
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout hero = Ui.v(this);
        hero.setGravity(Gravity.CENTER);
        hero.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 16));
        FrameLayout tile = new FrameLayout(this);
        android.graphics.drawable.Drawable real = rowIcon(item);
        if (real != null) {
            tile.setBackgroundColor(Color.TRANSPARENT);
            tile.setClipChildren(true);
            tile.addView(Ui.iconView(this, real),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            Ui.clipRounded(tile, 30, this);
        } else {
            tile.setBackground(Ui.shape(Ui.tile(item.app.bg, item.app.fg), 30, this));
            tile.addView(new Glyph(this, item.app.glyph, Ui.tileFg(item.app.fg), Ui.dp(this, 52)), center());
        }
        hero.addView(tile, new LinearLayout.LayoutParams(Ui.dp(this, 100), Ui.dp(this, 100)));
        TextView pkgView = Ui.text(this, item.app.pkg, 12f, Ui.SUB, false);
        pkgView.setTextDirection(View.TEXT_DIRECTION_LTR);
        pkgView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams pp = Ui.matchWrap();
        pp.topMargin = Ui.dp(this, 10);
        pp.gravity = Gravity.CENTER_HORIZONTAL;
        hero.addView(pkgView, pp);
        TextView desc = Ui.text(this, item.app.desc, 12.5f, Ui.SUB, false);
        desc.setGravity(Gravity.CENTER);
        desc.setMaxLines(2);
        LinearLayout.LayoutParams dp2 = Ui.matchWrap();
        dp2.topMargin = Ui.dp(this, 6);
        dp2.gravity = Gravity.CENTER_HORIZONTAL;
        hero.addView(desc, dp2);
        content.addView(hero);
        content.addView(descCard(), cardParams(10));

        content.addView(infoCard(), cardParams(10));
        String whatsNew = whatsNewText();
        if (!whatsNew.isEmpty()) {
            content.addView(notesCard(whatsNew), cardParams(10));
        }

        // When there is nothing to install the open-app button says everything; no disabled
        // "already current" button and no second copy of the same version number.
        boolean actionable = item.error == null && (item.hasUpdate() || (!item.installed && item.release != null));
        if (actionable) {
            TextView action = Ui.button(this, primaryLabel(), primaryBg(), primaryFg(), true);
            content.addView(action, cardParams(7));
            action.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(DetailActivity.this, UpdateActivity.class)
                            .putExtra(UpdateActivity.EXTRA_PKG, item.app.pkg));
                }
            });
        }

        if (item.installed && !item.app.localOnly()) {
            TextView open = Ui.button(this, "فتح التطبيق", Ui.PRIMARY_TINT, Ui.PRIMARY, true);
            content.addView(open, cardParams(10));
            open.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = getPackageManager().getLaunchIntentForPackage(item.app.pkg);
                    if (i != null) startActivity(i);
                }
            });
        }

        if (!item.app.localOnly()) {
            // Always there: he checks this app himself instead of waiting for a scan, and the
            // answer he gets is a live one, not what the store remembered.
            TextView check = Ui.button(this, retrying ? "جارٍ البحث…" : "البحث عن التحديثات", Ui.PRIMARY_TINT, Ui.PRIMARY, true);
            check.setEnabled(!retrying);
            check.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { checkNow(); }
            });
            content.addView(check, cardParams(10));
            TextView note = Ui.text(this, noteText(), 11.5f, Ui.SUB, false);
            note.setGravity(Gravity.CENTER);
            note.setLineSpacing(Ui.dp(this, 3), 1f);
            LinearLayout.LayoutParams np = Ui.matchWrap();
            np.topMargin = Ui.dp(this, 10);
            content.addView(note, np);

            addSavedSection(content);

            TextView source = Ui.text(this, "github.com/youssefhoummad/" + item.app.repo, 11.5f, Ui.PRIMARY, false);
            source.setTextDirection(View.TEXT_DIRECTION_LTR);
            source.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams srcp = Ui.matchWrap();
            srcp.topMargin = Ui.dp(this, 6);
            content.addView(source, srcp);
            source.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/youssefhoummad/" + item.app.repo + "/releases")));
                }
            });
        }

        setContentView(root);
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        getWindow().getDecorView().setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
    }

    /** One live request for this app only, past every cache and interval the scan uses. */
    private void checkNow() {
        if (retrying) return;
        retrying = true;
        build();
        final String pkg = item.app.pkg;
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Store.Item> results = Store.checkNow(getApplicationContext(), pkg);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        retrying = false;
                        if (isFinishing() || isDestroyed()) return;
                        for (Store.Item candidate : results) if (pkg.equals(candidate.app.pkg)) item = candidate;
                        build();
                    }
                });
            }
        }).start();
    }

    protected android.graphics.drawable.Drawable rowIcon(Store.Item it) {
        if (!it.installed) return null;
        try {
            android.content.pm.ApplicationInfo ai = getPackageManager().getApplicationInfo(it.app.pkg, 0);
            if (ai == null || ai.icon == 0) return null;
            return getPackageManager().getApplicationIcon(it.app.pkg);
        } catch (Exception e) {
            return null;
        }
    }

    private String primaryLabel() {
        if (item.hasUpdate()) return "تحديث إلى " + item.release.version;
        if (item.release == null && item.installed) return "لا يوجد إصدار منشور بعد";
        if (!item.installed && item.release != null) return "تثبيت " + item.release.version;
        return "محدّث إلى " + item.installedName;
    }

    private int primaryBg() {
        if (item.hasUpdate() || (!item.installed && item.release != null)) return Ui.PRIMARY;
        return Ui.CHIP;
    }

    private int primaryFg() {
        if (item.hasUpdate() || (!item.installed && item.release != null)) return Color.WHITE;
        return Ui.SUB;
    }

    private String noteText() {
        String age = "";
        if (item.error == null && item.checkedAt > 0
                && System.currentTimeMillis() - item.checkedAt > Store.interval()) {
            age = " آخر فحص قبل " + Fmt.agoShort(item.checkedAt) + ".";
        }
        if (item.hasUpdate()) return "يتوفر إصدار أحدث: " + item.release.version
                + ". التحديث يحافظ على بياناتك لأنه يحمل التوقيع نفسه." + age;
        if (item.error != null) return item.problemText()
                + (item.release != null ? " آخر إصدار معروف: " + item.release.version + "." : "")
                + (item.nextRequest() > System.currentTimeMillis() ? " " + item.waitText(this) : "");
        if (!item.checked) return "لم يُفحص مصدر التطبيق بعد.";
        if (item.noRelease()) return "لا يوجد إصدار منشور بعد يتضمن ملف APK لهذا التطبيق." + age;
        if (!item.installed) return "يتوفر إصدار للتثبيت." + age;
        return "أنت على أحدث نسخة" + (item.release != null ? " (" + item.release.version + ")" : "") + "." + age;
    }

    private LinearLayout.LayoutParams cardParams(int bottomDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = Ui.dp(this, bottomDp);
        return p;
    }

    /** The fuller نبذة: what the app does and what it actually has, in plain words. */
    private View descCard() {
        LinearLayout card = Ui.card(this, 15, Ui.SURFACE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        TextView t = Ui.text(this, item.app.descLong, 13f, Ui.BODY, false);
        t.setLineSpacing(Ui.dp(this, 5), 1f);
        card.addView(t);
        return card;
    }

    private View infoCard() {
        LinearLayout card = Ui.card(this, 15, Ui.SURFACE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        addInfo(card, item.hasUpdate() ? "المثبت" : "الإصدار",
                item.installed ? item.installedName
                        : (item.installedUnreadable ? "تعذّر القراءة" : "غير مثبت"), Ui.INK, false);
        // The name he reads and the code the phone actually compares, side by side.
        if (item.installed) addInfo(card, "رمز الإصدار", String.valueOf(item.installedCode), Ui.INK, false);
        if (item.hasUpdate()) {
            addInfo(card, "الأحدث", item.release.version, Ui.PRIMARY, true);
        }
        if (item.release != null) {
            if (item.release.size > 0) addInfo(card, "الحجم", Fmt.bytes(item.release.size), Ui.INK, false);
            String d = Fmt.date(item.release.published);
            if (!d.isEmpty()) addInfo(card, "تاريخ النشر", d, Ui.INK, false);
        }
        return card;
    }

    private void addInfo(LinearLayout card, String label, String value, int color, boolean bold) {
        if (card.getChildCount() > 1) {
            View line = new View(this);
            line.setBackgroundColor(Ui.LINE);
            card.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.5f))));
        }
        LinearLayout row = Ui.h(this);
        row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        row.addView(Ui.text(this, label, 12.5f, Ui.MUTED, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.text(this, value, 12.5f, color, bold));
        card.addView(row, Ui.matchWrap());
    }

    /** Curated for him, never the release body. An unknown version shows nothing. */
    private String whatsNewText() {
        if (item.release == null) return "";
        return Changelog.forRelease(item.app.pkg, item.release.version);
    }

    private View notesCard(String text) {
        LinearLayout card = Ui.card(this, 15, Ui.SURFACE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 16));
        card.addView(Ui.text(this, "ما الجديد", 14f, Ui.INK, true));
        TextView body = Ui.text(this, text, 12.5f, Ui.BODY, false);
        body.setLineSpacing(Ui.dp(this, 4), 1f);
        LinearLayout.LayoutParams p = Ui.matchWrap();
        p.topMargin = Ui.dp(this, 8);
        card.addView(body, p);
        return card;
    }

    /** The copy kept on the phone: its state, and what he can do with it. */
    private void addSavedSection(LinearLayout content) {
        boolean kept = saved != null && saved.present();
        String newer = newerRelease();

        LinearLayout card = Ui.card(this, 15, Ui.SURFACE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        LinearLayout top = Ui.h(this);
        top.addView(Ui.text(this, "نسخة محفوظة على الهاتف", 14f, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (kept) top.addView(Ui.pill(this, "محفوظة", Ui.OK_TINT, Ui.OK));
        card.addView(top);

        if (saving) {
            saveLabel = Ui.text(this, "جارٍ الحفظ… " + savePercent + "%", 12.5f, Ui.SUB, false);
            LinearLayout.LayoutParams lp = Ui.matchWrap();
            lp.topMargin = Ui.dp(this, 10);
            card.addView(saveLabel, lp);
            saveBar = new UpdateActivity.Bar(this);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(2, Ui.dp(this, 5)));
            bp.topMargin = Ui.dp(this, 10);
            card.addView(saveBar, bp);
            saveBar.setProgress(savePercent / 100f);
        } else if (kept) {
            addInfo(card, "الإصدار", saved.version, Ui.INK, true);
            addInfo(card, "الحجم", Fmt.bytes(saved.size), Ui.INK, false);
            addInfo(card, "تاريخ الحفظ", Fmt.dateOf(saved.savedAt), Ui.INK, false);
            if (newer != null) {
                TextView warn = Ui.text(this, "محفوظة " + saved.version + "، الأحدث " + newer, 12.5f, Ui.WARN, false);
                LinearLayout.LayoutParams wp = Ui.matchWrap();
                wp.topMargin = Ui.dp(this, 10);
                card.addView(warn, wp);
            }
        } else {
            TextView t = Ui.text(this, item.release == null
                            ? "لا يوجد إصدار منشور بعد، فلا شيء يُحفظ."
                            : "يحفظ ملف التثبيت على الهاتف، فتُثبّت التطبيق بلا إنترنت.",
                    12.5f, Ui.BODY, false);
            t.setLineSpacing(Ui.dp(this, 4), 1f);
            LinearLayout.LayoutParams tp = Ui.matchWrap();
            tp.topMargin = Ui.dp(this, 8);
            card.addView(t, tp);
        }
        if (saveError != null) {
            TextView err = Ui.text(this, saveError, 12f, Ui.DANGER, false);
            err.setLineSpacing(Ui.dp(this, 3), 1f);
            LinearLayout.LayoutParams ep = Ui.matchWrap();
            ep.topMargin = Ui.dp(this, 10);
            card.addView(err, ep);
        }
        LinearLayout.LayoutParams cp = cardParams(10);
        cp.topMargin = Ui.dp(this, 12);
        content.addView(card, cp);

        if (needsPermission) {
            TextView ask = Ui.text(this, "اسمح بتثبيت التطبيقات من تطبيقاتي مرة واحدة من الإعدادات.", 12f, Ui.WARN, false);
            LinearLayout.LayoutParams ap = Ui.matchWrap();
            ap.topMargin = Ui.dp(this, 2);
            content.addView(ask, ap);
            TextView go = Ui.button(this, "فتح الإعدادات", Ui.PRIMARY_TINT, Ui.PRIMARY, true);
            LinearLayout.LayoutParams gp = cardParams(8);
            gp.topMargin = Ui.dp(this, 8);
            content.addView(go, gp);
            go.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + getPackageName())));
                }
            });
        }

        if (saving) return;

        if (kept) {
            TextView install = Ui.button(this, installing ? "جارٍ التثبيت…" : "تنصيب النسخة المحفوظة",
                    Ui.PRIMARY_TINT, Ui.PRIMARY, true);
            install.setEnabled(!installing);
            content.addView(install, cardParams(8));
            install.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { installSaved(); }
            });
            if (newer != null) {
                TextView again = Ui.button(this, "حفظ الأحدث (" + newer + ")", Ui.PRIMARY_TINT, Ui.PRIMARY, true);
                content.addView(again, cardParams(8));
                again.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { saveCopy(); }
                });
            }
            TextView del = Ui.button(this, "حذف النسخة المحفوظة", Ui.DANGER_TINT, Ui.DANGER, true);
            content.addView(del);
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { deleteSaved(); }
            });
        } else if (item.release != null) {
            TextView save = Ui.button(this, "حفظ نسخة للتنصيب بلا إنترنت", Ui.PRIMARY_TINT, Ui.PRIMARY, true);
            content.addView(save);
            save.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { saveCopy(); }
            });
        }
    }

    /** The newest published version, when it is newer than the copy kept here. */
    private String newerRelease() {
        if (saved == null || !saved.present() || item.release == null) return null;
        if (item.release.version.isEmpty()) return null;
        return Feed.compare(item.release.version, saved.version) > 0 ? item.release.version : null;
    }

    /** Downloads this app's published APK and keeps it on the phone. */
    private void saveCopy() {
        if (saving || item.release == null) return;
        final Feed.Release rel = item.release;
        final String pkg = item.app.pkg;
        saving = true;
        savePercent = 0;
        saveError = null;
        build();
        final android.content.Context ctx = getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    File apk = Updater.download(ctx, rel, new Updater.Progress() {
                        @Override public void onProgress(final int percent, long done, long total) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    if (!saving) return;
                                    savePercent = percent;
                                    if (saveBar != null) saveBar.setProgress(percent / 100f);
                                    if (saveLabel != null) saveLabel.setText("جارٍ الحفظ… " + percent + "%");
                                }
                            });
                        }
                    });
                    Installed.Info inst = Installed.info(ctx, pkg);
                    String problem = Updater.check(ctx, apk, item.app, inst);
                    // The copy may be the version he already has: only the file itself must be sound.
                    if (problem != null && !problem.contains("أحدث")) throw new Exception(problem);
                    Saved.Entry kept = Saved.keep(ctx, pkg, apk, rel.version);
                    apk.delete();
                    saved = kept;
                    saving = false;
                    runOnUiThread(new Runnable() {
                        @Override public void run() { if (!isFinishing() && !isDestroyed()) build(); }
                    });
                } catch (Exception e) {
                    saving = false;
                    saveError = saveProblem(String.valueOf(e.getMessage()));
                    runOnUiThread(new Runnable() {
                        @Override public void run() { if (!isFinishing() && !isDestroyed()) build(); }
                    });
                }
            }
        }).start();
    }

    private String saveProblem(String message) {
        if (message == null) return "تعذّر حفظ النسخة. تحقق من الاتصال وأعد المحاولة.";
        if (message.startsWith("incomplete") || message.startsWith("size")) return "نزل الملف ناقصا. أعد المحاولة على شبكة مستقرة.";
        if (message.contains("التوقيع")) return "الملف المنشور موقّع بمفتاح مختلف، فلن يُثبّت فوق نسختك.";
        if (message.contains("الملف غير صالح")) return "الملف المنشور غير صالح.";
        if (message.contains("لا يخص")) return "الملف المنشور لا يخص هذا التطبيق.";
        return "تعذّر حفظ النسخة. تحقق من الاتصال وأعد المحاولة.";
    }

    /** Installs the copy kept here, with no network at all. */
    private void installSaved() {
        if (installing) return;
        if (saved == null || !saved.present()) return;
        if (!Updater.canInstall(this)) {
            needsPermission = true;
            build();
            return;
        }
        needsPermission = false;
        try {
            listener = new Updater.InstallStatus() {
                @Override public void onStatus(final int status, final String message) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { onSavedStatus(status, message); }
                    });
                }
            };
            Updater.startInstall(this, saved.file, item.app.pkg, listener);
            installing = true;
            build();
        } catch (Exception e) {
            installing = false;
            saveError = "تعذّر بدء التثبيت.";
            build();
        }
    }

    private void onSavedStatus(int status, String message) {
        if (status == android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION) return;
        installing = false;
        if (status == android.content.pm.PackageInstaller.STATUS_SUCCESS) {
            android.widget.Toast.makeText(this, "تم التثبيت من النسخة المحفوظة.", android.widget.Toast.LENGTH_LONG).show();
        } else if (status != android.content.pm.PackageInstaller.STATUS_FAILURE_ABORTED) {
            android.widget.Toast.makeText(this,
                    message == null || message.isEmpty() ? "لم يكتمل التثبيت." : "لم يكتمل التثبيت: " + message,
                    android.widget.Toast.LENGTH_LONG).show();
        }
        if (!isFinishing() && !isDestroyed()) build();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Updater.forget(listener);
        listener = null;
    }

    private void deleteSaved() {
        Saved.remove(getApplicationContext(), item.app.pkg);
        saved = null;
        saveError = null;
        needsPermission = false;
        build();
    }
}
