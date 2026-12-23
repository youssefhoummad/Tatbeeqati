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

import java.util.List;

/** What the store needs, what it does not, and where the apps come from. */
public class SettingsActivity extends Activity {

    /** Kept so switching the theme repaints the same page without scrolling it to the top. */
    private ScrollView scroll;
    private int scrollY;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.use(this);
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        Ui.paintSystemBars(this);
        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.use(this);
        Ui.paintSystemBars(this);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.BG));
        build();
    }

    /** The page is rebuilt on every return (the permission screen, a theme change): keep his place. */
    @Override
    protected void onPause() {
        super.onPause();
        if (scroll != null) scrollY = scroll.getScrollY();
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

    private void build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout column = Ui.v(this);
        column.setPadding(0, Ui.statusBarHeight(this), 0, 0);
        root.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout head = Ui.h(this);
        head.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        head.addView(Ui.text(this, "الإعدادات", 20, Ui.INK, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout back = new FrameLayout(this);
        back.setBackground(Ui.ripple(this, Ui.shape(Ui.SURFACE, 13, this)));
        back.setElevation(Ui.dp(this, 1.5f));
        back.addView(new Glyph(this, "back", Ui.PRIMARY, Ui.dp(this, 20)), center());
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        head.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        column.addView(head);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.v(this);
        body.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), Ui.dp(this, 30));
        scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        body.addView(lookCard(), cardParams(10));

        body.addView(explain("globe", "الإنترنت", Ui.PRIMARY, Ui.PRIMARY_TINT,
                "يستخدمه المتجر لسؤال GitHub عن آخر إصدار لكل تطبيق، ولتنزيل ملف التحديث. لا يرسل شيئا عنك ولا يتابع ما تفتحه، ولا يوجد فيه أي إحصاء."), cardParams(10));

        boolean allowed = getPackageManager().canRequestPackageInstalls();
        LinearLayout perm = explain("warning", "صلاحية التثبيت", Ui.WARN, Ui.WARN_TINT,
                allowed
                        ? "الصلاحية ممنوحة. عند كل تحديث يعرض أندرويد نافذة تأكيد صغيرة تضغط فيها «تثبيت»."
                        : "غير ممنوحة. أندرويد لا يسمح بتثبيت تحديث إلا بموافقتك، وتُمنح مرة واحدة من الإعدادات.");
        if (!allowed) {
            TextView go = Ui.button(this, "السماح بالتثبيت", Ui.PRIMARY, Color.WHITE, false);
            LinearLayout.LayoutParams gp = Ui.matchWrap();
            gp.topMargin = Ui.dp(this, 10);
            perm.addView(go, gp);
            go.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + getPackageName())));
                }
            });
        }
        body.addView(perm, cardParams(10));

        LinearLayout check = Ui.card(this, 15, Ui.SURFACE);
        check.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        check.addView(Ui.text(this, "الفحص", 14f, Ui.INK, true));

        final boolean onOpen = Store.checkOnOpen(this);
        final LinearLayout openRow = Ui.h(this);
        openRow.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        LinearLayout.LayoutParams orp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        orp.topMargin = Ui.dp(this, 8);
        openRow.addView(Ui.text(this, "البحث عن التحديثات عند فتح التطبيق", 13f, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView openState = Ui.pill(this, onOpen ? "مفعّل" : "متوقف",
                onOpen ? Ui.OK_TINT : Ui.CHIP, onOpen ? Ui.OK : Ui.FAINT);
        LinearLayout.LayoutParams osp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        osp.leftMargin = Ui.dp(this, 8);
        openRow.addView(openState, osp);
        check.addView(openRow, orp);

        final TextView openHint = Ui.text(this, openHint(onOpen), 11.5f, Ui.MUTED, false);
        openHint.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams ohp = Ui.matchWrap();
        ohp.topMargin = Ui.dp(this, 2);
        check.addView(openHint, ohp);

        View.OnClickListener flip = new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = !Store.checkOnOpen(SettingsActivity.this);
                Store.setCheckOnOpen(SettingsActivity.this, now);
                openState.setText(now ? "مفعّل" : "متوقف");
                openState.setTextColor(now ? Ui.OK : Ui.FAINT);
                openState.setBackground(Ui.shape(now ? Ui.OK_TINT : Ui.CHIP, 9, SettingsActivity.this));
                openHint.setText(openHint(now));
            }
        };
        openRow.setOnClickListener(flip);
        openState.setOnClickListener(flip);

        TextView last = Ui.text(this, "آخر فحص " + Fmt.ago(Store.lastCheck(this)), 12.5f, Ui.MUTED, false);
        LinearLayout.LayoutParams lp = Ui.matchWrap();
        lp.topMargin = Ui.dp(this, 6);
        check.addView(last, lp);
        TextView now = Ui.button(this, "فحص الآن", Ui.PRIMARY_TINT, Ui.PRIMARY, false);
        LinearLayout.LayoutParams np = Ui.matchWrap();
        np.topMargin = Ui.dp(this, 10);
        check.addView(now, np);
        now.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                // The scan runs on the list, which is where he lands: this page only asks for it.
                Store.requestScan(SettingsActivity.this);
                finish();
            }
        });
        body.addView(check, cardParams(10));

        List<Store.Item> items = Store.cached(this);
        StringBuilder missing = new StringBuilder();
        for (Store.Item it : items) {
            if (it.app.localOnly() || !it.noRelease()) continue;
            if (missing.length() > 0) missing.append("، ");
            missing.append(it.app.name);
        }
        if (missing.length() > 0) {
            LinearLayout noSource = Ui.card(this, 15, Ui.SURFACE);
            noSource.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
            noSource.addView(Ui.text(this, "تطبيقات بلا مصدر تحديث", 14f, Ui.INK, true));
            TextView t = Ui.text(this, missing + ": لم يجد المتجر إصدارًا منشورًا يتضمن ملف APK.",
                    12.5f, Ui.MUTED, false);
            t.setLineSpacing(Ui.dp(this, 3), 1f);
            LinearLayout.LayoutParams tp = Ui.matchWrap();
            tp.topMargin = Ui.dp(this, 6);
            noSource.addView(t, tp);
            body.addView(noSource, cardParams(10));
        }

        LinearLayout about = Ui.card(this, 15, Ui.SURFACE);
        about.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        about.addView(Ui.text(this, "عن التطبيق", 14f, Ui.INK, true));
        Installed.Info self = Installed.info(this, getPackageName());
        String version = self == null ? "" : " " + self.versionName;
        TextView v = Ui.text(this, "تطبيقاتي" + version + " · " + getPackageName(), 12.5f, Ui.MUTED, false);
        v.setTextDirection(View.TEXT_DIRECTION_LTR);
        LinearLayout.LayoutParams vp = Ui.matchWrap();
        vp.topMargin = Ui.dp(this, 6);
        about.addView(v, vp);
        TextView gh = Ui.text(this, "github.com/youssefhoummad", 12.5f, Ui.PRIMARY, false);
        gh.setTextDirection(View.TEXT_DIRECTION_LTR);
        LinearLayout.LayoutParams gp2 = Ui.matchWrap();
        gp2.topMargin = Ui.dp(this, 4);
        about.addView(gh, gp2);
        gh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/youssefhoummad")));
            }
        });
        body.addView(about);

        setContentView(root);
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        getWindow().getDecorView().setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        if (scrollY > 0) scroll.post(new Runnable() {
            @Override public void run() { scroll.scrollTo(0, scrollY); }
        });
    }

    /** المظهر: فاتح، داكن، أو تلقائي يتبع النظام. */
    private LinearLayout lookCard() {
        LinearLayout card = Ui.card(this, 15, Ui.SURFACE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        card.addView(Ui.text(this, "المظهر", 14f, Ui.INK, true));
        TextView hint = Ui.text(this, lookHint(Store.theme(this)), 12.5f, Ui.MUTED, false);
        hint.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams hp = Ui.matchWrap();
        hp.topMargin = Ui.dp(this, 6);
        card.addView(hint, hp);

        final String[] modes = {"light", "dark", "auto"};
        final String[] labels = {"فاتح", "داكن", "تلقائي"};
        LinearLayout row = Ui.h(this);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = Ui.dp(this, 12);
        for (int i = 0; i < modes.length; i++) {
            final String mode = modes[i];
            boolean on = mode.equals(Store.theme(this));
            TextView b = Ui.button(this, labels[i], on ? Ui.PRIMARY : Ui.PRIMARY_TINT, on ? Color.WHITE : Ui.PRIMARY, false);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) bp.leftMargin = Ui.dp(this, 8);
            row.addView(b, bp);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (mode.equals(Store.theme(SettingsActivity.this))) return;
                    scrollY = scroll == null ? 0 : scroll.getScrollY();
                    Store.setTheme(SettingsActivity.this, mode);
                    Ui.use(SettingsActivity.this);
                    Ui.paintSystemBars(SettingsActivity.this);
                    getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.BG));
                    build();
                }
            });
        }
        card.addView(row, rp);
        return card;
    }

    private String lookHint(String mode) {
        if ("dark".equals(mode)) return "الصفحة داكنة دائما.";
        if ("light".equals(mode)) return "الصفحة فاتحة دائما.";
        return "يتبع وضع النظام في الهاتف: فاتح أو داكن.";
    }

    private String openHint(boolean on) {
        return on
                ? "عند كل فتح يسأل GitHub عن آخر إصدار لكل تطبيق، ويظهر ما جد."
                : "لا يسأل عند الفتح. يبقى الفحص بزر «فحص الآن»، وبزر «البحث عن التحديثات» في صفحة كل تطبيق.";
    }

    private LinearLayout explain(String glyph, String title, int color, int tint, String text) {
        LinearLayout card = Ui.card(this, 15, Ui.SURFACE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        LinearLayout top = Ui.h(this);
        FrameLayout icon = new FrameLayout(this);
        icon.setBackground(Ui.shape(tint, 13, this));
        icon.addView(new Glyph(this, glyph, color, Ui.dp(this, 22)), center());
        top.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        TextView t = Ui.text(this, title, 15f, Ui.INK, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMargins(Ui.dp(this, 10), 0, 0, 0);
        top.addView(t, tp);
        card.addView(top);
        TextView body = Ui.text(this, text, 12.5f, Ui.BODY, false);
        body.setLineSpacing(Ui.dp(this, 4), 1f);
        LinearLayout.LayoutParams bp = Ui.matchWrap();
        bp.topMargin = Ui.dp(this, 10);
        card.addView(body, bp);
        return card;
    }
}
