package com.yg.lightread;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

public class Icons extends Drawable {

    public static final int BACK = 0;
    public static final int CHEVRON = 1;
    public static final int SEARCH = 2;
    public static final int BOOK = 3;
    public static final int COMPASS = 4;
    public static final int PERSON = 5;
    public static final int MORE = 6;
    public static final int PLUS = 7;
    public static final int TRASH = 8;
    public static final int LIST = 9;
    public static final int FONT = 10;
    public static final int SUN = 11;
    public static final int MOON = 12;
    public static final int CHECK = 13;
    public static final int CLOSE = 14;
    public static final int DOWNLOAD = 15;
    public static final int STAR = 16;
    public static final int REFRESH = 17;
    public static final int GRID = 18;
    public static final int GLOBE = 19;
    public static final int KEY = 20;
    public static final int SIGNAL = 21;
    public static final int SHIELD = 22;
    public static final int LINK = 23;
    public static final int WARN = 24;

    private final int glyph;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int color;

    public Icons(int g, int c) {
        glyph = g;
        color = c;
        paint.setColor(c);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.9f);
    }

    public static Icons of(int glyph, int color) { return new Icons(glyph, color); }

    public void setTintColor(int c) { color = c; paint.setColor(c); invalidateSelf(); }

    public int getTintColor() { return color; }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        float s = Math.min(b.width(), b.height()) / 24f;
        canvas.save();
        canvas.translate(b.left + (b.width() - 24f * s) / 2f, b.top + (b.height() - 24f * s) / 2f);
        canvas.scale(s, s);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.9f);
        paint.setColor(color);
        Path p = new Path();
        switch (glyph) {
            case BACK:
                p.moveTo(15.5f, 4.5f); p.lineTo(8f, 12f); p.lineTo(15.5f, 19.5f);
                canvas.drawPath(p, paint);
                break;
            case CHEVRON:
                paint.setStrokeWidth(2.1f);
                p.moveTo(9.5f, 5f); p.lineTo(16.5f, 12f); p.lineTo(9.5f, 19f);
                canvas.drawPath(p, paint);
                break;
            case SEARCH:
                canvas.drawCircle(10.8f, 10.8f, 6.6f, paint);
                p.moveTo(15.6f, 15.6f); p.lineTo(20.5f, 20.5f);
                canvas.drawPath(p, paint);
                break;
            case BOOK:
                p.addRoundRect(new RectF(5.5f, 3.5f, 18.5f, 20.5f), 2.4f, 2.4f, Path.Direction.CW);
                canvas.drawPath(p, paint);
                p.reset();
                p.moveTo(9.2f, 3.5f); p.lineTo(9.2f, 20.5f);
                canvas.drawPath(p, paint);
                break;
            case COMPASS:
                canvas.drawCircle(12f, 12f, 8.6f, paint);
                p.moveTo(15.8f, 8.2f); p.lineTo(13.4f, 13.4f); p.lineTo(8.2f, 15.8f); p.lineTo(10.6f, 10.6f); p.close();
                paint.setStyle(Paint.Style.FILL);
                canvas.drawPath(p, paint);
                break;
            case PERSON:
                canvas.drawCircle(12f, 8.4f, 3.9f, paint);
                p.moveTo(4.9f, 20.2f);
                p.cubicTo(4.9f, 16.1f, 8.1f, 13.9f, 12f, 13.9f);
                p.cubicTo(15.9f, 13.9f, 19.1f, 16.1f, 19.1f, 20.2f);
                canvas.drawPath(p, paint);
                break;
            case MORE:
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(5.5f, 12f, 1.55f, paint);
                canvas.drawCircle(12f, 12f, 1.55f, paint);
                canvas.drawCircle(18.5f, 12f, 1.55f, paint);
                break;
            case PLUS:
                paint.setStrokeWidth(2.1f);
                p.moveTo(12f, 5f); p.lineTo(12f, 19f);
                p.moveTo(5f, 12f); p.lineTo(19f, 12f);
                canvas.drawPath(p, paint);
                break;
            case TRASH:
                p.moveTo(4.5f, 6.8f); p.lineTo(19.5f, 6.8f);
                p.moveTo(9.4f, 6.8f); p.lineTo(9.4f, 4.4f); p.lineTo(14.6f, 4.4f); p.lineTo(14.6f, 6.8f);
                p.moveTo(6.6f, 6.8f); p.lineTo(7.6f, 20f); p.lineTo(16.4f, 20f); p.lineTo(17.4f, 6.8f);
                canvas.drawPath(p, paint);
                break;
            case LIST:
                paint.setStrokeWidth(1.9f);
                for (int i = 0; i < 3; i++) {
                    float y = 6.5f + i * 5.5f;
                    p.moveTo(3.8f, y); p.lineTo(4.0f, y);
                    p.moveTo(7.2f, y); p.lineTo(20.2f, y);
                }
                canvas.drawPath(p, paint);
                break;
            case FONT: {
                paint.setStyle(Paint.Style.FILL);
                paint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(19f);
                canvas.drawText("A", 12f, 18.6f, paint);
                paint.setTextAlign(Paint.Align.LEFT);
                paint.setTypeface(Typeface.DEFAULT);
                break;
            }
            case SUN:
                canvas.drawCircle(12f, 12f, 4.4f, paint);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4.0;
                    float x1 = (float) (12 + Math.cos(a) * 7.4), y1 = (float) (12 + Math.sin(a) * 7.4);
                    float x2 = (float) (12 + Math.cos(a) * 9.6), y2 = (float) (12 + Math.sin(a) * 9.6);
                    p.moveTo(x1, y1); p.lineTo(x2, y2);
                }
                canvas.drawPath(p, paint);
                break;
            case MOON:
                p.moveTo(15.6f, 3.4f);
                p.cubicTo(9.9f, 4.6f, 6.2f, 8.4f, 6.2f, 12.9f);
                p.cubicTo(6.2f, 17.6f, 10.1f, 21f, 14.8f, 21f);
                p.cubicTo(17.6f, 21f, 19.9f, 19.6f, 21f, 17.7f);
                p.cubicTo(14.4f, 17.2f, 10.4f, 11.8f, 11.7f, 6.6f);
                p.cubicTo(12.4f, 5.1f, 13.7f, 4.1f, 15.6f, 3.4f);
                p.close();
                paint.setStyle(Paint.Style.FILL);
                canvas.drawPath(p, paint);
                break;
            case CHECK:
                paint.setStrokeWidth(2.2f);
                p.moveTo(4.8f, 12.6f); p.lineTo(9.8f, 17.6f); p.lineTo(19.2f, 6.4f);
                canvas.drawPath(p, paint);
                break;
            case CLOSE:
                paint.setStrokeWidth(2.1f);
                p.moveTo(6f, 6f); p.lineTo(18f, 18f);
                p.moveTo(18f, 6f); p.lineTo(6f, 18f);
                canvas.drawPath(p, paint);
                break;
            case DOWNLOAD:
                p.moveTo(12f, 3.8f); p.lineTo(12f, 15.2f);
                p.moveTo(7.4f, 10.8f); p.lineTo(12f, 15.4f); p.lineTo(16.6f, 10.8f);
                p.moveTo(4.6f, 19.4f); p.lineTo(19.4f, 19.4f);
                canvas.drawPath(p, paint);
                break;
            case STAR:
                p.moveTo(12f, 3.4f);
                p.lineTo(14.7f, 9.1f); p.lineTo(21f, 9.9f); p.lineTo(16.4f, 14.3f);
                p.lineTo(17.6f, 20.6f); p.lineTo(12f, 17.5f); p.lineTo(6.4f, 20.6f);
                p.lineTo(7.6f, 14.3f); p.lineTo(3f, 9.9f); p.lineTo(9.3f, 9.1f);
                p.close();
                paint.setStyle(Paint.Style.FILL);
                canvas.drawPath(p, paint);
                break;
            case REFRESH:
                p.addArc(new RectF(4.6f, 4.6f, 19.4f, 19.4f), 40f, 280f);
                canvas.drawPath(p, paint);
                p.reset();
                p.moveTo(17.2f, 2.6f); p.lineTo(19.6f, 6.6f); p.lineTo(15.1f, 7.2f);
                canvas.drawPath(p, paint);
                break;
            case GRID:
                paint.setStrokeWidth(1.7f);
                for (int i = 0; i < 2; i++) {
                    for (int k = 0; k < 2; k++) {
                        p.addRoundRect(new RectF(4.5f + i * 8.2f, 4.5f + k * 8.2f, 11.5f + i * 8.2f, 11.5f + k * 8.2f), 1.8f, 1.8f, Path.Direction.CW);
                    }
                }
                canvas.drawPath(p, paint);
                break;
            case GLOBE:
                canvas.drawCircle(12f, 12f, 8.4f, paint);
                p.moveTo(3.6f, 12f); p.lineTo(20.4f, 12f);
                p.moveTo(12f, 3.6f);
                p.cubicTo(15.4f, 6.6f, 15.4f, 17.4f, 12f, 20.4f);
                p.moveTo(12f, 3.6f);
                p.cubicTo(8.6f, 6.6f, 8.6f, 17.4f, 12f, 20.4f);
                canvas.drawPath(p, paint);
                break;
            case KEY:
                canvas.drawCircle(8.2f, 8.2f, 4.1f, paint);
                p.moveTo(11.2f, 11.2f); p.lineTo(18.6f, 18.6f);
                p.moveTo(16.2f, 16.2f); p.lineTo(18.4f, 14f);
                p.moveTo(14.2f, 14.2f); p.lineTo(16.2f, 12.2f);
                canvas.drawPath(p, paint);
                break;
            case SIGNAL:
                paint.setStrokeWidth(1.9f);
                for (int i = 0; i < 3; i++) {
                    float r = 3.4f + i * 3.4f;
                    p.addArc(new RectF(12f - r, 12f - r, 12f + r, 12f + r), 305f, 110f);
                }
                canvas.drawPath(p, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12f, 12f, 1.8f, paint);
                break;
            case SHIELD:
                p.moveTo(12f, 3.2f);
                p.lineTo(19.2f, 6.2f);
                p.lineTo(19.2f, 12.4f);
                p.cubicTo(19.2f, 16.6f, 15.8f, 19.4f, 12f, 20.8f);
                p.cubicTo(8.2f, 19.4f, 4.8f, 16.6f, 4.8f, 12.4f);
                p.lineTo(4.8f, 6.2f);
                p.close();
                canvas.drawPath(p, paint);
                break;
            case LINK:
                paint.setStrokeWidth(1.9f);
                p.addRoundRect(new RectF(2.8f, 9.2f, 13.4f, 14.8f), 2.8f, 2.8f, Path.Direction.CW);
                canvas.drawPath(p, paint);
                p.reset();
                p.addRoundRect(new RectF(10.6f, 9.2f, 21.2f, 14.8f), 2.8f, 2.8f, Path.Direction.CW);
                canvas.drawPath(p, paint);
                break;
            case WARN:
                p.moveTo(12f, 3.6f);
                p.lineTo(21.2f, 19.6f);
                p.lineTo(2.8f, 19.6f);
                p.close();
                canvas.drawPath(p, paint);
                p.reset();
                p.moveTo(12f, 9.4f); p.lineTo(12f, 14.2f);
                canvas.drawPath(p, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12f, 16.9f, 1.15f, paint);
                break;
            default:
                break;
        }
        canvas.restore();
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
