package com.temzit.store;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small helpers for building the interface in code. */
public final class Ui {

    /**
     * The palette. It is filled by use(Context) at the start of every screen, from the theme he
     * chose in الإعدادات, so the same drawing code paints light or dark.
     */
    public static int BG = 0xFFF2F4F7;
    public static int SURFACE = 0xFFFFFFFF;
    public static int INK = 0xFF141B2D;
    public static int MUTED = 0xFF6B7A88;
    public static int SUB = 0xFF78868F;
    public static int FAINT = 0xFF8A97A3;
    public static int PRIMARY = 0xFF2A4CD8;
    public static int PRIMARY_TINT = 0xFFEDF0F8;
    public static int OK = 0xFF17855B;
    public static int OK_TINT = 0xFFE7F4EE;
    public static int WARN = 0xFFB26A0C;
    public static int WARN_TINT = 0xFFFDF0DC;
    public static int DANGER = 0xFFC0392B;
    public static int DANGER_TINT = 0xFFFBEAE7;
    public static int LINE = 0xFFEEF1F5;
    /** Body copy inside a card, one step softer than the title. */
    public static int BODY = 0xFF3A4653;
    /** A neutral chip: the grey pill, a disabled button, a placeholder circle. */
    public static int CHIP = 0xFFEFF1F4;
    /** The floating bottom bar and the pill inside it. */
    public static int NAV = 0xFFE9EFFF;
    public static int NAV_PILL = 0xFFDCE6FF;
    /** The count badge on the bar. */
    public static int BADGE = 0xFFE4632A;

    private static boolean dark = false;

    public static boolean dark() { return dark; }

    /** Picks the palette for this screen: his choice in الإعدادات, or the system's. */
    public static void use(android.content.Context c) {
        String mode = Store.theme(c);
        boolean night = mode.equals("dark") || (mode.equals("auto") && systemIsNight(c));
        dark = night;
        if (night) {
            BG = 0xFF0B0C0E;
            SURFACE = 0xFF17181B;
            INK = 0xFFEDEBE6;
            MUTED = 0xFF95938E;
            SUB = 0xFF8C8A85;
            FAINT = 0xFF6E6C68;
            PRIMARY = 0xFF3F5FE8;
            PRIMARY_TINT = 0xFF1C2130;
            OK = 0xFF57C88F;
            OK_TINT = 0xFF152B20;
            WARN = 0xFFD9A25E;
            WARN_TINT = 0xFF2E2415;
            DANGER = 0xFFE0796C;
            DANGER_TINT = 0xFF331A17;
            LINE = 0xFF26272B;
            BODY = 0xFFC3C1BB;
            CHIP = 0xFF232427;
            NAV = 0xFF15161A;
            NAV_PILL = 0xFF23283A;
            BADGE = 0xFFF07A45;
        } else {
            BG = 0xFFF2F4F7;
            SURFACE = 0xFFFFFFFF;
            INK = 0xFF141B2D;
            MUTED = 0xFF6B7A88;
            SUB = 0xFF78868F;
            FAINT = 0xFF8A97A3;
            PRIMARY = 0xFF2A4CD8;
            PRIMARY_TINT = 0xFFEDF0F8;
            OK = 0xFF17855B;
            OK_TINT = 0xFFE7F4EE;
            WARN = 0xFFB26A0C;
            WARN_TINT = 0xFFFDF0DC;
            DANGER = 0xFFC0392B;
            DANGER_TINT = 0xFFFBEAE7;
            LINE = 0xFFEEF1F5;
            BODY = 0xFF3A4653;
            CHIP = 0xFFEFF1F4;
            NAV = 0xFFE9EFFF;
            NAV_PILL = 0xFFDCE6FF;
            BADGE = 0xFFE4632A;
        }
    }

    public static boolean systemIsNight(android.content.Context c) {
        int mode = c.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return mode == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    /**
     * An app's own pastel tile, kept in dark mode too: its hue survives, its brightness does not,
     * so a grid of tiles never glares on a dark page.
     */
    public static int tile(int pastel, int accent) {
        if (!dark) return pastel;
        int r = (int) (((accent >> 16) & 0xFF) * 0.26f + 0x17 * 0.74f);
        int g = (int) (((accent >> 8) & 0xFF) * 0.26f + 0x18 * 0.74f);
        int b = (int) ((accent & 0xFF) * 0.26f + 0x1B * 0.74f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** An app's own accent, lifted so its glyph still reads on a dark tile. */
    public static int tileFg(int argb) {
        if (!dark) return argb;
        int r = (int) (((argb >> 16) & 0xFF) * 0.55f + 255 * 0.45f);
        int g = (int) (((argb >> 8) & 0xFF) * 0.55f + 255 * 0.45f);
        int b = (int) ((argb & 0xFF) * 0.55f + 255 * 0.45f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private Ui() {}

    /** Page colour behind both system bars, light icons, no divider, no contrast scrim. */
    public static void paintSystemBars(android.app.Activity a) {
        paintSystemBars(a, false);
    }

    public static void paintSystemBars(android.app.Activity a, boolean transparentNavigation) {
        android.view.Window w = a.getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(transparentNavigation ? android.graphics.Color.TRANSPARENT : BG);
        if (android.os.Build.VERSION.SDK_INT >= 29) w.setNavigationBarContrastEnforced(false);
        if (android.os.Build.VERSION.SDK_INT >= 28) w.setNavigationBarDividerColor(android.graphics.Color.TRANSPARENT);
        try {
            android.view.View d = w.getDecorView();
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.view.WindowInsetsController c = d.getWindowInsetsController();
                if (c != null) {
                    int light = dark ? 0 : (android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                    c.setSystemBarsAppearance(light, android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                }
            } else {
                d.setSystemUiVisibility(dark ? 0 : (android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        | android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
            }
        } catch (Throwable ignored) { }
    }

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public static GradientDrawable shape(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable outline(int color, float radiusDp, int strokeColor, float strokeDp, Context c) {
        GradientDrawable d = shape(color, radiusDp, c);
        d.setStroke(dp(c, strokeDp), strokeColor);
        return d;
    }

    public static RippleDrawable ripple(Context c, GradientDrawable base) {
        return new RippleDrawable(ColorStateList.valueOf(0x222A4CD8), base, null);
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setIncludeFontPadding(false);
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
        return t;
    }

    /** Draws a launcher icon into exactly this view's bounds, never outside them. */
    public static View iconView(Context c, android.graphics.drawable.Drawable d) {
        return new IconView(c, d);
    }

    private static final class IconView extends View {
        private final android.graphics.drawable.Drawable d;
        IconView(Context c, android.graphics.drawable.Drawable d) { super(c); this.d = d; }
        @Override protected void onDraw(android.graphics.Canvas cv) {
            int w = getWidth(), h = getHeight();
            if (d == null || w <= 0 || h <= 0) return;
            int saved = cv.save();
            try {
                cv.clipRect(0, 0, w, h);
                d.setBounds(0, 0, w, h);
                d.draw(cv);
            } finally {
                cv.restoreToCount(saved);
            }
        }
    }

    /** Clips the view and everything it draws to its own rounded shape. */
    public static void clipRounded(final View v, final float radiusDp, final Context c) {
        v.setClipToOutline(true);
        v.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View view, android.graphics.Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(c, radiusDp));
            }
        });
    }

    public static LinearLayout h(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout v(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return l;
    }

    public static LinearLayout card(Context c, float radiusDp, int color) {
        LinearLayout l = v(c);
        l.setBackground(shape(color, radiusDp, c));
        l.setElevation(dp(c, 1.5f));
        return l;
    }

    public static LinearLayout hcard(Context c, float radiusDp, int color) {
        LinearLayout l = h(c);
        l.setBackground(shape(color, radiusDp, c));
        l.setElevation(dp(c, 1.5f));
        return l;
    }

    public static void pad(View v, Context c, float l, float t, float r, float b) {
        v.setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpW(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static View spacer(Context c, int heightDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, heightDp)));
        return v;
    }

    /** A filled pill used for update states. */
    public static TextView pill(Context c, String s, int bg, int fg) {
        TextView t = text(c, s, 11.5f, fg, true);
        t.setBackground(shape(bg, 9, c));
        pad(t, c, 11, 5, 11, 5);
        return t;
    }

    /** The main call-to-action button. */
    public static TextView button(Context c, String s, int bg, int fg, boolean big) {
        TextView t = text(c, s, big ? 15f : 13.5f, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(ripple(c, shape(bg, big ? 13 : 11, c)));
        pad(t, c, 18, big ? 13 : 10, 18, big ? 13 : 10);
        t.setClickable(true);
        return t;
    }

    public static int statusBarHeight(Context c) {
        int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? c.getResources().getDimensionPixelSize(id) : dp(c, 24);
    }
}
