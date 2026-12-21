package com.temzit.store;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Icons drawn straight from the supplied SVG path data: 24x24 viewBox, stroke 1.5,
 * round caps and joins, no fill. The drawing is never redrawn or rescaled by hand,
 * only the view size changes.
 */
public class VectorIcon extends View {

    public static final String CATEGORY = "category";
    public static final String REFRESH = "refresh";
    public static final String SETTINGS = "settings";

    private static final String[] CATEGORY_D = {
            "M4 4h6v6h-6l0 -6",
            "M14 4h6v6h-6l0 -6",
            "M4 14h6v6h-6l0 -6",
            "M14 17a3 3 0 1 0 6 0a3 3 0 1 0 -6 0"
    };

    private static final String[] REFRESH_D = {
            "M20 11a8.1 8.1 0 0 0 -15.5 -2m-.5 -4v4h4",
            "M4 13a8.1 8.1 0 0 0 15.5 2m.5 4v-4h-4"
    };

    private static final String[] SETTINGS_D = {
            "M10.325 4.317c.426 -1.756 2.924 -1.756 3.35 0a1.724 1.724 0 0 0 2.573 1.066"
                    + "c1.543 -.94 3.31 .826 2.37 2.37a1.724 1.724 0 0 0 1.065 2.572"
                    + "c1.756 .426 1.756 2.924 0 3.35a1.724 1.724 0 0 0 -1.066 2.573"
                    + "c.94 1.543 -.826 3.31 -2.37 2.37a1.724 1.724 0 0 0 -2.572 1.065"
                    + "c-.426 1.756 -2.924 1.756 -3.35 0a1.724 1.724 0 0 0 -2.573 -1.066"
                    + "c-1.543 .94 -3.31 -.826 -2.37 -2.37a1.724 1.724 0 0 0 -1.065 -2.572"
                    + "c-1.756 -.426 -1.756 -2.924 0 -3.35a1.724 1.724 0 0 0 1.066 -2.573"
                    + "c-.94 -1.543 .826 -3.31 2.37 -2.37c1 .608 2.296 .07 2.572 -1.065",
            "M9 12a3 3 0 1 0 6 0a3 3 0 0 0 -6 0"
    };

    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] paths;
    private final int size;

    public VectorIcon(Context c, String kind, int color, int sizePx) {
        super(c);
        this.size = sizePx;
        stroke.setColor(color);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.5f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        String[] d = data(kind);
        paths = new Path[d.length];
        for (int i = 0; i < d.length; i++) paths[i] = parse(d[i]);
    }

    static String[] data(String kind) {
        if (CATEGORY.equals(kind)) return CATEGORY_D;
        if (REFRESH.equals(kind)) return REFRESH_D;
        if (SETTINGS.equals(kind)) return SETTINGS_D;
        return CATEGORY_D;
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas cv) {
        cv.save();
        cv.scale(size / 24f, size / 24f);
        for (Path path : paths) cv.drawPath(path, stroke);
        cv.restore();
    }

    // ---- SVG path data ----

    private static List<Object> tokenize(String d) {
        List<Object> out = new ArrayList<Object>();
        int i = 0, n = d.length();
        while (i < n) {
            char ch = d.charAt(i);
            if (Character.isLetter(ch)) {
                out.add(Character.valueOf(ch));
                i++;
            } else if (ch == '-' || ch == '+' || ch == '.' || (ch >= '0' && ch <= '9')) {
                int start = i;
                if (ch == '-' || ch == '+') i++;
                while (i < n && ((d.charAt(i) >= '0' && d.charAt(i) <= '9') || d.charAt(i) == '.')) i++;
                if (i < n && (d.charAt(i) == 'e' || d.charAt(i) == 'E')) {
                    i++;
                    if (i < n && (d.charAt(i) == '-' || d.charAt(i) == '+')) i++;
                    while (i < n && d.charAt(i) >= '0' && d.charAt(i) <= '9') i++;
                }
                out.add(Float.valueOf(Float.parseFloat(d.substring(start, i))));
            } else {
                i++;
            }
        }
        return out;
    }

    static Path parse(String d) {
        Path p = new Path();
        List<Object> t = tokenize(d);
        float x = 0, y = 0, sx = 0, sy = 0, cx2 = 0, cy2 = 0;
        char cmd = 0;
        int i = 0;
        while (i < t.size()) {
            Object tok = t.get(i);
            if (tok instanceof Character) {
                cmd = ((Character) tok).charValue();
                i++;
                if (cmd == 'Z' || cmd == 'z') {
                    p.close();
                    x = sx;
                    y = sy;
                    continue;
                }
            } else if (cmd == 0) {
                return p;
            }
            boolean rel = Character.isLowerCase(cmd);
            switch (Character.toUpperCase(cmd)) {
                case 'M': {
                    float nx = num(t, i++), ny = num(t, i++);
                    if (rel) { nx += x; ny += y; }
                    x = nx; y = ny; sx = x; sy = y;
                    p.moveTo(x, y);
                    cmd = rel ? 'l' : 'L';
                    break;
                }
                case 'L': {
                    float nx = num(t, i++), ny = num(t, i++);
                    if (rel) { nx += x; ny += y; }
                    x = nx; y = ny;
                    p.lineTo(x, y);
                    break;
                }
                case 'H': {
                    float nx = num(t, i++);
                    if (rel) nx += x;
                    x = nx;
                    p.lineTo(x, y);
                    break;
                }
                case 'V': {
                    float ny = num(t, i++);
                    if (rel) ny += y;
                    y = ny;
                    p.lineTo(x, y);
                    break;
                }
                case 'C': {
                    float x1 = num(t, i++), y1 = num(t, i++);
                    float x2 = num(t, i++), y2 = num(t, i++);
                    float nx = num(t, i++), ny = num(t, i++);
                    if (rel) { x1 += x; y1 += y; x2 += x; y2 += y; nx += x; ny += y; }
                    p.cubicTo(x1, y1, x2, y2, nx, ny);
                    cx2 = x2; cy2 = y2;
                    x = nx; y = ny;
                    break;
                }
                case 'S': {
                    float x1 = 2 * x - cx2, y1 = 2 * y - cy2;
                    float x2 = num(t, i++), y2 = num(t, i++);
                    float nx = num(t, i++), ny = num(t, i++);
                    if (rel) { x2 += x; y2 += y; nx += x; ny += y; }
                    p.cubicTo(x1, y1, x2, y2, nx, ny);
                    cx2 = x2; cy2 = y2;
                    x = nx; y = ny;
                    break;
                }
                case 'Q': {
                    float x1 = num(t, i++), y1 = num(t, i++);
                    float nx = num(t, i++), ny = num(t, i++);
                    if (rel) { x1 += x; y1 += y; nx += x; ny += y; }
                    p.quadTo(x1, y1, nx, ny);
                    cx2 = x1; cy2 = y1;
                    x = nx; y = ny;
                    break;
                }
                case 'A': {
                    float rx = num(t, i++), ry = num(t, i++), rot = num(t, i++);
                    float laf = num(t, i++), sf = num(t, i++);
                    float nx = num(t, i++), ny = num(t, i++);
                    if (rel) { nx += x; ny += y; }
                    arcTo(p, x, y, rx, ry, rot, laf != 0, sf != 0, nx, ny);
                    x = nx; y = ny;
                    cx2 = x; cy2 = y;
                    break;
                }
                default:
                    return p;
            }
        }
        return p;
    }

    private static float num(List<Object> t, int i) {
        Object o = t.get(i);
        return o instanceof Float ? ((Float) o).floatValue() : 0f;
    }

    /** Endpoint arc parameters to cubic segments, as SVG defines them. */
    private static void arcTo(Path p, float x0, float y0, float rx, float ry, float rotDeg,
                              boolean largeArc, boolean sweep, float x, float y) {
        if (rx == 0 || ry == 0) {
            p.lineTo(x, y);
            return;
        }
        double phi = Math.toRadians(rotDeg);
        double cosPhi = Math.cos(phi), sinPhi = Math.sin(phi);
        double dx2 = (x0 - x) / 2.0, dy2 = (y0 - y) / 2.0;
        double x1p = cosPhi * dx2 + sinPhi * dy2;
        double y1p = -sinPhi * dx2 + cosPhi * dy2;
        double rx2 = (double) rx * rx, ry2 = (double) ry * ry;
        double lambda = (x1p * x1p) / rx2 + (y1p * y1p) / ry2;
        if (lambda > 1) {
            double s = Math.sqrt(lambda);
            rx = (float) (rx * s);
            ry = (float) (ry * s);
            rx2 = (double) rx * rx;
            ry2 = (double) ry * ry;
        }
        double sign = (largeArc != sweep) ? 1 : -1;
        double num = rx2 * ry2 - rx2 * y1p * y1p - ry2 * x1p * x1p;
        double den = rx2 * y1p * y1p + ry2 * x1p * x1p;
        double co = den == 0 ? 0 : sign * Math.sqrt(Math.max(0, num / den));
        double cxp = co * (rx * y1p / ry);
        double cyp = co * (-ry * x1p / rx);
        double ccx = cosPhi * cxp - sinPhi * cyp + (x0 + x) / 2.0;
        double ccy = sinPhi * cxp + cosPhi * cyp + (y0 + y) / 2.0;
        double ux = (x1p - cxp) / rx, uy = (y1p - cyp) / ry;
        double vx = (-x1p - cxp) / rx, vy = (-y1p - cyp) / ry;
        double theta1 = Math.atan2(uy, ux);
        double dtheta = Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy);
        if (!sweep && dtheta > 0) dtheta -= 2 * Math.PI;
        if (sweep && dtheta < 0) dtheta += 2 * Math.PI;
        int segs = Math.max(1, (int) Math.ceil(Math.abs(dtheta) / (Math.PI / 2)));
        double delta = dtheta / segs;
        double k = 4.0 / 3.0 * Math.tan(delta / 4);
        double th = theta1;
        for (int s = 0; s < segs; s++) {
            double cos1 = Math.cos(th), sin1 = Math.sin(th);
            double th2 = th + delta;
            double cos2 = Math.cos(th2), sin2 = Math.sin(th2);
            double e1x = ccx + rx * cosPhi * cos1 - ry * sinPhi * sin1;
            double e1y = ccy + rx * sinPhi * cos1 + ry * cosPhi * sin1;
            double e2x = ccx + rx * cosPhi * cos2 - ry * sinPhi * sin2;
            double e2y = ccy + rx * sinPhi * cos2 + ry * cosPhi * sin2;
            double d1x = -rx * cosPhi * sin1 - ry * sinPhi * cos1;
            double d1y = -rx * sinPhi * sin1 + ry * cosPhi * cos1;
            double d2x = -rx * cosPhi * sin2 - ry * sinPhi * cos2;
            double d2y = -rx * sinPhi * sin2 + ry * cosPhi * cos2;
            p.cubicTo((float) (e1x + k * d1x), (float) (e1y + k * d1y),
                    (float) (e2x - k * d2x), (float) (e2y - k * d2y),
                    (float) e2x, (float) e2y);
            th = th2;
        }
    }
}
