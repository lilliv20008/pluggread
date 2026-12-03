package com.yg.lightread;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

/** 统一的弹层：圆角卡片 + 主按钮 + 文字取消，支持行内错误提示和忙碌态。 */
public final class Sheet {

    public interface Picked { void onPick(int index); }
    public interface Done { void done(); }

    /** 句柄：调用方可以往弹层里写错误、切忙碌态、自己决定关不关。 */
    public static class Handle {
        public final Dialog dialog;
        final TextView error;
        final TextView positive;
        final TextView cancel;
        final View progress;

        Handle(Dialog d, TextView err, TextView pos, TextView cancel, View progress) {
            this.dialog = d;
            this.error = err;
            this.positive = pos;
            this.cancel = cancel;
            this.progress = progress;
        }

        public void setError(String msg) {
            if (error == null) return;
            if (msg == null || msg.length() == 0) {
                error.setVisibility(View.GONE);
            } else {
                error.setText(msg);
                error.setVisibility(View.VISIBLE);
            }
        }

        public void clearError() { setError(null); }

        public void busy(boolean on, String label) {
            if (positive != null) {
                positive.setEnabled(!on);
                positive.setAlpha(on ? 0.55f : 1f);
                if (on && label != null) positive.setText(label);
                else if (!on) positive.setText(positive.getTag() == null ? positive.getText() : (String) positive.getTag());
            }
            if (cancel != null) cancel.setEnabled(!on);
            if (progress != null) progress.setVisibility(on ? View.VISIBLE : View.GONE);
        }

        public void dismiss() { if (dialog != null && dialog.isShowing()) dialog.dismiss(); }
        public boolean showing() { return dialog != null && dialog.isShowing(); }
    }

    // ------------------------------------------------------------------

    public static Handle show(Activity a, String title, String note, View content, String positive, final Done onOk) {
        return build(a, title, note, content, positive, true, onOk);
    }

    /** 点主按钮不自动关闭：异步提交失败时留在弹层里继续改。 */
    public static Handle showStay(Activity a, String title, String note, View content, String positive, final Done onOk) {
        return build(a, title, note, content, positive, false, onOk);
    }

    private static Handle build(Activity a, String title, String note, View content, String positive,
                                final boolean dismissOnOk, final Done onOk) {
        final Ui.Pal p = Ui.pal(a);
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams attrs = w.getAttributes();
            attrs.dimAmount = 0.45f;
            w.setAttributes(attrs);
            w.setGravity(Gravity.CENTER);
        }
        FrameLayout root = new FrameLayout(a);
        root.setPadding(Ui.dp(a, 24), Ui.dp(a, 20), Ui.dp(a, 24), Ui.dp(a, 20));

        final LinearLayout cardBox = new LinearLayout(a);
        cardBox.setOrientation(LinearLayout.VERTICAL);
        cardBox.setBackground(Ui.bg(p.card, Ui.dp(a, Ui.R_SHEET)));
        cardBox.setClickable(true);

        if (title != null) {
            TextView t = new TextView(a);
            t.setText(title);
            t.setTextSize(17f);
            t.setTypeface(Ui.medium());
            t.setTextColor(p.text);
            t.setGravity(Gravity.CENTER);
            t.setPadding(Ui.dp(a, 24), Ui.dp(a, 22), Ui.dp(a, 24), Ui.dp(a, 4));
            cardBox.addView(t);
        }
        if (note != null) {
            TextView n = new TextView(a);
            n.setText(note);
            n.setTextSize(12.5f);
            n.setTextColor(p.sub);
            n.setGravity(Gravity.CENTER);
            n.setLineSpacing(Ui.dp(a, 3), 1f);
            n.setPadding(Ui.dp(a, 24), 0, Ui.dp(a, 24), Ui.dp(a, 6));
            cardBox.addView(n);
        }
        if (content != null) {
            cardBox.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // 行内错误
        TextView err = new TextView(a);
        err.setTextSize(12.5f);
        err.setTextColor(p.red);
        err.setGravity(Gravity.CENTER);
        err.setPadding(Ui.dp(a, 22), Ui.dp(a, 6), Ui.dp(a, 22), 0);
        err.setVisibility(View.GONE);
        cardBox.addView(err);

        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 12));

        final TextView ok;
        if (positive != null) {
            ok = new TextView(a);
            ok.setText(positive);
            ok.setTag(positive);
            ok.setTextSize(16f);
            ok.setTypeface(Ui.medium());
            ok.setGravity(Gravity.CENTER);
            ok.setTextColor(p.onAccent);
            ok.setGravity(Gravity.CENTER);
            ok.setIncludeFontPadding(false);
            ok.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
            ok.setBackground(Ui.bg(p.accent, Ui.dp(a, 13)));
            ok.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (onOk != null) onOk.done();
                    if (dismissOnOk) d.dismiss();
                }
            });
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            olp.height = Ui.dp(a, 50);
            ok.setMinHeight(Ui.dp(a, 50));
            bar.addView(ok, olp);
        } else {
            ok = null;
        }

        final TextView cancel = new TextView(a);
        cancel.setText(positive != null ? "取消" : "关闭");
        cancel.setTextSize(15.5f);
        cancel.setTextColor(positive != null ? p.sub : p.accent);
        cancel.setGravity(Gravity.CENTER);
        cancel.setIncludeFontPadding(false);
        cancel.setPadding(Ui.dp(a, 12), Ui.dp(a, 13), Ui.dp(a, 12), Ui.dp(a, 13));
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (positive != null) clp.topMargin = Ui.dp(a, 4);
        bar.addView(cancel, clp);
        cardBox.addView(bar);

        root.addView(cardBox, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        d.setContentView(root);
        d.show();
        // 入场：轻微放大 + 淡入，比"啪"地出现舒服
        cardBox.setScaleX(0.94f);
        cardBox.setScaleY(0.94f);
        cardBox.setAlpha(0f);
        cardBox.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(170).start();
        return new Handle(d, err, ok, cancel, null);
    }

    // ------------------------------------------------------------------

    public static void list(Activity a, String title, final String[] items, final Picked cb) {
        list(a, title, items, -1, cb);
    }

    /** 目录/菜单列表：高度按行数收紧，分隔线左右缩进。 */
    public static void list(Activity a, String title, final String[] items, final int selected, final Picked cb) {
        final Ui.Pal p = Ui.pal(a);
        final Dialog[] holder = new Dialog[1];

        ListView lv = new ListView(a);
        lv.setDivider(new ColorDrawable(p.sep));
        lv.setDividerHeight(Math.max(1, Ui.dp(a, 0.5f)));
        lv.setVerticalScrollBarEnabled(false);
        lv.setSelector(new ColorDrawable(0));
        lv.setCacheColorHint(0);
        lv.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
        lv.setClipToPadding(false);
        lv.setAdapter(new BaseAdapter() {
            public int getCount() { return items.length; }
            public Object getItem(int i) { return items[i]; }
            public long getItemId(int i) { return i; }
            public View getView(int i, View c, ViewGroup parent) {
                LinearLayout row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(Ui.dp(a, 48));
                row.setPadding(Ui.dp(a, 22), Ui.dp(a, 13), Ui.dp(a, 18), Ui.dp(a, 13));
                TextView t = new TextView(a);
                t.setText(items[i]);
                t.setTextSize(15.5f);
                t.setTextColor(i == selected ? p.accent : p.text);
                t.setSingleLine(true);
                t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(t);
                if (i == selected) {
                    android.widget.ImageView iv = new android.widget.ImageView(a);
                    iv.setImageDrawable(Icons.of(Icons.CHECK, p.accent));
                    row.addView(iv, new LinearLayout.LayoutParams(Ui.dp(a, 17), Ui.dp(a, 17)));
                }
                return row;
            }
        });
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (holder[0] != null) holder[0].dismiss();
                if (cb != null) cb.onPick(position);
            }
        });

        int rowH = Ui.dp(a, 49);
        int maxH = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.58f);
        int h = Math.min(maxH, rowH * Math.max(1, Math.min(items.length, 8))) + Ui.dp(a, 12);

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));

        Handle hd = show(a, title, null, box, null, null);
        holder[0] = hd.dialog;
    }

    // ------------------------------------------------------------------

    public static EditText field(Activity a, String hint, String value, boolean password) {
        Ui.Pal p = Ui.pal(a);
        EditText et = new EditText(a);
        et.setHint(hint);
        et.setSingleLine(true);
        et.setTextSize(16f);
        et.setTextColor(p.text);
        et.setHintTextColor(Ui.alpha(p.sub, 0.85f));
        et.setBackground(Ui.bg(p.sunken, Ui.dp(a, Ui.R_FIELD)));
        et.setPadding(Ui.dp(a, 14), Ui.dp(a, 13), Ui.dp(a, 14), Ui.dp(a, 13));
        et.setMinHeight(Ui.dp(a, 46));
        if (value != null) et.setText(value);
        if (password) et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        return et;
    }

    /** 内容左右留白，避免输入框贴到卡片边缘。 */
    public static View inset(Activity a, View v) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 4), Ui.dp(a, 20), Ui.dp(a, 2));
        box.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    /** 一行里并排两个控件（输入框 + 按钮）。 */
    public static View inline(Activity a, View left, int leftWeight, View right, int rightWidthDp) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, leftWeight);
        row.addView(left, lp);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                rightWidthDp > 0 ? Ui.dp(a, rightWidthDp) : ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 46));
        rlp.leftMargin = Ui.dp(a, 10);
        row.addView(right, rlp);
        return row;
    }
}
