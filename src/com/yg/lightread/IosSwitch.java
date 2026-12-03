package com.yg.lightread;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public class IosSwitch extends View {

    public interface OnChange { void onChanged(boolean v); }

    private boolean checked;
    private float pos;
    private int onColor = 0xFF34C759;
    private int offColor = 0xFFE9E9EB;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private OnChange listener;
    private ValueAnimator va;

    public IosSwitch(Context c) { super(c); setClickable(true); }

    public boolean isChecked() { return checked; }
    public void setOnChange(OnChange l) { listener = l; }
    public void setOnColor(int c) { onColor = c; invalidate(); }
    public void setOffColor(int c) { offColor = c; invalidate(); }

    public void setChecked(boolean v) { apply(v, false); }

    public void setChecked(boolean v, boolean animate) { apply(v, animate); }

    private void apply(boolean v, boolean animate) {
        if (checked == v) return;
        checked = v;
        float target = v ? 1f : 0f;
        if (!animate) { pos = target; invalidate(); return; }
        if (va != null) va.cancel();
        va = ValueAnimator.ofFloat(pos, target);
        va.setDuration(180);
        va.setInterpolator(new DecelerateInterpolator());
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) { pos = (Float) a.getAnimatedValue(); invalidate(); }
        });
        va.start();
        if (listener != null) listener.onChanged(v);
    }

    @Override protected void onMeasure(int w, int h) {
        int ww = Math.round(Ui.dp(getContext(), 51));
        int hh = Math.round(Ui.dp(getContext(), 31));
        setMeasuredDimension(resolveSize(ww, w), resolveSize(hh, h));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float r = h / 2f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.blend(offColor, onColor, pos));
        c.drawRoundRect(new RectF(0, 0, w, h), r, r, p);
        float pad = Ui.dp(getContext(), 2f);
        float d = h - pad * 2;
        float cx = pad + d / 2 + (w - pad * 2 - d) * pos;
        p.setColor(0xFFFFFFFF);
        c.drawCircle(cx, h / 2f, d / 2f, p);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) {
            if (e.getX() >= 0 && e.getX() <= getWidth() && e.getY() >= 0 && e.getY() <= getHeight()) {
                apply(!checked, true);
                performClick();
            }
        }
        return true;
    }
}
