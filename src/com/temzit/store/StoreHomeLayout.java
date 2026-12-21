package com.temzit.store;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ScrollView;

/** Layers the full-height scrolling page and its independently measured floating navigation. */
final class StoreHomeLayout extends FrameLayout {
    private final View page;
    private final ScrollView list;
    private final FloatingNavigation bar;
    private final int side, gap, headerPadding;
    private final LayoutParams floating;

    StoreHomeLayout(Context context, View page, ScrollView list, FloatingNavigation bar) {
        super(context);
        this.page = page;
        this.list = list;
        this.bar = bar;
        side = Ui.dp(context, 16);
        gap = Ui.dp(context, 12);
        headerPadding = Ui.statusBarHeight(context);
        setBackgroundColor(Ui.BG);
        setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        page.setPadding(0, headerPadding, 0, 0);
        addView(page, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        floating = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        floating.setMargins(side, 0, side, gap);
        addView(bar, floating); // Last child draws and receives taps first, without elevation.
        setOnApplyWindowInsetsListener(new OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View view, WindowInsets insets) {
                applySafeArea(insets);
                return insets;
            }
        });
    }

    @SuppressWarnings("deprecation") private void applySafeArea(WindowInsets insets) {
        int left, top, right, bottom;
        if (Build.VERSION.SDK_INT >= 30) {
            Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            left = safe.left; top = safe.top; right = safe.right; bottom = safe.bottom;
        } else {
            left = insets.getSystemWindowInsetLeft(); top = insets.getSystemWindowInsetTop();
            right = insets.getSystemWindowInsetRight(); bottom = insets.getSystemWindowInsetBottom();
        }
        page.setPadding(left, headerPadding + top, right, 0);
        if (floating.leftMargin != side + left || floating.rightMargin != side + right
                || floating.bottomMargin != gap + bottom) {
            floating.setMargins(side + left, 0, side + right, gap + bottom);
            bar.setLayoutParams(floating);
        }
    }

    @Override protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        if (child == bar && bar.getVisibility() == VISIBLE) bar.drawShadow(canvas);
        return super.drawChild(canvas, child, drawingTime);
    }

    @Override protected void onMeasure(int width, int height) {
        measureChildWithMargins(bar, width, 0, height, 0);
        int endClearance = bar.getMeasuredHeight() + floating.bottomMargin;
        if (list.getPaddingBottom() != endClearance) list.setPadding(0, 0, 0, endClearance);
        // The padding is scroll range, not a painted spacer or a viewport clip.
        super.onMeasure(width, height);
    }
}
