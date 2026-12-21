package com.temzit.store;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The list of every app, with its installed version and its update state. */
public class MainActivity extends Activity {

    private LinearLayout content;
    private TextView subtitle;
    private FloatingNavigation navigation;
    private ScrollView scroll;
    private List<Store.Item> items = new ArrayList<>();
    private boolean busy;
    private View refreshBtn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        Ui.paintSystemBars(this, true);
        Window window = getWindow();
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.BG));
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
        } else {
            View decor = window.getDecorView();
            decor.setSystemUiVisibility(decor.getSystemUiVisibility()
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }

        scroll = new ScrollView(this) {
            private float startX, startY;
            private boolean atTop;
            @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
                switch (event.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        atTop = !canScrollVertically(-1);
                        startX = event.getX(); startY = event.getY();
                        break;
                    case android.view.MotionEvent.ACTION_POINTER_DOWN:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        atTop = false;
                        break;
                    case android.view.MotionEvent.ACTION_UP:
                        float dy = event.getY() - startY, dx = Math.abs(event.getX() - startX);
                        if (atTop && dy > Ui.dp(MainActivity.this, 60) && dy > dx * 1.5f) {
                            atTop = false;
                            android.view.MotionEvent cancel = android.view.MotionEvent.obtain(event);
                            cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(cancel);
                            cancel.recycle();
                            refresh();
                            return true;
                        }
                        atTop = false;
                        break;
                }
                return super.dispatchTouchEvent(event);
            }
        };
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.v(this);
        content.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout column = Ui.v(this);
        column.addView(buildHeader());
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        navigation = new FloatingNavigation(this,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { scroll.smoothScrollTo(0, 0); }
                }, new View.OnClickListener() {
                    @Override public void onClick(View v) { scrollToUpdates(); }
                }, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                    }
                });
        StoreHomeLayout root = new StoreHomeLayout(this, column, scroll, navigation);
        setContentView(root);
        root.requestApplyInsets();
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        getWindow().getDecorView().setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);

        items = Store.cached(this);
        render();
        refresh(false);
        if (!getSharedPreferences("store", MODE_PRIVATE).getBoolean("intro_seen", false)) {
            startActivity(new Intent(this, FirstRunActivity.class));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!busy) {
            items = Store.cached(this);
            render();
        }
    }

    private View buildHeader() {
        LinearLayout head = Ui.h(this);
        head.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 12));

        LinearLayout titles = Ui.v(this);
        TextView h1 = Ui.text(this, "تطبيقاتي", 26, Ui.INK, true);
        subtitle = Ui.text(this, "…", 12.5f, Ui.MUTED, false);
        LinearLayout.LayoutParams sp = Ui.matchWrap();
        sp.topMargin = Ui.dp(this, 5);
        titles.addView(h1);
        titles.addView(subtitle, sp);
        head.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout btn = new FrameLayout(this);
        refreshBtn = btn;
        btn.setBackground(Ui.ripple(this, Ui.shape(Color.WHITE, 13, this)));
        btn.setElevation(Ui.dp(this, 1.5f));
        btn.addView(new VectorIcon(this, VectorIcon.REFRESH, Ui.PRIMARY, Ui.dp(this, 20)), center());
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { refresh(); }
        });
        head.addView(btn, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        return head;
    }

    private FrameLayout.LayoutParams center() {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.gravity = Gravity.CENTER;
        return p;
    }

    protected void refresh() { refresh(true); }

    protected void refresh(final boolean manual) {
        if (busy) return;
        if (manual) {
            Store.Item earliest = null;
            for (Store.Item it : items) {
                if (it.app.localOnly()) continue;
                if (earliest == null || it.nextRequest() < earliest.nextRequest()) earliest = it;
            }
            if (earliest != null && earliest.nextRequest() > System.currentTimeMillis()) {
                android.widget.Toast.makeText(this, earliest.waitText(this), android.widget.Toast.LENGTH_LONG).show();
                return;
            }
        }
        busy = true;
        render();
        if (refreshBtn != null) refreshBtn.setAlpha(0.45f);
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Store.Item> fresh = manual ? Store.refresh(MainActivity.this) : Store.refreshIfStale(MainActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        items = fresh;
                        busy = false;
                        if (refreshBtn != null) refreshBtn.setAlpha(1f);
                        render();
                    }
                });
            }
        }).start();
    }

    private int updatesCount() {
        int n = 0;
        for (Store.Item it : items) if (it.hasUpdate()) n++;
        return n;
    }

    private long updatesSize() {
        long s = 0;
        for (Store.Item it : items) if (it.hasUpdate() && it.release != null) s += it.release.size;
        return s;
    }

    private void render() {
        if (content == null) return;
        content.removeAllViews();
        subtitle.setText(Catalog.APPS.length + " تطبيقا · آخر فحص " + Fmt.ago(Store.lastCheck(this)));

        int updates = updatesCount();
        content.addView(summaryCard(updates), cardParams(10));

        List<Store.Item> withUpdate = new ArrayList<>();
        List<Store.Item> upToDate = new ArrayList<>();
        List<Store.Item> other = new ArrayList<>();
        for (Store.Item it : items) {
            if (it.hasUpdate()) withUpdate.add(it);
            else if (it.installed && it.release != null && it.error == null) upToDate.add(it);
            else other.add(it);
        }

        if (!withUpdate.isEmpty()) {
            content.addView(section("تحديثات متاحة", withUpdate.size()), wrapParams());
            for (Store.Item it : withUpdate) content.addView(row(it), cardParams(6));
        }
        if (!upToDate.isEmpty()) {
            content.addView(section("محدّثة", upToDate.size()), wrapParams());
            for (Store.Item it : upToDate) content.addView(row(it), cardParams(6));
        }
        if (!other.isEmpty()) {
            content.addView(section("بقية التطبيقات", other.size()), wrapParams());
            for (Store.Item it : other) content.addView(row(it), cardParams(6));
        }
        navigation.setUpdateCount(updates);
    }

    private void scrollToUpdates() {
        if (content.getChildCount() > 1) {
            View first = content.getChildAt(1);
            ((ScrollView) content.getParent()).smoothScrollTo(0, first.getTop());
        }
    }

    private LinearLayout.LayoutParams cardParams(int bottomDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = Ui.dp(this, bottomDp);
        return p;
    }

    private View summaryCard(final int updates) {
        boolean incomplete = false;
        for (Store.Item it : items) if (!it.app.localOnly() && (it.error != null || !it.checked)) incomplete = true;
        LinearLayout card = Ui.card(this, 15, updates > 0 || incomplete ? Color.WHITE : Ui.OK_TINT);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));

        LinearLayout top = Ui.h(this);
        TextView title = Ui.text(this, updates > 0 ? updates + " تحديثات متاحة" : busy ? "جارٍ الفحص…" : incomplete ? "الفحص غير مكتمل" : "لا توجد تحديثات متاحة", 17.5f, Ui.INK, true);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (updates > 0) {
            top.addView(Ui.pill(this, Fmt.bytes(updatesSize()), Ui.WARN_TINT, Ui.WARN));
        } else if (!incomplete) {
            FrameLayout circle = new FrameLayout(this);
            circle.setBackground(Ui.shape(0xFFD8EDE1, 20, this));
            circle.addView(new Glyph(this, "check", Ui.OK, Ui.dp(this, 18)), center());
            top.addView(circle, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        }
        card.addView(top);

        StringBuilder names = new StringBuilder();
        if (updates > 0) {
            for (Store.Item it : items) {
                if (!it.hasUpdate()) continue;
                if (names.length() > 0) names.append("، ");
                names.append(it.app.name);
            }
        } else {
            names.append(busy ? "جارٍ التحقق من الإصدارات المنشورة." : incomplete ? "اسحب القائمة للأسفل أو اضغط على فحص الآن." : "لا يوجد إصدار أحدث الآن");
        }
        TextView sub = Ui.text(this, names.toString(), 12f, Ui.MUTED, false);
        LinearLayout.LayoutParams sp = Ui.matchWrap();
        sp.topMargin = Ui.dp(this, 8);
        card.addView(sub, sp);

        long limitedUntil = Store.limitUntil(this);
        if (limitedUntil > System.currentTimeMillis()) {
            String at = android.text.format.DateFormat.getTimeFormat(this)
                    .format(new java.util.Date(limitedUntil));
            TextView limit = Ui.text(this, "تجاوزنا حد غيتهاب مؤقتا، الفحص الجاي بعد " + at + ".", 11.5f, Ui.WARN, false);
            LinearLayout.LayoutParams lp = Ui.matchWrap();
            lp.topMargin = Ui.dp(this, 8);
            card.addView(limit, lp);
        }

        TextView action = Ui.button(this, updates > 0 ? "تحديث الكل" : "فحص الآن",
                updates > 0 ? Ui.PRIMARY : 0xFFE1EFE7, updates > 0 ? Color.WHITE : Ui.OK, true);
        LinearLayout.LayoutParams ap = Ui.matchWrap();
        ap.topMargin = Ui.dp(this, 14);
        card.addView(action, ap);
        action.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (updatesCount() > 0) {
                    startActivity(new Intent(MainActivity.this, UpdateActivity.class));
                } else {
                    refresh();
                }
            }
        });
        return card;
    }

    private LinearLayout.LayoutParams wrapParams() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private View section(String title, int count) {
        LinearLayout sec = Ui.h(this);
        sec.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 8));
        TextView t = Ui.text(this, title, 13.5f, 0xFF3A4653, true);
        sec.addView(t);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.leftMargin = Ui.dp(this, 6);
        cp.rightMargin = Ui.dp(this, 6);
        sec.addView(Ui.text(this, String.valueOf(count), 12f, Ui.FAINT, false), cp);
        return sec;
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

    private View row(final Store.Item it) {
        LinearLayout row = Ui.hcard(this, 14, Color.WHITE);
        int margin = Ui.dp(this, 11);
        int tileSize = Ui.dp(this, 46);
        row.setPadding(margin, margin, margin, margin);
        row.setMinimumHeight(tileSize + 2 * margin);

        FrameLayout tile = new FrameLayout(this);
        android.graphics.drawable.Drawable real = rowIcon(it);
        if (real != null) {
            // The icon is the tile: drawn into exactly the tile's bounds, clipped to its rounded
            // shape. The pastel tile is only the fallback for an app that declares no icon.
            tile.setBackgroundColor(Color.TRANSPARENT);
            tile.setClipChildren(true);
            tile.addView(Ui.iconView(this, real),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            Ui.clipRounded(tile, 15, this);
        } else {
            tile.setBackground(Ui.shape(it.app.bg, 15, this));
            tile.addView(new Glyph(this, it.app.glyph, it.app.fg, Ui.dp(this, 25)), center());
        }
        row.addView(tile, new LinearLayout.LayoutParams(tileSize, tileSize));
        // The card clips its own children too, so nothing can paint outside its rounded shape.
        Ui.clipRounded(row, 14, this);

        LinearLayout meta = Ui.v(this);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mp.setMargins(Ui.dp(this, 11), 0, Ui.dp(this, 11), 0);
        meta.addView(Ui.text(this, it.app.name, 15.5f, Ui.INK, true));
        TextView sub = Ui.text(this, subtitleFor(it), 11.5f, Ui.SUB, false);
        LinearLayout.LayoutParams sp = Ui.matchWrap();
        sp.topMargin = Ui.dp(this, 3);
        meta.addView(sub, sp);
        row.addView(meta, mp);

        if (it.error != null) {
            String status = it.release == null ? "تعذّر الفحص" : it.installed ?
                    (it.previouslyHadUpdate() ? "تحديث سابق" : "محدّث سابقًا") : "غير مثبت";
            row.addView(Ui.pill(this, status, Ui.WARN_TINT, Ui.WARN));
        } else if (it.hasUpdate()) {
            // The pill runs the update itself; without this the tap fell through to the row and
            // only opened the detail page.
            TextView update = Ui.button(this, "تحديث", Ui.PRIMARY, Color.WHITE, false);
            update.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(MainActivity.this, UpdateActivity.class)
                            .putExtra(UpdateActivity.EXTRA_PKG, it.app.pkg));
                }
            });
            row.addView(update);
        } else if (it.installed && it.release != null) {
            row.addView(Ui.pill(this, "محدّث", Ui.OK_TINT, Ui.OK));
        } else if (it.app.localOnly() && it.installed) {
            row.addView(Ui.pill(this, "مثبت", Ui.OK_TINT, Ui.OK));
        } else if (it.installedUnreadable) {
            row.addView(Ui.pill(this, "تعذّر القراءة", 0xFFEFF1F4, Ui.FAINT));
        } else if (!it.installed) {
            row.addView(Ui.pill(this, "غير مثبت", 0xFFEFF1F4, Ui.FAINT));
        } else {
            row.addView(Ui.pill(this, it.noRelease() ? "لا مصدر" : "لم يُفحص", 0xFFEFF1F4, Ui.FAINT));
        }

        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, DetailActivity.class);
                i.putExtra("pkg", it.app.pkg);
                startActivity(i);
            }
        });
        return row;
    }

    /** The answer stays on screen with the age it really has, so it never reads as fresh. */
    private String subtitleFor(Store.Item it) {
        String base = subtitleBase(it);
        if (!it.app.localOnly() && it.error == null && it.checkedAt > 0
                && System.currentTimeMillis() - it.checkedAt > Store.interval()) {
            // Kept on one piece, so a narrow row moves the whole age to its own line.
            base = base + " · قبل\u00A0" + Fmt.agoShort(it.checkedAt).replace(" ", "\u00A0");
        }
        return base;
    }

    private String subtitleBase(Store.Item it) {
        if (it.app.localOnly() && it.installed) return "الإصدار " + it.installedName;
        if (it.installedUnreadable) {
            return it.release != null ? "تعذّر قراءة النسخة المثبتة · الأحدث " + it.release.version
                    : "تعذّر قراءة النسخة المثبتة";
        }
        String prefix = it.installed ? "الإصدار " + it.installedName : "غير مثبت";
        if (it.error != null) return prefix + " · " + it.problemText()
                + (it.release != null ? " آخر إصدار معروف: " + it.release.version + "." : "")
                + (it.nextRequest() > System.currentTimeMillis() ? " " + it.waitText(this) : "");
        if (!it.checked) return prefix + " · لم يُفحص المصدر بعد";
        if (it.hasUpdate()) {
            String size = it.release.size > 0 ? " · " + Fmt.bytes(it.release.size) : "";
            return "المثبت " + it.installedName + " · الجديد " + it.release.version + size;
        }
        if (it.installed && it.release != null) return "الإصدار " + it.installedName + " · محدّث";
        if (!it.installed && it.release != null) return "غير مثبت · الأحدث " + it.release.version;
        if (!it.installed) return "غير مثبت · لا يوجد إصدار منشور";
        return "الإصدار " + it.installedName + " · لا يوجد إصدار منشور بعد";
    }
}
