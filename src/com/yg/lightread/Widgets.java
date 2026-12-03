package com.yg.lightread;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 界面零件：卡片、行、分隔线、胶囊、徽标、进度条、空状态。 */
public final class Widgets {

    public interface OnPick { void onPick(int color); }

    // ---------------- 基础 ----------------

    public static View line(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(c, 0.5f))));
        return v;
    }

    public static View lineInset(Context c, int color, int leftDp) {
        LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(c, 0.5f))));
        wrap.setPadding(Ui.dp(c, leftDp), 0, 0, 0);
        View v = new View(c);
        v.setBackgroundColor(color);
        wrap.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return wrap;
    }

    /** 卡片：左右各留 GUTTER，浅色下纯白、深色下带一圈极淡描边，按压不出水波纹（内部行自己处理）。 */
    public static LinearLayout card(Context c, Ui.Pal p, float radius) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        if (p.dark) l.setBackground(Ui.bg(p.card, Ui.dp(c, radius), 1, p.sep));
        else l.setBackground(Ui.bg(p.card, Ui.dp(c, radius)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(c, Ui.GUTTER);
        lp.rightMargin = Ui.dp(c, Ui.GUTTER);
        l.setLayoutParams(lp);
        l.setClipToOutline(true);
        return l;
    }

    /** 不带外边距的卡片：放进已经带了 padding 的容器里用。 */
    public static LinearLayout cardBare(Context c, Ui.Pal p, float radius) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        if (p.dark) l.setBackground(Ui.bg(p.card, Ui.dp(c, radius), 1, p.sep));
        else l.setBackground(Ui.bg(p.card, Ui.dp(c, radius)));
        l.setClipToOutline(true);
        return l;
    }

    public static LinearLayout card(Context c, int cardColor, float radius) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(Ui.bg(cardColor, Ui.dp(c, radius)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(c, Ui.GUTTER);
        lp.rightMargin = Ui.dp(c, Ui.GUTTER);
        l.setLayoutParams(lp);
        l.setClipToOutline(true);
        return l;
    }

    // ---------------- 文字 ----------------

    public static TextView largeTitle(Context c, String s, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(32f);
        t.setTypeface(Ui.bold());
        t.setTextColor(color);
        t.setLetterSpacing(-0.025f);
        t.setPadding(Ui.dp(c, Ui.GUTTER), Ui.dp(c, 8), Ui.dp(c, Ui.GUTTER), Ui.dp(c, 2));
        return t;
    }

    public static TextView sectionTitle(Context c, String s, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(12.5f);
        t.setTypeface(Ui.medium());
        t.setTextColor(color);
        t.setLetterSpacing(0.06f);
        t.setPadding(Ui.dp(c, Ui.GUTTER + 2), Ui.dp(c, 20), Ui.dp(c, Ui.GUTTER), Ui.dp(c, 8));
        return t;
    }

    public static TextView label(Context c, String s, int color, float size) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    public static TextView hint(Context c, String s, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(12.5f);
        t.setTextColor(color);
        t.setLineSpacing(Ui.dp(c, 3), 1f);
        t.setPadding(Ui.dp(c, Ui.GUTTER + 4), Ui.dp(c, 8), Ui.dp(c, Ui.GUTTER + 4), Ui.dp(c, 2));
        return t;
    }

    // ---------------- 行 ----------------

    /** 通用行：标题 + 右侧值 + chevron，带按压反馈。 */
    public static LinearLayout row(Context c, String title, String value, int titleColor, int valueColor, boolean chevron) {
        return rowFull(c, null, title, value, null, titleColor, valueColor, chevron, 0);
    }

    public static LinearLayout rowFull(final Context c, Integer icon, String title, String value, String badge,
                                       int titleColor, int valueColor, boolean chevron, int rippleColor) {
        final LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Ui.dp(c, Ui.ROW_MIN));
        r.setPadding(Ui.dp(c, Ui.CARD_PAD), Ui.dp(c, 12), Ui.dp(c, Ui.CARD_PAD), Ui.dp(c, 12));

        if (icon != null) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(Icons.of(icon.intValue(), valueColor));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(c, 20), Ui.dp(c, 20));
            ilp.rightMargin = Ui.dp(c, 12);
            r.addView(iv, ilp);
        }

        TextView t = new TextView(c);
        t.setText(title);
        t.setTextSize(16f);
        t.setTextColor(titleColor);
        t.setSingleLine(true);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (badge != null && badge.length() > 0) {
            TextView b = badgeView(c, badge, valueColor);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.rightMargin = Ui.dp(c, 6);
            r.addView(b, blp);
        }
        if (value != null && value.length() > 0) {
            TextView v = new TextView(c);
            v.setText(value);
            v.setTextSize(15f);
            v.setTextColor(valueColor);
            v.setMaxLines(1);
            v.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vlp.leftMargin = Ui.dp(c, 10);
            r.addView(v, vlp);
        }
        if (chevron) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(Icons.of(Icons.CHEVRON, Ui.alpha(valueColor, 0.75f)));
            int s = Ui.dp(c, 13);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
            lp.leftMargin = Ui.dp(c, 7);
            r.addView(iv, lp);
        }
        if (rippleColor != 0) Ui.press(r, 0, rippleColor, null);
        return r;
    }

    public static TextView badgeView(Context c, String text, int color) {
        TextView b = new TextView(c);
        b.setText(text);
        b.setTextSize(11f);
        b.setTypeface(Ui.medium());
        b.setTextColor(color);
        b.setBackground(Ui.bg(Ui.alpha(color, 0.12f), Ui.dp(c, 6)));
        b.setPadding(Ui.dp(c, 7), Ui.dp(c, 3), Ui.dp(c, 7), Ui.dp(c, 3));
        return b;
    }

    // ---------------- 控件 ----------------

    public static TextView pillButton(Context c, String label, int bg, int textColor) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextSize(15.5f);
        t.setTypeface(Ui.medium());
        t.setGravity(Gravity.CENTER);
        t.setTextColor(textColor);
        t.setBackground(Ui.bg(bg, Ui.dp(c, 13)));
        t.setIncludeFontPadding(false);
        t.setPadding(Ui.dp(c, 20), Ui.dp(c, 13), Ui.dp(c, 20), Ui.dp(c, 13));
        t.setMinHeight(Ui.dp(c, 46));
        return t;
    }

    public static TextView chip(Context c, String label, boolean selected, Ui.Pal p) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextSize(13.5f);
        t.setTypeface(Ui.medium());
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(c, 14), Ui.dp(c, 8), Ui.dp(c, 14), Ui.dp(c, 8));
        if (selected) {
            t.setTextColor(p.onAccent);
            t.setBackground(Ui.pill(p.accent));
        } else {
            t.setTextColor(p.text);
            t.setBackground(Ui.bg(p.card, 9999f, 1, p.dark ? p.sep : 0xFFE6E6EC));
        }
        return t;
    }

    public static LinearLayout swatchRow(Context c, int[] colors, int selected, int trackColor, final OnPick cb) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setPadding(Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12));
        final java.util.List<CircleColor> dots = new java.util.ArrayList<CircleColor>();
        for (int i = 0; i < colors.length; i++) {
            final CircleColor cv = new CircleColor(c);
            cv.setColor(colors[i], trackColor);
            cv.setSelected(colors[i] == selected);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(c, 30), Ui.dp(c, 30));
            lp.rightMargin = Ui.dp(c, 10);
            cv.setLayoutParams(lp);
            final int idx = i;
            cv.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    for (int k = 0; k < dots.size(); k++) dots.get(k).setSelected(k == idx);
                    if (cb != null) cb.onPick(colors[idx]);
                }
            });
            dots.add(cv);
            l.addView(cv);
        }
        return l;
    }

    /** 空状态：图标 + 标题 + 说明 + 可选按钮。 */
    public static LinearLayout emptyState(Context c, int glyph, String title, String note, String action,
                                          int textColor, int subColor, int accent, View.OnClickListener onClick) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.dp(c, 24), Ui.dp(c, 24), Ui.dp(c, 24), Ui.dp(c, 24));

        ImageView iv = new ImageView(c);
        iv.setImageDrawable(Icons.of(glyph, Ui.alpha(subColor, 0.55f)));
        box.addView(iv, new LinearLayout.LayoutParams(Ui.dp(c, 46), Ui.dp(c, 46)));

        TextView t = new TextView(c);
        t.setText(title);
        t.setTextSize(16f);
        t.setTypeface(Ui.medium());
        t.setTextColor(textColor);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(c, 14), 0, 0);
        box.addView(t);

        if (note != null && note.length() > 0) {
            TextView n = new TextView(c);
            n.setText(note);
            n.setTextSize(13f);
            n.setTextColor(subColor);
            n.setGravity(Gravity.CENTER);
            n.setLineSpacing(Ui.dp(c, 3), 1f);
            n.setPadding(Ui.dp(c, 12), Ui.dp(c, 6), Ui.dp(c, 12), 0);
            box.addView(n);
        }
        if (action != null && action.length() > 0) {
            TextView b = pillButton(c, action, accent, Ui.onColor(accent));
            b.setOnClickListener(onClick);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = Ui.dp(c, 18);
            box.addView(b, blp);
        }
        return box;
    }

    /** 阅读进度细条。 */
    public static class ProgressLine extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF r = new android.graphics.RectF();
        private int trackColor = 0x22000000;
        private int barColor = 0xFF007AFF;
        private float frac = 0f;

        public ProgressLine(Context c) { super(c); }

        public void set(int track, int bar, float f) {
            trackColor = track;
            barColor = bar;
            frac = Ui.clampf(f, 0f, 1f);
            invalidate();
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(resolveSize(0, w), Math.round(Ui.dp(getContext(), 4)));
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float rad = h / 2f;
            paint.setColor(trackColor);
            r.set(0, 0, w, h);
            c.drawRoundRect(r, rad, rad, paint);
            if (frac > 0.001f) {
                paint.setColor(barColor);
                r.set(0, 0, Math.max(h, w * frac), h);
                c.drawRoundRect(r, rad, rad, paint);
            }
        }
    }
}

class CircleColor extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int color = 0xFFFFFFFF;
    private int ring = 0x22000000;
    private boolean selected;

    public CircleColor(Context c) { super(c); }

    public void setColor(int c, int ringColor) { color = c; ring = ringColor; invalidate(); }

    public void setSelected(boolean s) { selected = s; invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float r = Math.min(w, h) / 2f - Ui.dp(getContext(), 2f);
        float cx = w / 2f, cy = h / 2f;
        if (selected) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Ui.dp(getContext(), 2f));
            p.setColor(ring);
            canvas.drawCircle(cx, cy, r + Ui.dp(getContext(), 3.4f), p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        canvas.drawCircle(cx, cy, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, Ui.dp(getContext(), 0.8f)));
        p.setColor(0x1F000000);
        canvas.drawCircle(cx, cy, r, p);
    }
}
