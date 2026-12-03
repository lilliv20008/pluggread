package com.yg.lightread;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.GridView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 书架：顶部「继续阅读」大卡 + 两列封面网格，封面下带阅读进度条。 */
public class LibraryTab extends LinearLayout {

    private final Activity act;
    private final Ui.Pal p;
    private final GridView grid;
    private final View emptyBox;
    private final ShelfAdapter adapter;
    private final LinearLayout heroSlot;
    private final TextView subtitle;
    private final View bodyCard;

    public LibraryTab(Activity a, Ui.Pal pal) {
        super(a);
        act = a;
        p = pal;
        setOrientation(VERTICAL);
        setBackgroundColor(pal.bg);

        addView(Widgets.largeTitle(a, "书架", pal.text));

        subtitle = new TextView(a);
        subtitle.setTextSize(13f);
        subtitle.setTextColor(pal.sub);
        subtitle.setPadding(Ui.dp(a, Ui.GUTTER + 2), 0, Ui.dp(a, Ui.GUTTER), Ui.dp(a, 12));
        addView(subtitle);

        heroSlot = new LinearLayout(a);
        heroSlot.setOrientation(VERTICAL);
        addView(heroSlot, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        grid = new GridView(a);
        grid.setNumColumns(3);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalScrollBarEnabled(false);
        grid.setHorizontalSpacing(Ui.dp(a, 13));
        grid.setVerticalSpacing(Ui.dp(a, 18));
        grid.setPadding(Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 20));
        grid.setClipToPadding(false);
        grid.setSelector(new android.graphics.drawable.ColorDrawable(0));
        grid.setCacheColorHint(0x00000000);
        adapter = new ShelfAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Models.ShelfItem it = (Models.ShelfItem) adapter.getItem(position);
                open(it);
            }
        });
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                final Models.ShelfItem it = (Models.ShelfItem) adapter.getItem(position);
                Sheet.list(act, it.title, new String[] { "查看详情", "从书架移除" }, new Sheet.Picked() {
                    public void onPick(int which) {
                        if (which == 0) {
                            Intent i = new Intent(act, DetailActivity.class);
                            i.putExtra("aid", it.aid);
                            i.putExtra("title", it.title);
                            act.startActivity(i);
                            Ui.fadeOpen(act);
                        } else {
                            Store.get(act).remove(it.aid);
                            refresh();
                        }
                    }
                });
                return true;
            }
        });

        // 网格直接铺在页面底色上：只有一两本时也不会剩一大块白。
        bodyCard = grid;
        grid.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 24));

        emptyBox = buildEmpty();
        FrameLayout wrap = new FrameLayout(a);
        wrap.setPadding(Ui.dp(a, Ui.GUTTER - 2), 0, Ui.dp(a, Ui.GUTTER - 2), 0);
        wrap.addView(grid, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        wrap.addView(emptyBox, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        wlp.topMargin = Ui.dp(a, 6);
        addView(wrap, wlp);

        refresh();
    }

    private View buildEmpty() {
        return Widgets.emptyState(act, Icons.BOOK, "书架还是空的",
                "去「书库」找一本轻小说，读到哪里都会自动记下来。", "去书库逛逛", p.text, p.sub, p.accent,
                new View.OnClickListener() {
                    public void onClick(View v) {
                        if (act instanceof MainActivity) ((MainActivity) act).show(1);
                    }
                });
    }

    private void open(Models.ShelfItem it) {
        Intent i = new Intent(act, ReaderActivity.class);
        i.putExtra("aid", it.aid);
        i.putExtra("title", it.title);
        i.putExtra("chapter", it.chapterIndex);
        i.putExtra("page", it.page);
        act.startActivity(i);
        Ui.fadeOpen(act);
    }

    public void refresh() {
        List<Models.ShelfItem> items = Store.get(act).shelf();
        adapter.setItems(items);
        boolean none = items.isEmpty();
        emptyBox.setVisibility(none ? View.VISIBLE : View.GONE);
        bodyCard.setVisibility(none ? View.GONE : View.VISIBLE);
        subtitle.setText(none ? "读到哪里都会自动记下来" : "共 " + items.size() + " 本 · 长按可管理");
        buildHero(items);
    }

    /** 最近读的那本单独提出来，给一个「继续阅读」入口。 */
    private void buildHero(List<Models.ShelfItem> items) {
        heroSlot.removeAllViews();
        if (items.isEmpty()) return;
        Models.ShelfItem top = null;
        for (int i = 0; i < items.size(); i++) {
            Models.ShelfItem s = items.get(i);
            if (s.chapterIndex <= 0) continue;
            if (top == null || s.ts > top.ts) top = s;
        }
        if (top == null) return;
        final Models.ShelfItem it = top;

        LinearLayout card = Widgets.card(act, p, Ui.R_CARD);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = Ui.dp(act, Ui.GUTTER);
        clp.rightMargin = Ui.dp(act, Ui.GUTTER);
        clp.bottomMargin = Ui.dp(act, 12);
        card.setLayoutParams(clp);
        card.setPadding(Ui.dp(act, 14), Ui.dp(act, 14), Ui.dp(act, 14), Ui.dp(act, 14));
        Ui.press(card, Ui.dp(act, Ui.R_CARD), Ui.alpha(p.text, 0.06f), card.getBackground());
        Ui.roundClip(card, Ui.dp(act, Ui.R_CARD));
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { open(it); }
        });

        TextView kicker = new TextView(act);
        kicker.setText("继续阅读");
        kicker.setTextSize(11.5f);
        kicker.setTypeface(Ui.medium());
        kicker.setLetterSpacing(0.08f);
        kicker.setTextColor(p.accent);
        card.addView(kicker);

        LinearLayout row = new LinearLayout(act);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(act, 8);
        card.addView(row, rlp);

        CoverView cover = new CoverView(act);
        cover.bind(it.cover, it.title, p.chip, p.sub);
        row.addView(cover, new LinearLayout.LayoutParams(Ui.dp(act, 58), Ui.dp(act, 80)));

        LinearLayout mid = new LinearLayout(act);
        mid.setOrientation(VERTICAL);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.leftMargin = Ui.dp(act, 14);
        row.addView(mid, mlp);

        TextView title = new TextView(act);
        title.setText(it.title);
        title.setTextSize(17f);
        title.setTypeface(Ui.medium());
        title.setTextColor(p.text);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mid.addView(title);

        TextView chap = new TextView(act);
        String ct = it.chapterTitle == null || it.chapterTitle.length() == 0 ? ("第 " + it.chapterIndex + " 章") : it.chapterTitle;
        chap.setText(ct);
        chap.setTextSize(12.5f);
        chap.setTextColor(p.sub);
        chap.setSingleLine(true);
        chap.setEllipsize(android.text.TextUtils.TruncateAt.END);
        chap.setPadding(0, Ui.dp(act, 3), 0, Ui.dp(act, 8));
        mid.addView(chap);

        Widgets.ProgressLine bar = new Widgets.ProgressLine(act);
        float frac = it.total > 0 ? (it.chapterIndex + 1f) / it.total : 0f;
        bar.set(Ui.alpha(p.text, 0.10f), p.accent, frac);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(act, 4));
        mid.addView(bar, blp2);

        TextView meta = new TextView(act);
        meta.setText(it.total > 0
                ? ("第 " + (it.chapterIndex + 1) + " / " + it.total + " 章 · " + Math.round(frac * 100) + "%")
                : ("读到第 " + Math.max(1, it.chapterIndex) + " 章"));
        meta.setTextSize(11.5f);
        meta.setTextColor(p.sub);
        meta.setPadding(0, Ui.dp(act, 6), 0, 0);
        mid.addView(meta);

        TextView go = new TextView(act);
        go.setText("继续");
        go.setTextSize(13.5f);
        go.setTypeface(Ui.medium());
        go.setGravity(Gravity.CENTER);
        go.setTextColor(p.onAccent);
        go.setBackground(Ui.pill(p.accent));
        go.setPadding(Ui.dp(act, 14), Ui.dp(act, 8), Ui.dp(act, 14), Ui.dp(act, 8));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.leftMargin = Ui.dp(act, 10);
        row.addView(go, glp);

        heroSlot.addView(card);
    }

    static class FrameLayoutWrap extends FrameLayout {
        FrameLayoutWrap(android.content.Context c) { super(c); }
    }

    /** 封面固定 3:4，宽度由网格列宽决定。 */
    static class CoverBox extends FrameLayout {
        CoverBox(Context c) { super(c); }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            if (w > 0) {
                hSpec = MeasureSpec.makeMeasureSpec(Math.round(w * 1.42f), MeasureSpec.EXACTLY);
            }
            super.onMeasure(wSpec, hSpec);
        }
    }

    class ShelfAdapter extends BaseAdapter {
        private List<Models.ShelfItem> items = new ArrayList<Models.ShelfItem>();

        void setItems(List<Models.ShelfItem> l) { items = l == null ? new ArrayList<Models.ShelfItem>() : l; notifyDataSetChanged(); }

        public int getCount() { return items.size(); }
        public Object getItem(int i) { return i >= 0 && i < items.size() ? items.get(i) : null; }
        public long getItemId(int i) { return i >= 0 && i < items.size() ? items.get(i).aid : -1L; }

        public View getView(int index, View convert, ViewGroup parent) {
            LinearLayout cell;
            if (convert == null) {
                cell = new LinearLayout(act);
                cell.setOrientation(LinearLayout.VERTICAL);

                CoverBox box = new CoverBox(act);
                CoverView cover = new CoverView(act);
                box.addView(cover, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                Ui.roundClip(box, Ui.dp(act, Ui.R_THUMB + 4));
                cell.addView(box, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                Widgets.ProgressLine bar = new Widgets.ProgressLine(act);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(act, 3));
                blp.topMargin = Ui.dp(act, 8);
                cell.addView(bar, blp);

                TextView title = new TextView(act);
                title.setTextSize(12.5f);
                title.setTypeface(Ui.medium());
                title.setTextColor(p.text);
                title.setMaxLines(2);
                title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                title.setLineSpacing(Ui.dp(act, 1), 1f);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tlp.topMargin = Ui.dp(act, 8);
                cell.addView(title, tlp);

                TextView sub = new TextView(act);
                sub.setTextSize(10.5f);
                sub.setTextColor(p.sub);
                sub.setSingleLine(true);
                sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
                sub.setPadding(0, Ui.dp(act, 3), 0, 0);
                cell.addView(sub);

                cell.setTag(new Object[] { cover, title, sub, bar });
            } else {
                cell = (LinearLayout) convert;
            }
            Models.ShelfItem it = items.get(index);
            Object[] tag = (Object[]) cell.getTag();
            ((CoverView) tag[0]).bind(it.cover, it.title, p.chip, p.sub);
            ((TextView) tag[1]).setText(it.title);

            float frac = it.total > 0 ? (it.chapterIndex + 1f) / it.total : 0f;
            StringBuilder sb = new StringBuilder();
            if (it.total > 0 && it.chapterIndex > 0) {
                sb.append("第 ").append(it.chapterIndex + 1).append("/").append(it.total).append(" 章");
            } else if (it.chapterIndex > 0) {
                sb.append("读到第 ").append(it.chapterIndex).append(" 章");
            }
            if (it.author != null && it.author.length() > 0) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(it.author);
            }
            if (sb.length() == 0) sb.append("还没开始读");
            ((TextView) tag[2]).setText(sb.toString());

            Widgets.ProgressLine bar = (Widgets.ProgressLine) tag[3];
            bar.set(Ui.alpha(p.text, 0.08f), p.accent, frac);
            bar.setAlpha(it.chapterIndex > 0 ? 1f : 0.45f);
            return cell;
        }
    }
}
