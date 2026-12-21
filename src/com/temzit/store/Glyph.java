package com.temzit.store;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Vector glyphs drawn in code, so the app carries no image assets. */
public class Glyph extends View {

    private final String kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;

    public Glyph(Context c, String kind, int color, int sizePx) {
        super(c);
        this.kind = kind;
        this.size = sizePx;
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.6f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        fill.setColor(color);
        fill.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas cv) {
        cv.save();
        cv.scale(size / 48f, size / 48f);
        RectF r = new RectF();
        switch (kind) {
            case "grid":
                for (int x : new int[]{6, 28}) for (int y : new int[]{6, 28}) {
                    r.set(x, y, x + 14, y + 14);
                    cv.drawRoundRect(r, 5, 5, p);
                }
                break;
            case "download": {
                p.setStrokeWidth(3f);
                double a = Math.toRadians(-35);
                float px = 24 + 18f * (float) Math.cos(a);
                float py = 24 + 18f * (float) Math.sin(a);
                float tx = (float) -Math.sin(a), ty = (float) Math.cos(a);
                float nx = -ty, ny = tx;
                r.set(6f, 6f, 42f, 42f);
                cv.drawArc(r, -35f, 290f, false, p);
                // The head sits at the arc's end and points into the circle, toward its centre.
                // Its base is spread along the tangent, its apex pushed inward along the radius.
                float rx = (float) Math.cos(a), ry = (float) Math.sin(a);
                Path head = new Path();
                head.moveTo(px - rx * 7.5f, py - ry * 7.5f);
                head.lineTo(px + rx * 1.2f + tx * 5.4f, py + ry * 1.2f + ty * 5.4f);
                head.lineTo(px + rx * 1.2f - tx * 5.4f, py + ry * 1.2f - ty * 5.4f);
                head.close();
                cv.drawPath(head, fill);
                break;
            }
            case "gear":
                cv.drawCircle(24, 24, 7, p);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45);
                    cv.drawLine(24 + (float) (Math.cos(a) * 12), 24 + (float) (Math.sin(a) * 12),
                            24 + (float) (Math.cos(a) * 18), 24 + (float) (Math.sin(a) * 18), p);
                }
                break;
            case "refresh":
                r.set(6, 6, 42, 42);
                cv.drawArc(r, -60, 290, false, p);
                cv.drawLine(36, 4, 36, 14, p);
                cv.drawLine(36, 14, 26, 14, p);
                break;
            case "check":
                p.setStrokeWidth(3.4f);
                cv.drawLine(10, 25, 19, 34, p);
                cv.drawLine(19, 34, 38, 15, p);
                break;
            case "close":
                p.setStrokeWidth(3.4f);
                cv.drawLine(14, 14, 34, 34, p);
                cv.drawLine(34, 14, 14, 34, p);
                break;
            case "back":
                p.setStrokeWidth(3f);
                cv.drawLine(21, 12, 33, 24, p);
                cv.drawLine(33, 24, 21, 36, p);
                break;
            case "book":
                r.set(11, 6, 37, 42);
                cv.drawRoundRect(r, 7, 7, p);
                cv.drawLine(18, 6, 18, 42, p);
                cv.drawLine(24, 17, 32, 17, p);
                cv.drawLine(24, 25, 32, 25, p);
                break;
            case "cal":
                r.set(5, 9, 43, 44);
                cv.drawRoundRect(r, 7, 7, p);
                cv.drawLine(5, 20, 43, 20, p);
                cv.drawLine(15, 4, 15, 13, p);
                cv.drawLine(33, 4, 33, 13, p);
                break;
            case "clock":
                cv.drawCircle(24, 24, 19, p);
                cv.drawLine(24, 13, 24, 25, p);
                cv.drawLine(24, 25, 32, 30, p);
                break;
            case "doc":
                path(cv, "M12,4 L28,4 L36,12 L36,44 L12,44 Z");
                cv.drawLine(28, 4, 28, 12, p);
                cv.drawLine(28, 12, 36, 12, p);
                cv.drawLine(18, 24, 30, 24, p);
                cv.drawLine(18, 32, 30, 32, p);
                break;
            case "moon": {
                Path a = new Path();
                a.addCircle(24, 24, 18, Path.Direction.CW);
                Path b = new Path();
                b.addCircle(33, 16, 15, Path.Direction.CW);
                a.op(b, Path.Op.DIFFERENCE);
                cv.drawPath(a, p);
                cv.drawLine(37, 30, 37, 38, p);
                cv.drawLine(33, 34, 41, 34, p);
                break;
            }
            case "note":
                r.set(8, 6, 40, 44);
                cv.drawRoundRect(r, 7, 7, p);
                cv.drawLine(16, 18, 32, 18, p);
                cv.drawLine(16, 27, 32, 27, p);
                cv.drawLine(16, 36, 25, 36, p);
                break;
            case "mic":
                r.set(18, 5, 30, 29);
                cv.drawRoundRect(r, 6, 6, p);
                r.set(11, 18, 37, 40);
                cv.drawArc(r, 0, 180, false, p);
                cv.drawLine(24, 35, 24, 43, p);
                break;
            case "shield":
                path(cv, "M24,4 L40,10 L40,23 L24,42 L8,23 L8,10 Z");
                cv.drawLine(17, 24, 22, 29, p);
                cv.drawLine(22, 29, 32, 19, p);
                break;
            case "photo":
                r.set(5, 9, 43, 39);
                cv.drawRoundRect(r, 7, 7, p);
                cv.drawCircle(16, 20, 4, fill);
                cv.drawLine(8, 36, 19, 25, p);
                cv.drawLine(19, 25, 27, 33, p);
                cv.drawLine(27, 33, 32, 28, p);
                cv.drawLine(32, 28, 40, 36, p);
                break;
            case "calc":
                r.set(9, 5, 39, 43);
                cv.drawRoundRect(r, 7, 7, p);
                r.set(15, 11, 33, 19);
                cv.drawRoundRect(r, 3, 3, p);
                for (int y : new int[]{27, 35}) for (int x : new int[]{17, 24, 31}) cv.drawCircle(x, y, 2.4f, fill);
                break;
            case "music":
                cv.drawCircle(13, 35, 6, p);
                cv.drawCircle(33, 31, 6, p);
                cv.drawLine(19, 35, 19, 12, p);
                cv.drawLine(19, 12, 39, 8, p);
                cv.drawLine(39, 8, 39, 31, p);
                break;
            case "level":
                cv.drawCircle(24, 24, 17, p);
                cv.drawLine(8, 24, 40, 24, p);
                cv.drawCircle(24, 24, 5, fill);
                break;
            case "globe":
                cv.drawCircle(24, 24, 19, p);
                cv.drawLine(5, 24, 43, 24, p);
                r.set(15, 5, 33, 43);
                cv.drawArc(r, 90, 180, false, p);
                r.set(15, 5, 33, 43);
                cv.drawArc(r, 270, 180, false, p);
                break;
            case "warning":
                path(cv, "M24,6 L43,40 L5,40 Z");
                cv.drawLine(24, 18, 24, 29, p);
                cv.drawCircle(24, 34.5f, 1.6f, fill);
                break;
            default:
                cv.drawCircle(24, 24, 16, p);
        }
        cv.restore();
    }

    private void path(Canvas cv, String d) {
        Path path = new Path();
        String[] parts = d.trim().split(" ");
        boolean first = true;
        for (String part : parts) {
            if (part.equals("Z")) { path.close(); continue; }
            part = part.replaceAll("^[A-Za-z]+", "");
            if (part.isEmpty()) continue;
            String[] xy = part.split(",");
            float x = Float.parseFloat(xy[0]);
            float y = Float.parseFloat(xy[1]);
            if (first) { path.moveTo(x, y); first = false; } else path.lineTo(x, y);
        }
        cv.drawPath(path, p);
    }
}
