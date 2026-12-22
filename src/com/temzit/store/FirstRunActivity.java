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

/** The first screen he sees: what the store needs, in plain words. */
public class FirstRunActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.use(this);
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        Ui.paintSystemBars(this);
        getSharedPreferences("store", MODE_PRIVATE).edit().putBoolean("intro_seen", true).apply();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout column = Ui.v(this);
        column.setPadding(0, Ui.statusBarHeight(this), 0, 0);
        root.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout head = Ui.v(this);
        head.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 6));
        head.addView(Ui.text(this, "قبل أن تبدأ", 26, Ui.INK, true));
        TextView sub = Ui.text(this, "المتجر يحتاج شيئين فقط", 12.5f, Ui.MUTED, false);
        LinearLayout.LayoutParams sp = Ui.matchWrap();
        sp.topMargin = Ui.dp(this, 5);
        head.addView(sub, sp);
        column.addView(head);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.v(this);
        body.setPadding(Ui.dp(this, 18), Ui.dp(this, 6), Ui.dp(this, 18), Ui.dp(this, 26));
        scroll.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout hero = Ui.v(this);
        hero.setGravity(Gravity.CENTER);
        hero.setPadding(0, 0, 0, Ui.dp(this, 18));
        FrameLayout icon = new FrameLayout(this);
        icon.setBackground(Ui.shape(Ui.PRIMARY, 26, this));
        icon.setElevation(Ui.dp(this, 6));
        icon.addView(new Glyph(this, "grid", Color.WHITE, Ui.dp(this, 46)), center());
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 84));
        ip.gravity = Gravity.CENTER_HORIZONTAL;
        hero.addView(icon, ip);
        TextView name = Ui.text(this, "تطبيقاتي", 18f, Ui.INK, true);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams np = Ui.matchWrap();
        np.topMargin = Ui.dp(this, 10);
        hero.addView(name, np);
        body.addView(hero);

        body.addView(card("globe", "الإنترنت", Ui.PRIMARY, Ui.PRIMARY_TINT,
                "يستخدمه المتجر لسؤال GitHub عن آخر إصدار لكل تطبيق، ولتنزيل ملف التحديث. لا يرسل شيئا عنك ولا يتابع ما تفتحه، ولا يوجد فيه أي إحصاء."));
        body.addView(card("warning", "صلاحية التثبيت", Ui.WARN, Ui.WARN_TINT,
                "أندرويد لا يسمح لأي تطبيق بتثبيت تطبيق آخر إلا بموافقتك. تسمح بها مرة واحدة من الإعدادات، ثم يعرض أندرويد نافذة تأكيد صغيرة عند كل تحديث تضغط فيها «تثبيت». تستطيع سحب الصلاحية في أي وقت."));

        TextView foot = Ui.text(this, "بقية تطبيقاتك لا تحتاج إنترنت ولا هذه الصلاحية.\nالمتجر وحده يحتاجهما لأنه ينزّل التحديثات ويثبّتها.",
                11.5f, Ui.SUB, false);
        foot.setGravity(Gravity.CENTER);
        foot.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams fp = Ui.matchWrap();
        fp.topMargin = Ui.dp(this, 4);
        body.addView(foot, fp);

        TextView allow = Ui.button(this, "السماح بالتثبيت", Ui.PRIMARY, Color.WHITE, true);
        LinearLayout.LayoutParams ap = Ui.matchWrap();
        ap.topMargin = Ui.dp(this, 14);
        body.addView(allow, ap);
        allow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())));
                finish();
            }
        });

        TextView later = Ui.button(this, "لاحقا", Ui.PRIMARY_TINT, Ui.PRIMARY, true);
        LinearLayout.LayoutParams lp = Ui.matchWrap();
        lp.topMargin = Ui.dp(this, 8);
        body.addView(later, lp);
        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });

        setContentView(root);
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        getWindow().getDecorView().setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
    }

    private FrameLayout.LayoutParams center() {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.gravity = Gravity.CENTER;
        return p;
    }

    private View card(String glyph, String title, int color, int tint, String text) {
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
        LinearLayout.LayoutParams outer = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        outer.bottomMargin = Ui.dp(this, 10);
        card.setLayoutParams(outer);
        return card;
    }
}
