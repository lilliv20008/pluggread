package com.yg.lightread;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 底部标签栏：选中项用一个淡淡的强调色胶囊托住图标，其余保持灰色。 */
public class TabBar extends LinearLayout {

    public interface OnTab { void onTab(int index); }

    private final List<LinearLayout> items = new ArrayList<LinearLayout>();
    private final List<ImageView> icons = new ArrayList<ImageView>();
    private final List<TextView> labels = new ArrayList<TextView>();
    private final List<View> pills = new ArrayList<View>();
    private int sel = 0;
    private int accent = 0xFF007AFF;
    private int sub = 0xFF8A8A8E;
    private boolean dark;
    private OnTab cb;
    private final View topLine;

    public TabBar(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setBackgroundColor(0x00000000);
        topLine = new View(c);
        addView(topLine, new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(c, 0.5f))));
    }

    public void setup(String[] names, int[] glyphs, int selected, OnTab listener) {
        cb = listener;
        sel = selected;
        Context c = getContext();
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setPadding(0, Ui.dp(c, 7), 0, Ui.dp(c, 7));
        for (int i = 0; i < names.length; i++) {
            LinearLayout item = new LinearLayout(c);
            item.setOrientation(VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setLayoutParams(new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

            FrameLayout wrap = new FrameLayout(c);
            View pill = new View(c);
            pill.setBackground(Ui.bg(Ui.alpha(accent, 0.14f), Ui.dp(c, 11)));
            FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(Ui.dp(c, 46), Ui.dp(c, 27));
            plp.gravity = Gravity.CENTER;
            wrap.addView(pill, plp);

            ImageView iv = new ImageView(c);
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22));
            ilp.gravity = Gravity.CENTER;
            wrap.addView(iv, ilp);
            iv.setImageDrawable(Icons.of(glyphs[i], sub));

            TextView tv = new TextView(c);
            tv.setText(names[i]);
            tv.setTextSize(10f);
            tv.setTypeface(Ui.medium());
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, Ui.dp(c, 4), 0, 0);

            item.addView(wrap, new LayoutParams(LayoutParams.WRAP_CONTENT, Ui.dp(c, 27)));
            item.addView(tv);
            final int idx = i;
            item.setOnClickListener(new OnClickListener() {
                public void onClick(View v) { select(idx); if (cb != null) cb.onTab(idx); }
            });
            items.add(item);
            icons.add(iv);
            labels.add(tv);
            pills.add(pill);
            row.addView(item);
        }
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        paint();
    }

    public void setColors(int accentColor, int subColor, int lineColor, int barColor) {
        accent = accentColor;
        sub = subColor;
        topLine.setBackgroundColor(lineColor);
        setBackgroundColor(barColor);
        for (int i = 0; i < pills.size(); i++) {
            pills.get(i).setBackground(Ui.bg(Ui.alpha(accent, 0.14f), Ui.dp(getContext(), 11)));
        }
        paint();
    }

    public void setDark(boolean d) { dark = d; }

    public void select(int index) {
        sel = index;
        paint();
    }

    private void paint() {
        for (int i = 0; i < icons.size(); i++) {
            boolean on = i == sel;
            int color = on ? accent : sub;
            Drawable d = icons.get(i).getDrawable();
            if (d instanceof Icons) ((Icons) d).setTintColor(color);
            icons.get(i).invalidate();
            labels.get(i).setTextColor(color);
            pills.get(i).setVisibility(on ? View.VISIBLE : View.INVISIBLE);
            labels.get(i).setTypeface(on ? Ui.medium() : Ui.typeface(0));
            labels.get(i).setAlpha(on ? 1f : 0.92f);
        }
    }
}
