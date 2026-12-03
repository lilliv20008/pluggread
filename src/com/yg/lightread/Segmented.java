package com.yg.lightread;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public class Segmented extends View {

    public interface OnSelect { void onSelect(int index); }

    private String[] items = new String[0];
    private int sel = 0;
    private float animSel = 0f;
    private OnSelect cb;
    private int trackColor = 0xFFEBEBF0;
    private int thumbColor = 0xFFFFFFFF;
    private int textColor = 0xFF33333A;
    private int selTextColor = 0xFF000000;
    private int accent = 0xFF007AFF;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator va;

    public Segmented(Context c) {
        super(c);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    public void setup(String[] values, int selected, OnSelect listener) {
        items = values;
        sel = selected;
        animSel = selected;
        cb = listener;
        invalidate();
    }

    public void setColors(int track, int thumb, int text, int selText) {
        trackColor = track;
        thumbColor = thumb;
        textColor = text;
        selTextColor = selText;
        invalidate();
    }

    public void setAccent(int c) { accent = c; invalidate(); }

    public int selected() { return sel; }

    public void select(int index) { select(index, true, true); }

    public void select(int index, boolean animate, boolean notify) {
        if (index < 0 || index >= items.length) return;
        boolean changed = index != sel;
        sel = index;
        if (!animate) { animSel = index; invalidate(); }
        else {
            if (va != null) va.cancel();
            va = ValueAnimator.ofFloat(animSel, index);
            va.setDuration(200);
            va.setInterpolator(new DecelerateInterpolator());
            va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator a) { animSel = (Float) a.getAnimatedValue(); invalidate(); }
            });
            va.start();
        }
        if (notify && changed && cb != null) cb.onSelect(index);
    }

    @Override protected void onMeasure(int w, int h) {
        // 内边距算进来：以前忽略 padding，被 12dp 上下留白一挤，轨道只剩 10dp，字就被裁掉半截。
        int targetW = Math.round(Ui.dp(getContext(), 260)) + getPaddingLeft() + getPaddingRight();
        int targetH = Math.round(Ui.dp(getContext(), 34)) + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(resolveSize(targetW, w), resolveSize(targetH, h));
    }

    @Override protected void onDraw(Canvas c) {
        if (items.length == 0) return;
        float left = getPaddingLeft(), top = getPaddingTop();
        float w = getWidth() - left - getPaddingRight();
        float h = getHeight() - top - getPaddingBottom();
        float r = h / 2f;
        float pad = 2f;
        fill.setColor(trackColor);
        c.drawRoundRect(new RectF(left, top, left + w, top + h), r, r, fill);
        float segW = (w - pad * 2) / items.length;
        float x = left + pad + segW * animSel;
        fill.setColor(thumbColor);
        c.drawRoundRect(new RectF(x, top + pad, x + segW, top + h - pad), (h - pad * 2) / 2f, (h - pad * 2) / 2f, fill);
        float want = Ui.sp(getContext(), 13.5f);
        tp.setTextSize(Math.min(want, Math.max(Ui.dp(getContext(), 9f), (h - pad * 2) * 0.66f)));
        float ty = top + h / 2f - (tp.descent() + tp.ascent()) / 2f;
        for (int i = 0; i < items.length; i++) {
            float t = Math.abs(animSel - i);
            tp.setColor(Ui.blend(textColor, selTextColor, Ui.clampf(1f - t, 0f, 1f)));
            c.drawText(items[i], left + pad + segW * i + segW / 2f, ty, tp);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (items.length == 0) return false;
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            float pad = 2f;
            float left = getPaddingLeft();
            float segW = (getWidth() - left - getPaddingRight() - pad * 2) / items.length;
            int idx = (int) StrictMath.floor((e.getX() - left - pad) / segW);
            if (idx < 0) idx = 0;
            if (idx >= items.length) idx = items.length - 1;
            select(idx);
            performClick();
        }
        return true;
    }
}
