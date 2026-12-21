package com.temzit.store;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The surface and controls for the floating home navigation. */
final class FloatingNavigation extends LinearLayout {
    private final FrameLayout updates;
    private int count = -1;
    private final int cornerRadius;
    private final int shadowRadius;
    private Bitmap shadow;

    FloatingNavigation(Context context, OnClickListener apps, OnClickListener onUpdates,
                       OnClickListener settings) {
        super(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        setMinimumHeight(Ui.dp(context, 62));
        Ui.pad(this, context, 6, 6, 6, 6);
        cornerRadius = Ui.dp(context, 22);
        shadowRadius = Ui.dp(context, 7);
        setBackground(Ui.shape(0xFFE9EFFF, 22, context));
        setClickable(true);
        FrameLayout appsTab = tab(VectorIcon.CATEGORY, "التطبيقات", true, 0);
        appsTab.setOnClickListener(apps);
        addView(appsTab, tabLayout());
        updates = new FrameLayout(context);
        updates.setMinimumHeight(Ui.dp(context, 48));
        updates.setOnClickListener(onUpdates);
        addView(updates, tabLayout());
        setUpdateCount(0);
        FrameLayout settingsTab = tab(VectorIcon.SETTINGS, "الإعدادات", false, 0);
        settingsTab.setOnClickListener(settings);
        addView(settingsTab, tabLayout());
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        shadow = null;
    }

    /** Paint the mask in parent coordinates without changing the view's bounds or hit area. */
    void drawShadow(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        int bleed = shadowRadius * 3;
        if (shadow == null) {
            shadow = Bitmap.createBitmap(w + 2 * bleed, h + 2 * bleed, Bitmap.Config.ARGB_8888);
            Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
            shade.setColor(0x28334B75);
            shade.setMaskFilter(new BlurMaskFilter(shadowRadius, BlurMaskFilter.Blur.NORMAL));
            new Canvas(shadow).drawRoundRect(bleed, bleed, bleed + w, bleed + h,
                    cornerRadius, cornerRadius, shade);
        }
        canvas.drawBitmap(shadow, getLeft() - bleed + getTranslationX(),
                getTop() - bleed + getTranslationY(), null);
    }

    private LayoutParams tabLayout() { return new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f); }

    void setUpdateCount(int value) {
        if (value == count) return;
        count = value;
        updates.removeAllViews();
        updates.addView(tab(VectorIcon.REFRESH, "التحديثات", false, count));
    }

    private FrameLayout tab(String glyph, String label, boolean active, int count) {
        FrameLayout cell = new FrameLayout(getContext());
        cell.setMinimumHeight(Ui.dp(getContext(), 48));
        cell.setClipChildren(false);

        LinearLayout pill = Ui.v(getContext());
        pill.setGravity(Gravity.CENTER);
        pill.setClipChildren(false);
        if (active) {
            pill.setBackground(Ui.shape(0xFFDCE6FF, 19, getContext()));
            pill.setPadding(Ui.dp(getContext(), 12), Ui.dp(getContext(), 4), Ui.dp(getContext(), 12), Ui.dp(getContext(), 4));
        }

        FrameLayout iconWrap = new FrameLayout(getContext());
        FrameLayout.LayoutParams gp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.gravity = Gravity.CENTER;
        iconWrap.addView(new VectorIcon(getContext(), glyph, active ? Ui.PRIMARY : Ui.FAINT, Ui.dp(getContext(), 21)), gp);
        if (count > 0) {
            TextView num = Ui.text(getContext(), String.valueOf(count), 9.5f, Color.WHITE, true);
            num.setGravity(Gravity.CENTER);
            // The ring is the bar's own colour: the icon's stroke stops cleanly at the badge.
            num.setBackground(Ui.outline(0xFFE4632A, 8, 0xFFE9EFFF, 1.6f, getContext()));
            FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(Ui.dp(getContext(), 15), Ui.dp(getContext(), 15));
            np.gravity = Gravity.TOP | Gravity.START;
            np.topMargin = Ui.dp(getContext(), -1.5f);
            np.rightMargin = Ui.dp(getContext(), -5);
            iconWrap.addView(num, np);
        }
        iconWrap.setClipChildren(false);
        setClipChildren(false);
        setClipToPadding(false);
        pill.addView(iconWrap, new LinearLayout.LayoutParams(Ui.dp(getContext(), 26), Ui.dp(getContext(), 24)));

        TextView l = Ui.text(getContext(), label, 10.5f, active ? Ui.PRIMARY : Ui.FAINT, active);
        l.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(getContext(), 2);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        pill.addView(l, lp);

        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.gravity = Gravity.CENTER;
        cell.addView(pill, cp);
        return cell;
    }
}
