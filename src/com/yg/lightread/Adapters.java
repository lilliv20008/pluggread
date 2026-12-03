package com.yg.lightread;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 封面：有图就圆角裁切，没图就用书名首字做一个色块占位。 */
class CoverView extends View {

    private String url;
    private String title = "";
    private Bitmap bmp;
    private boolean loading;
    private int placeholder = 0xFFE8E8ED;
    private int phText = 0xFF9A9AA0;
    private final RectF rect = new RectF();

    public CoverView(Context c) { super(c); }

    /** 同一本书的占位色固定，但每本书不同：只挪色相、压低饱和，浅色深色都不刺眼。 */
    private static int tint(String title, int base) {
        int h = 0;
        for (int i = 0; i < title.length(); i++) h = h * 31 + title.charAt(i);
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(base, hsv);
        hsv[0] = Math.abs(h % 360);
        hsv[1] = Math.min(0.24f, hsv[1] + 0.12f);
        return android.graphics.Color.HSVToColor(hsv);
    }

    public void bind(String cover, String name, int phColor, int phTextColor) {
        placeholder = tint(name == null ? "" : name, phColor);
        phText = phTextColor;
        title = name == null ? "" : name;
        if (cover == null) cover = "";
        if (cover.equals(url) && bmp != null) { invalidate(); return; }
        url = cover;
        bmp = null;
        invalidate();
        if (url.length() > 0) {
            final String u = url;
            Bitmap m = Covers.fromDisk(getContext(), u);
            if (m != null) { bmp = m; invalidate(); return; }
            if (loading) return;
            loading = true;
            Jobs.run(new Jobs.Task<Bitmap>() {
                public Bitmap run() throws Exception { return Covers.download(App.ctx(), u); }
            }, new Jobs.Done<Bitmap>() {
                public void ok(Bitmap v) {
                    loading = false;
                    if (v != null && u.equals(url)) {
                        bmp = v;
                        setAlpha(0f);
                        animate().alpha(1f).setDuration(180).start();   // 封面淡入，不要"啪"一下贴上去
                        invalidate();
                    }
                }
            }, new Jobs.Fail() {
                public void err(Exception e) { loading = false; }
            });
        }
    }

    @Override protected void onDraw(Canvas c) {
        rect.set(0, 0, getWidth(), getHeight());
        Covers.drawRoundedCover(c, bmp, rect, Ui.dp(getContext(), Ui.R_THUMB), placeholder, phText, title);
    }
}

/** 书库列表行：封面 + 书名 + 作者 + 状态徽标 + chevron。 */
class BookAdapter extends BaseAdapter {

    protected final Context c;
    protected final Ui.Pal p;
    protected List<Models.Book> data = new ArrayList<Models.Book>();
    protected boolean showHint = true;

    BookAdapter(Context c, Ui.Pal p) { this.c = c; this.p = p; }

    public void setData(List<Models.Book> d) {
        data = d == null ? new ArrayList<Models.Book>() : d;
        notifyDataSetChanged();
    }

    public int getCount() { return data.size(); }
    public Object getItem(int i) { return i >= 0 && i < data.size() ? data.get(i) : null; }

    // ListView 在空列表上也可能来问第 0 项的 id（setSelection 会先取一次），
    // 这里必须容忍越界，否则「搜完顺手滚到顶部」就是一次 IndexOutOfBounds 崩溃。
    public long getItemId(int i) {
        return i >= 0 && i < data.size() ? data.get(i).aid : -1L;
    }

    public View getView(int index, View convert, ViewGroup parent) {
        try {
            return build(index, convert, parent);
        } catch (Throwable t) {
            android.util.Log.e("LRROW", "row build failed at " + index, t);
            Crash.save(c, t);
            LinearLayout fallback = new LinearLayout(c);
            fallback.setPadding(Ui.dp(c, 16), Ui.dp(c, 16), Ui.dp(c, 16), Ui.dp(c, 16));
            TextView tv = new TextView(c);
            tv.setTextSize(14f);
            tv.setTextColor(p.sub);
            tv.setText("这条书目显示不出来，往下翻或重新搜索试试");
            fallback.addView(tv);
            return fallback;
        }
    }

    private View build(int index, View convert, ViewGroup parent) {
        LinearLayout row;
        if (convert == null) {
            row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 12));
            row.setBackgroundColor(p.card);

            CoverView cover = new CoverView(c);
            row.addView(cover, new LinearLayout.LayoutParams(Ui.dp(c, 46), Ui.dp(c, 64)));

            LinearLayout mid = new LinearLayout(c);
            mid.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            mlp.leftMargin = Ui.dp(c, 13);
            row.addView(mid, mlp);

            TextView title = new TextView(c);
            title.setTextSize(15.5f);
            title.setTextColor(p.text);
            title.setTypeface(Ui.medium());
            title.setSingleLine(true);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            mid.addView(title);

            TextView sub = new TextView(c);
            sub.setTextSize(12.5f);
            sub.setTextColor(p.sub);
            sub.setSingleLine(true);
            sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            sub.setPadding(0, Ui.dp(c, 5), 0, 0);
            mid.addView(sub);

            LinearLayout ext = new LinearLayout(c);
            ext.setOrientation(LinearLayout.VERTICAL);
            ext.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(ext);

            ImageView chev = new ImageView(c);
            chev.setImageDrawable(Icons.of(Icons.CHEVRON, Ui.alpha(p.sub, 0.7f)));
            LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(Ui.dp(c, 7), Ui.dp(c, 12));
            chlp.leftMargin = Ui.dp(c, 10);
            row.addView(chev, chlp);

            row.setTag(new Object[] { cover, title, sub, ext });
        } else {
            row = (LinearLayout) convert;
        }
        Object[] tag = (Object[]) row.getTag();
        Models.Book b = data.get(index);
        ((CoverView) tag[0]).bind(b.cover, b.title, p.chip, p.sub);
        ((TextView) tag[1]).setText(b.title);
        String sub = b.author == null || b.author.length() == 0 ? "轻小说文库" : b.author;
        if (!showHint) sub = b.author == null ? "" : b.author;
        ((TextView) tag[2]).setText(sub);
        LinearLayout ext = (LinearLayout) tag[3];
        ext.removeAllViews();
        if (b.status != null && b.status.length() > 0) {
            TextView s = Widgets.badgeView(c, b.status, p.sub);
            ext.addView(s);
        }
        return row;
    }
}
