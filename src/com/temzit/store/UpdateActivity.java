package com.temzit.store;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.content.pm.PackageInstaller;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Downloads the queued updates one after another and shows what happened. */
public class UpdateActivity extends Activity {

    private static final int STEP_DONE = 0, STEP_ACTIVE = 1, STEP_WAIT = 2;

    /** One package to install or update; without it, every app that has an update. */
    public static final String EXTRA_PKG = "pkg";

    private final List<Store.Item> queue = new ArrayList<>();
    private Store.Item current;
    private int done = 0;
    private int total = 0;
    private int step = 0;
    private float progress = 0f;
    private long bytesDone = 0, bytesTotal = 0;
    private String failure = null;
    private String failureHint = null;
    private boolean finished = false;
    private boolean cancelled = false;
    /** Set between handing the file to the installer and hearing back from it. */
    private boolean waitingForInstaller = false;
    /** Where Android's answer is routed while this screen is open. */
    private Updater.InstallStatus listener;
    /** Downloaded and verified, kept so a permission round trip does not download it again. */
    private File readyApk;
    /** We sent him to the allow-installs setting and are waiting for him to come back. */
    private boolean pendingPermission = false;
    private Store.Item pending;
    private LinearLayout body;
    private TextView subtitle;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.use(this);
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        Ui.paintSystemBars(this);
        String only = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_PKG);
        for (Store.Item it : Store.cached(this)) {
            if (only != null) {
                if (it.app.pkg.equals(only) && it.release != null) queue.add(it);
            } else if (it.hasUpdate()) {
                queue.add(it);
            }
        }
        total = queue.size();
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout column = Ui.v(this);
        column.setPadding(0, Ui.statusBarHeight(this), 0, 0);
        root.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout head = Ui.v(this);
        head.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 10));
        head.addView(Ui.text(this, "التحديثات", 26, Ui.INK, true));
        subtitle = Ui.text(this, "…", 12.5f, Ui.MUTED, false);
        LinearLayout.LayoutParams sp = Ui.matchWrap();
        sp.topMargin = Ui.dp(this, 5);
        head.addView(subtitle, sp);
        column.addView(head);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        body = Ui.v(this);
        body.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 30));
        scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        getWindow().getDecorView().setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);

        if (total == 0) {
            finished = true;
            renderNothing();
            return;
        }
        if (!Updater.canInstall(this)) {
            renderPermission();
            return;
        }
        startNext();
    }

    @Override
    public void onBackPressed() {
        cancelled = true;
        super.onBackPressed();
    }

    private FrameLayout.LayoutParams center() {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.gravity = Gravity.CENTER;
        return p;
    }

    private LinearLayout.LayoutParams cardParams(int bottomDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = Ui.dp(this, bottomDp);
        return p;
    }

    private void startNext() {
        if (cancelled) return;
        if (queue.isEmpty()) {
            finished = true;
            if (done > 0) renderSuccess(); else renderNothing();
            return;
        }
        current = queue.remove(0);
        step = 0;
        progress = 0;
        bytesDone = 0;
        bytesTotal = current.release.size;
        failure = null;
        failureHint = null;
        renderRunning();
        download();
    }

    private void download() {
        final Store.Item it = current;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    File apk = Updater.download(UpdateActivity.this, it.release, new Updater.Progress() {
                        @Override public void onProgress(final int percent, final long d, final long t) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    if (cancelled) return;
                                    progress = percent / 100f;
                                    bytesDone = d;
                                    bytesTotal = t > 0 ? t : bytesTotal;
                                    renderRunning();
                                }
                            });
                        }
                    });
                    if (cancelled) return;
                    step = 1;
                    runOnUiThread(new Runnable() { @Override public void run() { renderRunning(); } });
                    Installed.Info inst = Installed.info(UpdateActivity.this, it.app.pkg);
                    String problem = Updater.check(UpdateActivity.this, apk, it.app, inst);
                    if (problem != null) {
                        if (problem.contains("أحدث")) {
                            Store.markNotNewer(UpdateActivity.this, it.app.pkg, it.release.version);
                            current = it;
                            finished = true;
                            runOnUiThread(new Runnable() { @Override public void run() { renderAlreadyCurrent(); } });
                            return;
                        }
                        fail(problem, hintFor(problem));
                        return;
                    }
                    step = 2;
                    readyApk = apk;
                    runOnUiThread(new Runnable() {
                        @Override public void run() { handToInstaller(it); }
                    });
                } catch (Exception e) {
                    String msg = String.valueOf(e.getMessage());
                    if (msg.startsWith("incomplete") || msg.startsWith("size")) {
                        fail("نزل الملف ناقصا", "انقطع الاتصال أثناء التنزيل. جرّب على شبكة مستقرة.");
                    } else {
                        fail("تعذّر تنزيل الملف", "تحقق من الشبكة أو من وجود الملف في الإصدار المنشور.");
                    }
                }
            }
        }).start();
    }

    private String hintFor(String problem) {
        if (problem.contains("التوقيع")) return "الملف المنشور موقّع بمفتاح غير مفتاح نسختك، ولن يُثبّت فوقها.";
        if (problem.contains("أحدث")) return "الإصدار المنشور ليس أحدث من نسختك.";
        return "تحقق من الشبكة وأعد المحاولة.";
    }

    private void renderAlreadyCurrent() {
        FrameLayout root = (FrameLayout) getWindow().getDecorView().findViewById(android.R.id.content);
        LinearLayout column = Ui.v(this);
        column.setPadding(Ui.dp(this, 18), Ui.statusBarHeight(this), Ui.dp(this, 18), Ui.dp(this, 18));

        LinearLayout head = Ui.v(this);
        head.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 14));
        head.addView(Ui.text(this, "التحديثات", 24, Ui.INK, true));
        TextView sub = Ui.text(this, "نسختك محدّثة", 12.5f, Ui.MUTED, false);
        LinearLayout.LayoutParams sp = Ui.matchWrap();
        sp.topMargin = Ui.dp(this, 4);
        head.addView(sub, sp);
        column.addView(head);

        LinearLayout card = Ui.card(this, 16, Ui.SURFACE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        LinearLayout row = Ui.h(this);
        FrameLayout tick = new FrameLayout(this);
        tick.setBackground(Ui.shape(Ui.OK_TINT, 15, this));
        tick.addView(new Glyph(this, "check", Ui.OK, Ui.dp(this, 20)), center());
        row.addView(tick, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        LinearLayout texts = Ui.v(this);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMargins(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        texts.addView(Ui.text(this, "لا يوجد ما يُحدَّث", 15f, Ui.INK, true));
        String line = current != null
                ? "المنشور " + current.release.version + " ليس أحدث من نسختك " + current.installedName + ". بقيت نسختك كما هي."
                : "بقيت نسختك كما هي.";
        TextView note = Ui.text(this, line, 11.5f, Ui.MUTED, false);
        LinearLayout.LayoutParams np = Ui.matchWrap();
        np.topMargin = Ui.dp(this, 3);
        texts.addView(note, np);
        row.addView(texts, tp);
        card.addView(row);
        column.addView(card, cardParams(14));

        TextView ok = Ui.button(this, "حسنًا", Ui.PRIMARY, Color.WHITE, true);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        column.addView(ok, cardParams(0));

        root.removeAllViews();
        root.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
    }

    private void fail(String reason, String hint) {
        failure = reason;
        failureHint = hint;
        runOnUiThread(new Runnable() {
            @Override public void run() { renderFailure(); }
        });
    }

    private void renderRunning() {
        body.removeAllViews();
        if (waitingForInstaller) subtitle.setText("أكمل التثبيت في نافذة أندرويد");
        else subtitle.setText(done == 0 && total == 1 && current != null && !current.installed
                ? "جارٍ تثبيت التطبيق" : "جارٍ تحديث تطبيق واحد");
        if (current == null) return;

        LinearLayout card = Ui.card(this, 15, Ui.SURFACE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));

        LinearLayout top = Ui.h(this);
        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(Ui.shape(current.app.bg, 15, this));
        tile.addView(new Glyph(this, current.app.glyph, current.app.fg, Ui.dp(this, 25)), center());
        top.addView(tile, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));

        LinearLayout meta = Ui.v(this);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mp.setMargins(Ui.dp(this, 11), 0, Ui.dp(this, 11), 0);
        meta.addView(Ui.text(this, current.app.name, 16f, Ui.INK, true));
        String line = (current.installed ? "من " + current.installedName + " إلى " : "تثبيت ")
                + current.release.version;
        if (bytesTotal > 0) line += " · " + Fmt.bytes(bytesDone) + " من " + Fmt.bytes(bytesTotal);
        TextView sub = Ui.text(this, line, 11.5f, Ui.SUB, false);
        LinearLayout.LayoutParams sp = Ui.matchWrap();
        sp.topMargin = Ui.dp(this, 3);
        meta.addView(sub, sp);
        top.addView(meta, mp);
        top.addView(Ui.text(this, Math.round(progress * 100) + "%", 13f, Ui.PRIMARY, true));
        card.addView(top);

        Bar bar = new Bar(this);
        bar.setProgress(progress);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 11));
        bp.topMargin = Ui.dp(this, 14);
        card.addView(bar, bp);

        card.addView(stepRow("تنزيل الملف", step > 0 ? STEP_DONE : STEP_ACTIVE));
        card.addView(stepRow("التحقق من التوقيع", step > 1 ? STEP_DONE : step == 1 ? STEP_ACTIVE : STEP_WAIT));
        card.addView(stepRow("التثبيت", step > 2 ? STEP_DONE : step == 2 ? STEP_ACTIVE : STEP_WAIT));
        body.addView(card, cardParams(10));

        if (!queue.isEmpty()) {
            LinearLayout sec = Ui.h(this);
            sec.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 6));
            sec.addView(Ui.text(this, "في الانتظار", 13.5f, Ui.BODY, true));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.leftMargin = Ui.dp(this, 6);
        cp.rightMargin = Ui.dp(this, 6);
            sec.addView(Ui.text(this, String.valueOf(queue.size()), 12f, Ui.FAINT, false), cp);
            body.addView(sec, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            for (Store.Item it : queue) {
                LinearLayout row = Ui.hcard(this, 14, Ui.SURFACE);
                row.setPadding(Ui.dp(this, 11), Ui.dp(this, 10), Ui.dp(this, 11), Ui.dp(this, 10));
                FrameLayout t2 = new FrameLayout(this);
                t2.setBackground(Ui.shape(it.app.bg, 15, this));
                t2.addView(new Glyph(this, it.app.glyph, it.app.fg, Ui.dp(this, 25)), center());
                row.addView(t2, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));
                LinearLayout m2 = Ui.v(this);
                LinearLayout.LayoutParams mp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                mp2.setMargins(Ui.dp(this, 11), 0, Ui.dp(this, 11), 0);
                m2.addView(Ui.text(this, it.app.name, 15.5f, Ui.INK, true));
                m2.addView(Ui.text(this, (it.installed ? "من " + it.installedName + " إلى " : "تثبيت ") + it.release.version
                        + (it.release.size > 0 ? " · " + Fmt.bytes(it.release.size) : ""), 11.5f, Ui.SUB, false));
                row.addView(m2, mp2);
                row.addView(Ui.pill(this, "في الانتظار", Ui.CHIP, Ui.FAINT));
                body.addView(row, cardParams(6));
            }
        }

        TextView note = Ui.text(this, "بعد السماح مرة واحدة، يعرض أندرويد نافذة تأكيد صغيرة عند كل تثبيت، وتضغط فيها «تثبيت».",
                11.5f, Ui.SUB, false);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams np = Ui.matchWrap();
        np.topMargin = Ui.dp(this, 12);
        body.addView(note, np);

        TextView cancel = Ui.button(this, "إلغاء", Ui.PRIMARY_TINT, Ui.PRIMARY, true);
        LinearLayout.LayoutParams cp = Ui.matchWrap();
        cp.topMargin = Ui.dp(this, 12);
        body.addView(cancel, cp);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cancelled = true; finish(); }
        });
    }

    private View stepRow(String label, int state) {
        LinearLayout row = Ui.h(this);
        row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
        FrameLayout circle = new FrameLayout(this);
        int bg = state == STEP_DONE ? Ui.OK_TINT : state == STEP_ACTIVE ? Ui.PRIMARY_TINT : Ui.BG;
        circle.setBackground(Ui.shape(bg, 9, this));
        String glyph = state == STEP_DONE ? "check" : state == STEP_ACTIVE ? "refresh" : "download";
        int color = state == STEP_DONE ? Ui.OK : state == STEP_ACTIVE ? Ui.PRIMARY : Ui.FAINT;
        circle.addView(new Glyph(this, glyph, color, Ui.dp(this, 12)), center());
        row.addView(circle, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        TextView t = Ui.text(this, label, 12.5f, state == STEP_WAIT ? Ui.FAINT : Ui.BODY, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 9), 0, 0, 0);
        row.addView(t, lp);
        return row;
    }

    /** He cancelled in Android's window: that is a cancel, not a failure. */
    private void renderCancelled(final Store.Item it) {
        body.removeAllViews();
        subtitle.setText("أُلغي التثبيت");
        LinearLayout wrap = Ui.v(this);
        wrap.setGravity(Gravity.CENTER);
        wrap.setPadding(0, Ui.dp(this, 40), 0, 0);

        FrameLayout circle = new FrameLayout(this);
        circle.setBackground(Ui.shape(Ui.CHIP, 48, this));
        circle.addView(new Glyph(this, "close", Ui.FAINT, Ui.dp(this, 40)), center());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(Ui.dp(this, 96), Ui.dp(this, 96));
        cp.gravity = Gravity.CENTER_HORIZONTAL;
        wrap.addView(circle, cp);

        TextView title = Ui.text(this, "أُلغي تثبيت " + it.app.name, 20, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = Ui.matchWrap();
        tp.topMargin = Ui.dp(this, 18);
        wrap.addView(title, tp);

        TextView sub = Ui.text(this, "بقيت نسختك كما هي، ولم يتغيّر شيء.", 12.5f, Ui.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = Ui.matchWrap();
        sp.topMargin = Ui.dp(this, 8);
        wrap.addView(sub, sp);

        TextView again = Ui.button(this, "إعادة المحاولة", Ui.PRIMARY, Color.WHITE, true);
        LinearLayout.LayoutParams ap = Ui.matchWrap();
        ap.topMargin = Ui.dp(this, 22);
        wrap.addView(again, ap);
        again.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { handToInstaller(it); }
        });

        TextView later = Ui.button(this, "لاحقا", Ui.PRIMARY_TINT, Ui.PRIMARY, true);
        LinearLayout.LayoutParams lp = Ui.matchWrap();
        lp.topMargin = Ui.dp(this, 8);
        wrap.addView(later, lp);
        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        body.addView(wrap);
    }

    /** Nothing was installed: say that plainly, never «تم». */
    private void renderNothing() {
        body.removeAllViews();
        subtitle.setText("لا شيء للتثبيت");
        LinearLayout wrap = Ui.v(this);
        wrap.setGravity(Gravity.CENTER);
        wrap.setPadding(0, Ui.dp(this, 40), 0, 0);

        FrameLayout circle = new FrameLayout(this);
        circle.setBackground(Ui.shape(Ui.CHIP, 48, this));
        circle.addView(new Glyph(this, "download", Ui.FAINT, Ui.dp(this, 40)), center());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(Ui.dp(this, 96), Ui.dp(this, 96));
        cp.gravity = Gravity.CENTER_HORIZONTAL;
        wrap.addView(circle, cp);

        TextView title = Ui.text(this, "لا يوجد ما يُثبَّت", 22, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = Ui.matchWrap();
        tp.topMargin = Ui.dp(this, 18);
        wrap.addView(title, tp);

        TextView sub = Ui.text(this, "لم يُنزَّل أي ملف ولم يتغيّر شيء على هاتفك.", 12.5f, Ui.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = Ui.matchWrap();
        sp.topMargin = Ui.dp(this, 8);
        wrap.addView(sub, sp);

        TextView ok = Ui.button(this, "حسنًا", Ui.PRIMARY, Color.WHITE, true);
        LinearLayout.LayoutParams op = Ui.matchWrap();
        op.topMargin = Ui.dp(this, 26);
        wrap.addView(ok, op);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        body.addView(wrap);
    }

    private void renderSuccess() {
        body.removeAllViews();
        subtitle.setText("انتهى التثبيت");
        LinearLayout wrap = Ui.v(this);
        wrap.setGravity(Gravity.CENTER);
        wrap.setPadding(0, Ui.dp(this, 40), 0, 0);

        FrameLayout circle = new FrameLayout(this);
        circle.setBackground(Ui.shape(Ui.OK_TINT, 48, this));
        circle.addView(new Glyph(this, "check", Ui.OK, Ui.dp(this, 44)), center());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(Ui.dp(this, 96), Ui.dp(this, 96));
        cp.gravity = Gravity.CENTER_HORIZONTAL;
        wrap.addView(circle, cp);

        TextView title = Ui.text(this, "تم تثبيت " + done + (done == 1 ? " تطبيق" : " تطبيقات"), 22, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = Ui.matchWrap();
        tp.topMargin = Ui.dp(this, 18);
        wrap.addView(title, tp);

        TextView sub = Ui.text(this, "بياناتك كما هي", 12.5f, Ui.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = Ui.matchWrap();
        sp.topMargin = Ui.dp(this, 8);
        wrap.addView(sub, sp);

        TextView ok = Ui.button(this, "تم", Ui.PRIMARY, Color.WHITE, true);
        LinearLayout.LayoutParams op = Ui.matchWrap();
        op.topMargin = Ui.dp(this, 26);
        wrap.addView(ok, op);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        body.addView(wrap);
    }

    private void renderFailure() {
        body.removeAllViews();
        subtitle.setText("توقف التحديث");
        LinearLayout wrap = Ui.v(this);
        wrap.setGravity(Gravity.CENTER);
        wrap.setPadding(0, Ui.dp(this, 40), 0, 0);

        FrameLayout circle = new FrameLayout(this);
        circle.setBackground(Ui.shape(Ui.DANGER_TINT, 48, this));
        circle.addView(new Glyph(this, "close", Ui.DANGER, Ui.dp(this, 40)), center());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(Ui.dp(this, 96), Ui.dp(this, 96));
        cp.gravity = Gravity.CENTER_HORIZONTAL;
        wrap.addView(circle, cp);

        TextView title = Ui.text(this, "تعذّر تحديث " + (current != null ? current.app.name : "التطبيق"), 20, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = Ui.matchWrap();
        tp.topMargin = Ui.dp(this, 18);
        wrap.addView(title, tp);

        String v = current != null ? current.installedName : "";
        TextView sub = Ui.text(this, failure + "\nبقيت نسختك " + v + " كما هي، ولم يتغير شيء.", 12.5f, Ui.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        sub.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams sp = Ui.matchWrap();
        sp.topMargin = Ui.dp(this, 8);
        wrap.addView(sub, sp);

        LinearLayout card = Ui.card(this, 15, Ui.SURFACE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 6), Ui.dp(this, 18), Ui.dp(this, 6));
        LinearLayout r1 = Ui.h(this);
        r1.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
        r1.addView(Ui.text(this, "السبب", 12.5f, Ui.MUTED, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r1.addView(Ui.text(this, failure, 12.5f, Ui.INK, false));
        card.addView(r1);
        View line = new View(this);
        line.setBackgroundColor(Ui.LINE);
        card.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.5f))));
        LinearLayout r2 = Ui.h(this);
        r2.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
        r2.addView(Ui.text(this, "جرّب", 12.5f, Ui.MUTED, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r2.addView(Ui.text(this, failureHint == null ? "" : failureHint, 12.5f, Ui.INK, false));
        card.addView(r2);
        LinearLayout.LayoutParams lp = Ui.matchWrap();
        lp.topMargin = Ui.dp(this, 18);
        wrap.addView(card, lp);

        TextView retry = Ui.button(this, "إعادة المحاولة", Ui.PRIMARY, Color.WHITE, true);
        LinearLayout.LayoutParams rp = Ui.matchWrap();
        rp.topMargin = Ui.dp(this, 14);
        wrap.addView(retry, rp);
        retry.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (current != null) queue.add(0, current);
                failure = null;
                failureHint = null;
                finished = false;
                if (!getPackageManager().canRequestPackageInstalls()) { renderPermission(); return; }
                startNext();
            }
        });

        TextView later = Ui.button(this, "لاحقا", Ui.PRIMARY_TINT, Ui.PRIMARY, true);
        LinearLayout.LayoutParams lpp = Ui.matchWrap();
        lpp.topMargin = Ui.dp(this, 8);
        wrap.addView(later, lpp);
        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        body.addView(wrap);
    }

    private void renderPermission() {
        pendingPermission = true;
        body.removeAllViews();
        subtitle.setText("يحتاج صلاحية واحدة");
        LinearLayout card = Ui.card(this, 15, Ui.SURFACE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        card.addView(Ui.text(this, "السماح بالتثبيت", 17f, Ui.INK, true));
        TextView t = Ui.text(this, "أندرويد لا يسمح بتثبيت تحديث إلا بموافقتك. اسمح للمتجر مرة واحدة من الإعدادات، ثم يعرض أندرويد نافذة تأكيد صغيرة عند كل تثبيت.",
                12.5f, Ui.BODY, false);
        t.setLineSpacing(Ui.dp(this, 4), 1f);
        LinearLayout.LayoutParams tp = Ui.matchWrap();
        tp.topMargin = Ui.dp(this, 10);
        card.addView(t, tp);
        body.addView(card, cardParams(10));

        TextView go = Ui.button(this, "فتح الإعدادات", Ui.PRIMARY, Color.WHITE, true);
        body.addView(go, cardParams(8));
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            }
        });
        TextView later = Ui.button(this, "لاحقا", Ui.PRIMARY_TINT, Ui.PRIMARY, true);
        body.addView(later);
        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
    }

    /** Hands the verified file to Android's installer, or to the setting that allows it. */
    private void handToInstaller(final Store.Item it) {
        if (cancelled || readyApk == null) return;
        if (!Updater.canInstall(this)) {
            pendingPermission = true;
            renderPermission();
            return;
        }
        pendingPermission = false;
        try {
            listener = new Updater.InstallStatus() {
                @Override public void onStatus(final int status, final String message) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { onInstallStatus(it, status, message); }
                    });
                }
            };
            Updater.startInstall(this, readyApk, it.app.pkg, listener);
            waitingForInstaller = true;
            renderRunning();
        } catch (Exception e) {
            waitingForInstaller = false;
            fail("تعذّر بدء التثبيت", String.valueOf(e.getMessage()));
        }
    }

    /** What Android's installer said. Nothing is claimed before this arrives. */
    private void onInstallStatus(Store.Item it, int status, String message) {
        if (cancelled) return;
        switch (status) {
            case PackageInstaller.STATUS_PENDING_USER_ACTION:
                waitingForInstaller = true;
                renderRunning();
                return;
            case PackageInstaller.STATUS_SUCCESS:
                done++;
                waitingForInstaller = false;
                Updater.discard(readyApk);
                readyApk = null;
                current = null;
                startNext();
                return;
            case PackageInstaller.STATUS_FAILURE_ABORTED:
                waitingForInstaller = false;
                renderCancelled(it);
                return;
            default:
                waitingForInstaller = false;
                fail("لم يكتمل التثبيت",
                        message == null || message.isEmpty() ? "رفض أندرويد تثبيت الملف."
                                : "رفض أندرويد الملف: " + message);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.use(this);
        if (finished || failure != null || waitingForInstaller) return;
        if (pendingPermission) {
            if (!Updater.canInstall(this)) return;
            pendingPermission = false;
            if (current != null && readyApk != null) {
                handToInstaller(current);
            } else if (current == null) {
                startNext();
            }
            return;
        }
        if (total > 0 && current == null && Updater.canInstall(this)) startNext();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // No answer can arrive for a screen that is gone, and a file nothing will install is dropped.
        Updater.forget(listener);
        listener = null;
        if (!waitingForInstaller) {
            Updater.discard(readyApk);
            readyApk = null;
        }
    }

    /** The thin progress bar. */
    static class Bar extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float p;

        Bar(Context c) { super(c); }

        void setProgress(float v) { p = Math.max(0f, Math.min(1f, v)); invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float h = getHeight();
            float r = h / 2f;
            paint.setColor(Ui.PRIMARY_TINT);
            c.drawRoundRect(0, 0, getWidth(), h, r, r, paint);
            paint.setColor(Ui.PRIMARY);
            c.drawRoundRect(0, 0, getWidth() * p, h, r, r, paint);
        }
    }
}
