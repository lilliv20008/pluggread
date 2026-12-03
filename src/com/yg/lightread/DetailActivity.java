package com.yg.lightread;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 详情页：书封/元信息/简介 + 目录 + 底部常驻主按钮。 */
public class DetailActivity extends Activity {

    private Ui.Pal p;
    private int aid;
    private String fallbackTitle = "";
    private Models.BookDetail detail;
    private List<Models.Chapter> chapters = new ArrayList<Models.Chapter>();
    private ListView list;
    private ChapterAdapter adapter;
    private TextView readBtn, shelfBtn, topTitle, errorText, introView;
    private LinearLayout errorCard;
    private TextView webBtn;
    private boolean introExpanded;
    private boolean headerAdded;
    private Models.ShelfItem shelfCache;
    private int[] ordOf = new int[0];

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Ui.pal(this);
        Ui.applySystemBars(this, p.dark);
        aid = getIntent().getIntExtra("aid", 0);
        fallbackTitle = getIntent().getStringExtra("title");
        if (fallbackTitle == null) fallbackTitle = "";

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);

        root.addView(topBar());

        FrameLayout stack = new FrameLayout(this);
        list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setVerticalScrollBarEnabled(false);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0));
        list.setCacheColorHint(0x00000000);
        list.setBackgroundColor(p.bg);
        list.setPadding(0, 0, 0, Ui.dp(this, 76));
        list.setClipToPadding(false);
        adapter = new ChapterAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                int pos = position - list.getHeaderViewsCount();
                if (pos < 0 || pos >= chapters.size()) return;
                Models.Chapter c = chapters.get(pos);
                if (c.volume) return;
                int idx = 0;
                for (int i = 0; i < pos; i++) if (!chapters.get(i).volume) idx++;
                open(idx, 0);
            }
        });

        errorCard = buildErrorCard();
        errorCard.setVisibility(View.GONE);

        stack.addView(list, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        stack.setPadding(Ui.dp(this, Ui.GUTTER), 0, Ui.dp(this, Ui.GUTTER), 0);
        stack.addView(errorCard, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        root.addView(stack, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(bottomBar());
        setContentView(root);

        load();
    }

    private View topBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 4), Ui.statusHeight(this), Ui.dp(this, 16), 0);
        bar.setBackgroundColor(p.bg);

        ImageView back = new ImageView(this);
        back.setImageDrawable(Icons.of(Icons.BACK, p.accent));
        back.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));

        topTitle = new TextView(this);
        topTitle.setText(fallbackTitle);
        topTitle.setTextSize(15.5f);
        topTitle.setTypeface(Ui.medium());
        topTitle.setTextColor(p.text);
        topTitle.setSingleLine(true);
        topTitle.setEllipsize(TextUtils.TruncateAt.END);
        bar.addView(topTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return bar;
    }

    private View bottomBar() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setGravity(Gravity.CENTER_VERTICAL);
        wrap.setBackgroundColor(p.bg);
        wrap.setPadding(Ui.dp(this, Ui.GUTTER), Ui.dp(this, 8), Ui.dp(this, Ui.GUTTER), Ui.dp(this, 12));

        readBtn = new TextView(this);
        readBtn.setText("开始阅读");
        readBtn.setTextSize(16f);
        readBtn.setTypeface(Ui.medium());
        readBtn.setGravity(Gravity.CENTER);
        readBtn.setTextColor(p.onAccent);
        readBtn.setBackground(Ui.bg(p.accent, Ui.dp(this, 14)));
        readBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openAtLastPosition(); }
        });
        wrap.addView(readBtn, new LinearLayout.LayoutParams(0, Ui.dp(this, 50), 1f));

        shelfBtn = new TextView(this);
        shelfBtn.setText("加入书架");
        shelfBtn.setTextSize(14f);
        shelfBtn.setTypeface(Ui.medium());
        shelfBtn.setGravity(Gravity.CENTER);
        shelfBtn.setTextColor(p.text);
        shelfBtn.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        shelfBtn.setBackground(Ui.bg(p.chip, Ui.dp(this, 14)));
        shelfBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggleShelf(); }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 50));
        slp.leftMargin = Ui.dp(this, 10);
        wrap.addView(shelfBtn, slp);
        updateShelfBtn();
        return wrap;
    }

    private LinearLayout buildErrorCard() {
        LinearLayout card = Widgets.cardBare(this, p, Ui.R_CARD);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 14));

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(Icons.of(Icons.WARN, Ui.alpha(p.red, 0.9f)));
        card.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32)));

        errorText = new TextView(this);
        errorText.setTextSize(14f);
        errorText.setTextColor(p.text);
        errorText.setLineSpacing(Ui.dp(this, 4), 1f);
        errorText.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        card.addView(errorText);

        TextView again = Widgets.pillButton(this, "重试", p.accent, p.onAccent);
        again.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                errorCard.setVisibility(View.GONE);
                list.setVisibility(View.VISIBLE);
                load();
            }
        });
        again.setIncludeFontPadding(false);
        card.addView(again, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 站点把普通请求挡成占位页时，唯一的出路是在浏览器内核里打开原站书籍页。
        webBtn = Widgets.pillButton(this, "在浏览器打开", p.card, p.sub);
        webBtn.setIncludeFontPadding(false);
        webBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(DetailActivity.this, WebPassActivity.class);
                i.putExtra(WebPassActivity.EXTRA_URL, Store.get(DetailActivity.this).siteBase() + "/book/" + aid + ".htm");
                startActivity(i);
                Ui.fadeOpen(DetailActivity.this);
            }
        });
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = Ui.dp(this, 2);
        card.addView(webBtn, wlp);
        return card;
    }

    private void load() {
        Jobs.run(new Jobs.Task<Models.BookDetail>() {
            public Models.BookDetail run() throws Exception { return Wenku.detail(aid); }
        }, new Jobs.Done<Models.BookDetail>() {
            public void ok(Models.BookDetail d) {
                if (d == null) return;
                detail = d;
                if (d.book.title == null || d.book.title.length() == 0) d.book.title = fallbackTitle;
                chapters = d.chapters;
                ordOf = new int[chapters.size()];
                int n = 0;
                for (int i = 0; i < chapters.size(); i++) ordOf[i] = chapters.get(i).volume ? -1 : n++;
                topTitle.setText(d.book.title);
                adapter.notifyDataSetChanged();
                if (!headerAdded) {
                    list.addHeaderView(buildHeader(d), null, false);
                    headerAdded = true;
                }
                shelfCache = Store.get(DetailActivity.this).shelfItem(aid);
                updateShelfBtn();
            }
        }, new Jobs.Fail() {
            public void err(Exception e) {
                String m = e.getMessage();
                if (m == null || m.length() == 0) m = "网络不通，检查一下站点地址";
                list.setVisibility(View.GONE);
                if (Wenku.lastMiss == Wenku.MISS_BLOCK) {
                    errorText.setText("站点只回了一个几十字节的占位页，普通请求拿不到这本书的目录。可以在浏览器内核里打开原站页面。");
                    if (webBtn != null) webBtn.setVisibility(View.VISIBLE);
                } else {
                    errorText.setText("加载失败：" + m);
                    if (webBtn != null) webBtn.setVisibility(View.GONE);
                }
                errorCard.setVisibility(View.VISIBLE);
            }
        });
    }

    private View buildHeader(Models.BookDetail d) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
        col.setBackgroundColor(p.bg);

        // 封面 + 标题
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(Ui.dp(this, Ui.GUTTER), Ui.dp(this, 8), Ui.dp(this, Ui.GUTTER), 0);

        CoverView cover = new CoverView(this);
        cover.bind(d.book.cover, d.book.title, p.chip, p.sub);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.dp(this, 96), Ui.dp(this, 132));
        top.addView(cover, clp);

        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.leftMargin = Ui.dp(this, 16);
        top.addView(meta, mlp);

        TextView title = new TextView(this);
        title.setText(d.book.title);
        title.setTextSize(20f);
        title.setTypeface(Ui.bold());
        title.setTextColor(p.text);
        title.setMaxLines(3);
        title.setLineSpacing(Ui.dp(this, 2), 1f);
        meta.addView(title);

        TextView author = new TextView(this);
        author.setText(d.book.author == null || d.book.author.length() == 0 ? "佚名" : d.book.author);
        author.setTextSize(13.5f);
        author.setTextColor(p.sub);
        author.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 10));
        meta.addView(author);

        LinearLayout badges = new LinearLayout(this);
        badges.setOrientation(LinearLayout.HORIZONTAL);
        if (d.book.status != null && d.book.status.length() > 0) {
            TextView s = Widgets.badgeView(this, d.book.status, p.accent);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.rightMargin = Ui.dp(this, 6);
            badges.addView(s, slp);
        }
        if (d.book.chars != null && d.book.chars.length() > 0) {
            TextView s = Widgets.badgeView(this, d.book.chars, p.sub);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.rightMargin = Ui.dp(this, 6);
            badges.addView(s, slp);
        }
        meta.addView(badges);
        col.addView(top);

        // 简介
        if (d.book.intro != null && d.book.intro.length() > 0) {
            introView = new TextView(this);
            introView.setText(d.book.intro);
            introView.setTextSize(13.5f);
            introView.setTextColor(p.sub);
            introView.setLineSpacing(Ui.dp(this, 4), 1.15f);
            introView.setPadding(Ui.dp(this, Ui.GUTTER), Ui.dp(this, 16), Ui.dp(this, Ui.GUTTER), 0);
            introView.setMaxLines(3);
            introView.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(introView);

            final TextView more = new TextView(this);
            more.setText("展开简介 ›");
            more.setTextSize(13f);
            more.setTypeface(Ui.medium());
            more.setTextColor(p.accent);
            more.setPadding(Ui.dp(this, Ui.GUTTER), Ui.dp(this, 8), Ui.dp(this, Ui.GUTTER), 0);
            more.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    introExpanded = !introExpanded;
                    introView.setMaxLines(introExpanded ? 100 : 3);
                    introView.setEllipsize(introExpanded ? null : TextUtils.TruncateAt.END);
                    more.setText(introExpanded ? "收起 ‹" : "展开简介 ›");
                }
            });
            col.addView(more);
        }

        // 目录标题
        LinearLayout secRow = new LinearLayout(this);
        secRow.setOrientation(LinearLayout.HORIZONTAL);
        secRow.setGravity(Gravity.CENTER_VERTICAL);
        secRow.setPadding(Ui.dp(this, Ui.GUTTER + 2), Ui.dp(this, 22), Ui.dp(this, Ui.GUTTER), Ui.dp(this, 8));
        TextView sec = new TextView(this);
        sec.setText(chapters.isEmpty() ? "目录" : "目录 · " + countChapters() + " 章");
        sec.setTextSize(12.5f);
        sec.setTypeface(Ui.medium());
        sec.setLetterSpacing(0.06f);
        sec.setTextColor(p.sub);
        secRow.addView(sec, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int reading = readingChapter();
        if (reading > 0) {
            TextView cur = new TextView(this);
            cur.setText("正在读第 " + (reading + 1) + " 章");
            cur.setTextSize(12f);
            cur.setTextColor(p.accent);
            secRow.addView(cur);
        }
        col.addView(secRow);
        return col;
    }

    /** 当前读到第几章（0 起）：书架优先，否则看本地进度。 */
    private int readingChapter() {
        if (shelfCache != null && shelfCache.chapterIndex > 0) return shelfCache.chapterIndex;
        org.json.JSONObject pr = Store.get(this).progressOf(aid);
        return pr == null ? -1 : pr.optInt("ci", -1);
    }

    private int countChapters() {
        int n = 0;
        for (int i = 0; i < chapters.size(); i++) if (!chapters.get(i).volume) n++;
        return n;
    }

    /** 续读入口：书架条目优先，没加书架就用本地阅读进度。 */
    private void openAtLastPosition() {
        Store st = Store.get(this);
        Models.ShelfItem s = st.shelfItem(aid);
        if (s != null && s.chapterIndex > 0) {
            open(s.chapterIndex, s.page);
            return;
        }
        org.json.JSONObject pr = st.progressOf(aid);
        if (pr != null && pr.optInt("ci", -1) > 0) {
            open(pr.optInt("ci", 0), pr.optInt("page", 0));
            return;
        }
        open(0, 0);
    }

    private void updateShelfBtn() {
        if (shelfBtn == null) return;
        boolean on = shelfCache != null;
        shelfBtn.setText(on ? "已在书架" : "加入书架");
        if (readBtn != null) {
            readBtn.setText(readingChapter() > 0 ? "继续阅读" : "开始阅读");
        }
    }

    private void toggleShelf() {
        Store s = Store.get(this);
        if (s.shelfItem(aid) != null) {
            s.remove(aid);
            Toast.makeText(this, "已移出书架", Toast.LENGTH_SHORT).show();
        } else {
            Models.ShelfItem it = new Models.ShelfItem();
            it.aid = aid;
            it.title = detail == null ? fallbackTitle : detail.book.title;
            it.author = detail == null ? "" : detail.book.author;
            it.cover = detail == null ? "" : detail.book.cover;
            it.total = countChapters();
            s.upsert(it);
            Toast.makeText(this, "已加入书架", Toast.LENGTH_SHORT).show();
        }
        shelfCache = s.shelfItem(aid);
        updateShelfBtn();
        adapter.notifyDataSetChanged();
    }

    private void open(int chapterIndex, int page) {
        Intent i = new Intent(this, ReaderActivity.class);
        i.putExtra("aid", aid);
        i.putExtra("title", detail == null ? fallbackTitle : detail.book.title);
        i.putExtra("chapter", chapterIndex);
        i.putExtra("page", page);
        startActivity(i);
        Ui.fadeOpen(this);
    }

    @Override public void finish() {
        super.finish();
        Ui.fadeClose(this);
    }

    private boolean isGroupStart(int index) {
        if (index == 0) return true;
        for (int i = index - 1; i >= 0; i--) {
            if (chapters.get(i).volume) return true;
            if (!chapters.get(i).volume) return false;
        }
        return true;
    }

    private boolean isGroupEnd(int index) {
        if (index == chapters.size() - 1) return true;
        for (int i = index + 1; i < chapters.size(); i++) {
            if (chapters.get(i).volume) return true;
            if (!chapters.get(i).volume) return false;
        }
        return true;
    }

    class ChapterAdapter extends BaseAdapter {
        public int getCount() { return chapters.size(); }
        public Object getItem(int i) { return chapters.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int index, View convert, ViewGroup parent) {
            Models.Chapter c = chapters.get(index);
            if (c.volume) {
                TextView t = new TextView(DetailActivity.this);
                t.setText(c.title);
                t.setTextSize(12.5f);
                t.setTypeface(Ui.medium());
                t.setTextColor(p.sub);
                t.setBackgroundColor(p.bg);
                t.setPadding(Ui.dp(DetailActivity.this, Ui.GUTTER + 2), Ui.dp(DetailActivity.this, 18), Ui.dp(DetailActivity.this, Ui.GUTTER), Ui.dp(DetailActivity.this, 6));
                return t;
            }

            boolean start = isGroupStart(index);
            boolean end = isGroupEnd(index);
            float tl = start ? Ui.dp(DetailActivity.this, Ui.R_CARD) : 0;
            float tr = start ? Ui.dp(DetailActivity.this, Ui.R_CARD) : 0;
            float bl = end ? Ui.dp(DetailActivity.this, Ui.R_CARD) : 0;
            float br = end ? Ui.dp(DetailActivity.this, Ui.R_CARD) : 0;

            LinearLayout holder = new LinearLayout(DetailActivity.this);
            holder.setOrientation(LinearLayout.VERTICAL);
            holder.setBackgroundColor(p.bg);
            holder.setPadding(Ui.dp(DetailActivity.this, Ui.GUTTER), 0, Ui.dp(DetailActivity.this, Ui.GUTTER), 0);

            LinearLayout row = new LinearLayout(DetailActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dp(DetailActivity.this, 50));
            row.setPadding(Ui.dp(DetailActivity.this, 14), Ui.dp(DetailActivity.this, 13), Ui.dp(DetailActivity.this, 12), Ui.dp(DetailActivity.this, 13));
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(p.card);
            bg.setCornerRadii(new float[] { tl, tl, tr, tr, br, br, bl, bl });
            row.setBackground(bg);

            TextView num = new TextView(DetailActivity.this);
            int ord = index < ordOf.length ? ordOf[index] + 1 : 0;
            num.setText(String.valueOf(Math.max(1, ord)));
            num.setTextSize(12f);
            num.setTextColor(Ui.alpha(p.sub, 0.85f));
            num.setGravity(Gravity.CENTER);
            num.setMinWidth(Ui.dp(DetailActivity.this, 24));
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(Ui.dp(DetailActivity.this, 26), ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.rightMargin = Ui.dp(DetailActivity.this, 10);
            row.addView(num, nlp);

            TextView title = new TextView(DetailActivity.this);
            title.setText(c.title);
            title.setTextSize(15f);
            title.setTextColor(p.text);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            int readingAt = readingChapter();
            int ordNow = ord - 1;
            if (readingAt == ordNow && readingAt > 0) {
                TextView dot = new TextView(DetailActivity.this);
                dot.setText("在读");
                dot.setTextSize(10.5f);
                dot.setTextColor(p.accent);
                dot.setBackground(Ui.bg(p.accentSoft, Ui.dp(DetailActivity.this, 5)));
                dot.setPadding(Ui.dp(DetailActivity.this, 6), Ui.dp(DetailActivity.this, 2), Ui.dp(DetailActivity.this, 6), Ui.dp(DetailActivity.this, 2));
                row.addView(dot);
            }
            holder.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return holder;
        }
    }
}
