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

/** One app: what is installed, what is published, and the update button. */
public class DetailActivity extends Activity {

    private Store.Item item;
    private boolean retrying;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        Ui.paintSystemBars(this);
        String pkg = getIntent().getStringExtra("pkg");
        for (Store.Item it : Store.cached(this)) {
            if (it.app.pkg.equals(pkg)) item = it;
        }
        if (item == null) { finish(); return; }
        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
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
        back.setBackground(Ui.ripple(this, Ui.shape(Color.WHITE, 13, this)));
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
            tile.setBackground(Ui.shape(item.app.bg, 30, this));
            tile.addView(new Glyph(this, item.app.glyph, item.app.fg, Ui.dp(this, 52)), center());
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
                    startActivity(new Intent(DetailActivity.this, UpdateActivity.class));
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
            if (item.error != null || !item.checked) {
                TextView retry = Ui.button(this, retrying ? "جارٍ الفحص…" : "إعادة الفحص", Ui.PRIMARY_TINT, Ui.PRIMARY, true);
                retry.setEnabled(!retrying);
                retry.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { retrySource(); }
                });
                content.addView(retry, cardParams(10));
            }
            TextView note = Ui.text(this, noteText(), 11.5f, Ui.SUB, false);
            note.setGravity(Gravity.CENTER);
            note.setLineSpacing(Ui.dp(this, 3), 1f);
            LinearLayout.LayoutParams np = Ui.matchWrap();
            np.topMargin = Ui.dp(this, 10);
            content.addView(note, np);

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

    private void retrySource() {
        if (retrying) return;
        if (item.nextRequest() > System.currentTimeMillis()) {
            android.widget.Toast.makeText(this, item.waitText(this), android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        retrying = true;
        build();
        final String pkg = item.app.pkg;
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Store.Item> results = Store.refresh(getApplicationContext(), pkg);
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
        return 0xFFE6E9EF;
    }

    private int primaryFg() {
        if (item.hasUpdate() || (!item.installed && item.release != null)) return Color.WHITE;
        return Ui.SUB;
    }

    private String noteText() {
        if (item.hasUpdate()) return "التحديث يحافظ على بياناتك لأنه يحمل التوقيع نفسه.";
        if (item.error != null) return item.problemText()
                + (item.release != null ? " آخر إصدار معروف: " + item.release.version + "." : "")
                + (item.nextRequest() > System.currentTimeMillis() ? " " + item.waitText(this) : "");
        if (!item.checked) return "لم يُفحص مصدر التطبيق بعد.";
        if (item.noRelease()) return "لا يوجد إصدار منشور بعد يتضمن ملف APK لهذا التطبيق.";
        return item.installed ? "أنت على آخر إصدار منشور." : "يتوفر إصدار للتثبيت.";
    }

    private LinearLayout.LayoutParams cardParams(int bottomDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = Ui.dp(this, bottomDp);
        return p;
    }

    /** The fuller نبذة: what the app does and what it actually has, in plain words. */
    private View descCard() {
        LinearLayout card = Ui.card(this, 15, Color.WHITE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        TextView t = Ui.text(this, item.app.descLong, 13f, 0xFF3A4653, false);
        t.setLineSpacing(Ui.dp(this, 5), 1f);
        card.addView(t);
        return card;
    }

    private View infoCard() {
        LinearLayout card = Ui.card(this, 15, Color.WHITE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        addInfo(card, item.hasUpdate() ? "المثبت" : "الإصدار",
                item.installed ? item.installedName : "غير مثبت", Ui.INK, false);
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

    /** The release body, with the boilerplate our own uploads leave behind dropped. */
    private String whatsNewText() {
        if (item.release == null) return "";
        String[] lines = item.release.notes.replace("\r", "").split("\n");
        StringBuilder sb = new StringBuilder();
        int taken = 0;
        for (String l : lines) {
            String t = l.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            t = t.replaceFirst("^[-*·]\\s*", "").trim();
            if (t.isEmpty()) continue;
            String low = t.toLowerCase();
            if (low.startsWith("signed apk") || low.startsWith("full apk") || low.startsWith("release apk")) continue;
            if (low.startsWith("com.temzit.") || low.startsWith("package ")) continue;
            if (low.matches("^\\(?com\\.temzit\\.[a-z0-9._]+[^)]*\\)?$")) continue;
            if (sb.length() > 0) sb.append("\n");
            sb.append("· ").append(t);
            if (++taken >= 4) break;
        }
        return sb.toString();
    }

    private View notesCard(String text) {
        LinearLayout card = Ui.card(this, 15, Color.WHITE);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 16));
        card.addView(Ui.text(this, "ما الجديد", 14f, Ui.INK, true));
        TextView body = Ui.text(this, text, 12.5f, 0xFF3A4653, false);
        body.setLineSpacing(Ui.dp(this, 4), 1f);
        LinearLayout.LayoutParams p = Ui.matchWrap();
        p.topMargin = Ui.dp(this, 8);
        card.addView(body, p);
        return card;
    }
}
