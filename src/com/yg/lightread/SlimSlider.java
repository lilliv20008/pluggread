package com.yg.lightread;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

public class SlimSlider extends View {

    public interface OnChange { void onChange(float value, boolean fromUser); }

    private float min = 0f, max = 1f, value = 0.5f;
    private int accent = 0xFF007AFF;
    private int trackColor = 0xFFE4E4E9;
    private int thumbColor = 0xFFFFFFFF;
    private int thumbStroke = 0x11000000;
    private OnChange cb;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumb = new Paint(Paint.ANTI_ALIAS_FLAG);

    public SlimSlider(Context c) { super(c); }

    public void setup(float mn, float mx, float v, OnChange listener) {
        min = mn;
        max = mx;
        value = Ui.clampf(v, mn, mx);
        cb = listener;
        invalidate();
    }

    public void setColors(int trackC, int thumbC, int thumbStrokeC) {
        trackColor = trackC;
        thumbColor = thumbC;
        thumbStroke = thumbStrokeC;
        invalidate();
    }

    public void setAccent(int c) { accent = c; invalidate(); }

    public float value() { return value; }

    public void setValue(float v) { value = Ui.clampf(v, min, max); invalidate(); }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(resolveSize(Math.round(Ui.dp(getContext(), 240)), w),
                resolveSize(Math.round(Ui.dp(getContext(), 28)), h));
    }

    @Override protected void onDraw(Canvas c) {
        float left = getPaddingLeft(), top = getPaddingTop();
        float w = getWidth() - left - getPaddingRight();
        float h = getHeight() - top - getPaddingBottom();
        float pad = Ui.dp(getContext(), 11f);
        float cy = top + h / 2f;
        float trackH = Ui.dp(getContext(), 3f);
        float r = trackH / 2f;
        track.setColor(trackColor);
        c.drawRoundRect(new RectF(left + pad, cy - r, left + w - pad, cy + r), r, r, track);
        float frac = (max - min) == 0 ? 0 : (value - min) / (max - min);
        float x = left + pad + (w - pad * 2) * frac;
        fill.setColor(accent);
        c.drawRoundRect(new RectF(left + pad, cy - r, Math.max(x, left + pad + r), cy + r), r, r, fill);
        float tr = Ui.dp(getContext(), 8f);
        thumb.setStyle(Paint.Style.FILL);
        thumb.setColor(thumbColor);
        c.drawCircle(x, cy, tr, thumb);
        thumb.setStyle(Paint.Style.STROKE);
        thumb.setStrokeWidth(Ui.dp(getContext(), 1f));
        thumb.setColor(thumbStroke);
        c.drawCircle(x, cy, tr, thumb);
        thumb.setStyle(Paint.Style.FILL);
    }

    private void move(float x) {
        float pad = Ui.dp(getContext(), 11f);
        float left = getPaddingLeft();
        float frac = (x - left - pad) / Math.max(1f, getWidth() - left - getPaddingRight() - pad * 2);
        frac = Ui.clampf(frac, 0f, 1f);
        float nv = min + (max - min) * frac;
        if (Math.abs(nv - value) < 0.0001f) return;
        value = nv;
        invalidate();
        if (cb != null) cb.onChange(value, true);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                move(e.getX());
                return true;
            case MotionEvent.ACTION_UP:
                move(e.getX());
                performClick();
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }
}
