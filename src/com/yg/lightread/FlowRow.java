package com.yg.lightread;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/**
 * 自动换行的横向排布：放不下就换行，行内左对齐。
 * 胶囊组用它，长标签（「100 万字以上」）就不会被挤出屏幕。
 */
public class FlowRow extends ViewGroup {

    private final int colGap, rowGap;

    public FlowRow(Context c, int colGapPx, int rowGapPx) {
        super(c);
        colGap = colGapPx;
        rowGap = rowGapPx;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int width = MeasureSpec.getSize(wSpec);
        if (MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED) width = 100000;
        int maxW = width - getPaddingLeft() - getPaddingRight();

        int x = 0, y = 0, rowH = 0, used = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            if (c.getVisibility() == GONE) continue;
            c.measure(MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int cw = c.getMeasuredWidth();
            int ch = c.getMeasuredHeight();
            if (x > 0 && x + cw > maxW) {
                x = 0;
                y += rowH + rowGap;
                rowH = 0;
            }
            x += cw + colGap;
            rowH = Math.max(rowH, ch);
            used = Math.max(used, x - colGap);
        }

        int h = y + rowH + getPaddingTop() + getPaddingBottom();
        int w = used + getPaddingLeft() + getPaddingRight();
        setMeasuredDimension(resolveSize(w, wSpec), resolveSize(h, hSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int maxW = getWidth() - getPaddingLeft() - getPaddingRight();
        int x = 0, y = getPaddingTop(), rowH = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            if (c.getVisibility() == GONE) continue;
            int cw = c.getMeasuredWidth();
            int ch = c.getMeasuredHeight();
            if (x > 0 && x + cw > maxW) {
                x = 0;
                y += rowH + rowGap;
                rowH = 0;
            }
            c.layout(getPaddingLeft() + x, y, getPaddingLeft() + x + cw, y + ch);
            x += cw + colGap;
            rowH = Math.max(rowH, ch);
        }
    }
}
