package com.yg.lightread;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 书库：搜索框 + 分类胶囊 + 书目列表；出错时把错误做成卡片，带一键重试。 */
public class StoreTab extends LinearLayout {

    private final Activity act;
    private final Ui.Pal p;
    private final ListView list;
    private final BookAdapter adapter;
    private final TextView status;
    private final LinearLayout chipBar;
    private final FrameLayout stack;
    private LinearLayout bodyCard;
    private final LinearLayout errorCard;
    private final TextView errorText;
    private final EditText et;
    private FrameLayout emptyView;
    private int activeClass = 0;
    private Runnable retry;
    private int searchMode = Wenku.BY_NAME;
    private TabView tabName;
    private TabView tabAuthor;
    /** 每次发起加载自增；回来的结果序号不匹配就丢弃（避免旧请求盖掉新内容）。 */
    private int loadSeq = 0;
    /** 排行榜 key（null = 按分类浏览），对应 Wenku.TOP_KEYS。 */
    private String topKey = null;
    private TextView rankBtn, filterBtn;
    /** 筛选：0 全部 / 1 连载中 / 2 已完结。 */
    private int filterStatus = 0;
    /** 筛选：0 不限 / 1 30万+ / 2 60万+ / 3 100万+。 */
    private int filterLen = 0;
    /** 站点返回的原始列表；筛选只在本地过一遍，不重新请求。 */
    private List<Models.Book> rawBooks = new ArrayList<Models.Book>();

    public StoreTab(Activity a, Ui.Pal pal) {
        super(a);
        act = a;
        p = pal;
        searchMode = Store.get(a).searchMode();
        Wenku.onBrowserBooks = new Runnable() {
            public void run() { applyBrowserBooks(); }
        };
        setOrientation(VERTICAL);
        setBackgroundColor(pal.bg);

        addView(Widgets.largeTitle(a, "书库", pal.text));

        // 站点提示 + 刷新
        LinearLayout headRow = new LinearLayout(a);
        headRow.setOrientation(HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        headRow.setPadding(Ui.dp(a, Ui.GUTTER + 2), 0, Ui.dp(a, Ui.GUTTER), Ui.dp(a, 10));
        TextView host = new TextView(a);
        host.setText(siteHost());
        host.setTextSize(12.5f);
        host.setTextColor(pal.sub);
        host.setSingleLine(true);
        host.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        headRow.addView(host, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refresh = new TextView(a);
        refresh.setText("刷新");
        refresh.setTextSize(13f);
        refresh.setTypeface(Ui.medium());
        refresh.setTextColor(pal.accent);
        refresh.setPadding(Ui.dp(a, 8), Ui.dp(a, 2), 0, Ui.dp(a, 2));
        refresh.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                loadCategories();
                loadCurrent();
            }
        });
        headRow.addView(refresh);
        addView(headRow);

        // 搜索框
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(Ui.bg(pal.card, Ui.dp(a, Ui.R_FIELD), 1, pal.dark ? pal.sep : 0xFFECECF1));
        bar.setPadding(Ui.dp(a, 12), Ui.dp(a, 2), Ui.dp(a, 8), Ui.dp(a, 2));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 46));
        blp.leftMargin = Ui.dp(a, Ui.GUTTER);
        blp.rightMargin = Ui.dp(a, Ui.GUTTER);
        bar.setLayoutParams(blp);

        ImageView si = new ImageView(a);
        si.setImageDrawable(Icons.of(Icons.SEARCH, pal.sub));
        bar.addView(si, new LinearLayout.LayoutParams(Ui.dp(a, 17), Ui.dp(a, 17)));

        et = new EditText(a);
        et.setHint("搜索书名，输入书号可直接打开");
        et.setHintTextColor(Ui.alpha(pal.sub, 0.9f));
        et.setTextColor(pal.text);
        et.setTextSize(15.5f);
        et.setBackgroundColor(0x00000000);
        et.setSingleLine(true);
        et.setPadding(Ui.dp(a, 9), 0, 0, 0);
        et.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent e) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH || (e != null && e.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER)) {
                    String key = et.getText().toString().trim();
                    if (key.length() > 0) search(key);
                    return true;
                }
                return false;
            }
        });
        bar.addView(et, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView clearBtn = new TextView(a);
        clearBtn.setText("清除");
        clearBtn.setTextSize(12.5f);
        clearBtn.setTextColor(pal.sub);
        clearBtn.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));
        clearBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                et.setText("");
                hideError();
                loadCurrent();
            }
        });
        bar.addView(clearBtn);
        addView(bar);

        // 搜索范围：书名 / 作者。两个文字页签 + 下划线，刻意不用胶囊，免得和下面的分类胶囊撞在一起
        LinearLayout modeRow = new LinearLayout(a);
        modeRow.setOrientation(HORIZONTAL);
        modeRow.setGravity(Gravity.CENTER_VERTICAL);
        modeRow.addView(makeTab(false));
        LinearLayout.LayoutParams mid = new LinearLayout.LayoutParams(Ui.dp(a, 20), Ui.dp(a, 1));
        modeRow.addView(new View(a), mid);
        modeRow.addView(makeTab(true));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.leftMargin = Ui.dp(a, Ui.GUTTER + 2);
        mlp.rightMargin = Ui.dp(a, Ui.GUTTER + 2);
        mlp.topMargin = Ui.dp(a, 10);
        addView(modeRow, mlp);
        applyMode();

        // 排行榜 / 筛选：两个文字胶囊。放在搜索范围下面单独一行，不去挤分类胶囊
        LinearLayout tools = new LinearLayout(a);
        tools.setOrientation(HORIZONTAL);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(a, Ui.GUTTER + 2);
        tlp.topMargin = Ui.dp(a, 8);

        rankBtn = toolPill("排行榜");
        rankBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickRank(); }
        });
        tools.addView(rankBtn);

        filterBtn = toolPill("筛选");
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.leftMargin = Ui.dp(a, 8);
        filterBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickFilter(); }
        });
        tools.addView(filterBtn, flp);
        addView(tools, tlp);
        refreshPills();

        chipBar = new LinearLayout(a);
        chipBar.setOrientation(HORIZONTAL);
        chipBar.setPadding(Ui.dp(a, Ui.GUTTER - 4), Ui.dp(a, 4), Ui.dp(a, Ui.GUTTER - 4), Ui.dp(a, 4));
        HorizontalScrollView hsv = new HorizontalScrollView(a);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setClipToPadding(false);
        hsv.addView(chipBar);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(a, 8);
        addView(hsv, hlp);

        status = new TextView(a);
        status.setTextSize(12.5f);
        status.setTextColor(pal.sub);
        status.setPadding(Ui.dp(a, Ui.GUTTER + 2), Ui.dp(a, 10), Ui.dp(a, Ui.GUTTER), Ui.dp(a, 6));

        list = new ListView(a);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setVerticalScrollBarEnabled(false);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0));
        list.setCacheColorHint(0x00000000);
        list.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 8));
        list.setClipToPadding(false);
        adapter = new BookAdapter(a, pal);
        adapter.showHint = false;
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Models.Book b = (Models.Book) adapter.getItem(position);
                Intent i = new Intent(act, DetailActivity.class);
                i.putExtra("aid", b.aid);
                i.putExtra("title", b.title);
                i.putExtra("author", b.author);
                act.startActivity(i);
                Ui.fadeOpen(act);
            }
        });

        LinearLayout body = Widgets.cardBare(a, pal, Ui.R_CARD);
        bodyCard = body;
        body.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        errorCard = buildErrorCard();
        errorCard.setVisibility(View.GONE);

        stack = new FrameLayout(a);
        stack.setPadding(Ui.dp(a, Ui.GUTTER), 0, Ui.dp(a, Ui.GUTTER), Ui.dp(a, 12));
        stack.addView(body, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        stack.addView(errorCard, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        errorText = (TextView) errorCard.getTag();

        // 搜索/分类没有结果时用空态顶掉那张空白卡片，别让用户对着一块白板
        emptyView = new FrameLayout(a);
        emptyView.setVisibility(View.GONE);
        stack.addView(emptyView, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        addView(status, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        slp.topMargin = Ui.dp(a, 2);
        addView(stack, slp);

        loadCategories();
        loadCurrent();
    }

    /** 工具条上的小胶囊：默认描边 + 强调色文字，选中后变成实心。 */
    private TextView toolPill(String label) {
        TextView t = new TextView(act);
        t.setText(label);
        t.setTextSize(13.5f);
        t.setTypeface(Ui.medium());
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setPadding(Ui.dp(act, 14), Ui.dp(act, 8), Ui.dp(act, 14), Ui.dp(act, 8));
        return t;
    }

    private String siteHost() {
        String b = Store.get(act).siteBase();
        return b.replaceFirst("^https?://", "");
    }

    private LinearLayout buildErrorCard() {
        final LinearLayout card = Widgets.cardBare(act, p, Ui.R_CARD);
        card.setPadding(Ui.dp(act, 14), Ui.dp(act, 10), Ui.dp(act, 14), Ui.dp(act, 18));

        ImageView icon = new ImageView(act);
        icon.setImageDrawable(Icons.of(Icons.WARN, Ui.alpha(p.red, 0.9f)));
        card.addView(icon, new LinearLayout.LayoutParams(Ui.dp(act, 28), Ui.dp(act, 28)));

        TextView t = new TextView(act);
        t.setTextSize(14f);
        t.setTextColor(p.text);
        t.setLineSpacing(Ui.dp(act, 4), 1f);
        t.setPadding(0, Ui.dp(act, 10), 0, Ui.dp(act, 6));
        card.addView(t);

        LinearLayout btns = new LinearLayout(act);
        btns.setOrientation(HORIZONTAL);
        TextView again = Widgets.pillButton(act, "重试", p.accent, p.onAccent);
        again.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                hideError();
                if (retry != null) retry.run();
            }
        });
        btns.addView(again, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView web = Widgets.pillButton(act, "浏览器验证", p.chip, p.text);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.leftMargin = Ui.dp(act, 10);
        web.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                act.startActivityForResult(new Intent(act, WebPassActivity.class), 9001);
            }
        });
        btns.addView(web, wlp);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(act, 4);
        card.addView(btns, blp);
        card.setTag(t);
        return card;
    }

    private void showEmpty(String title, String note) {
        showEmpty(title, note, null, null);
    }

    private void showEmpty(String title, String note, String action, View.OnClickListener onClick) {
        showEmpty(title, note, action, onClick, null);
    }

    /** key 非空时，空态里多给一个「用浏览器内核搜」的出口（站点的 search.php 可能只对 WebView 好使）。 */
    private void showEmpty(String title, String note, String action, View.OnClickListener onClick, final String key) {
        showEmpty(title, note, action, onClick, key, false);
    }

    /** browserFirst=true：站点只回空壳页时，把「用浏览器内核搜」放主按钮，切范围降级成次要按钮。 */
    private void showEmpty(String title, String note, String action, View.OnClickListener onClick,
                          final String key, boolean browserFirst) {
        if (emptyView == null) return;
        emptyView.removeAllViews();
        boolean hasKey = key != null && key.length() > 0;
        if (browserFirst && hasKey) {
            LinearLayout box = Widgets.emptyState(act, Icons.SEARCH, title, note, "用浏览器内核搜",
                    p.text, p.sub, p.accent, new View.OnClickListener() {
                        public void onClick(View v) { openBrowserSearch(key); }
                    });
            if (action != null && action.length() > 0) {
                TextView alt = Widgets.pillButton(act, action, p.chip, p.text);
                alt.setOnClickListener(onClick);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = Ui.dp(act, 10);
                box.addView(alt, lp);
            }
            emptyView.addView(box, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            emptyView.setVisibility(View.VISIBLE);
            if (bodyCard != null) bodyCard.setVisibility(View.GONE);
            return;
        }
        LinearLayout box = Widgets.emptyState(act, Icons.SEARCH, title, note, action,
                p.text, p.sub, p.accent, onClick);
        if (hasKey) {
            TextView b = Widgets.pillButton(act, "用浏览器内核搜", p.chip, p.text);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { openBrowserSearch(key); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(act, 10);
            box.addView(b, lp);
        }
        emptyView.addView(box, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        emptyView.setVisibility(View.VISIBLE);
        if (bodyCard != null) bodyCard.setVisibility(View.GONE);
    }

    /** 站点只对登录用户开放：给登录 + 浏览器内核两个出口。 */
    private void showLoginEmpty(final String key) {
        if (emptyView == null) return;
        emptyView.removeAllViews();
        LinearLayout box = Widgets.emptyState(act, Icons.PERSON, "站点要求先登录",
                "文库现在对游客基本关门了，先在浏览器里登录一次，App 会沿用那边的 Cookie，之后搜索和目录都能用。",
                "去浏览器登录", p.text, p.sub, p.accent, new View.OnClickListener() {
                    public void onClick(View v) { openLogin(); }
                });
        TextView alt = Widgets.pillButton(act, "用浏览器内核搜", p.chip, p.text);
        alt.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openBrowserSearch(key); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(act, 10);
        box.addView(alt, lp);
        emptyView.addView(box, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        emptyView.setVisibility(View.VISIBLE);
        if (bodyCard != null) bodyCard.setVisibility(View.GONE);
    }

    private void openLogin() {
        Intent i = new Intent(act, WebPassActivity.class);
        i.putExtra(WebPassActivity.EXTRA_URL, Store.get(act).siteBase() + "/login.php");
        act.startActivityForResult(i, 9001);
        Ui.fadeOpen(act);
    }

    private void openBrowserSearch(String key) {
        Intent i = new Intent(act, WebSearchActivity.class);
        i.putExtra(WebSearchActivity.EXTRA_KEY, key);
        i.putExtra(WebSearchActivity.EXTRA_AUTHOR, searchMode == Wenku.BY_AUTHOR);
        act.startActivity(i);
        Ui.fadeOpen(act);
    }

    /** 从浏览器内核回来：把抓到的书目直接铺到列表里。 */
    public void onShown() {
        applyBrowserBooks();
    }

    private void applyBrowserBooks() {
        List<Models.Book> books = Wenku.browserBooks;
        if (books == null || books.isEmpty()) return;
        Wenku.browserBooks = null;
        loadSeq++;
        try {
            hideError();
            hideEmpty();
            setBooks(books);
            status.setVisibility(View.VISIBLE);
            status.setText("浏览器内核抓到 " + books.size() + " 本");
            list.setSelection(0);
        } catch (Throwable t) {
            Crash.save(act, t);
        }
    }

    private void hideEmpty() {
        if (emptyView != null) emptyView.setVisibility(View.GONE);
        if (bodyCard != null) bodyCard.setVisibility(View.VISIBLE);
    }

    private void showError(String msg, Runnable again) {
        retry = again;
        errorText.setText(msg);
        errorCard.setVisibility(View.VISIBLE);
        if (emptyView != null) emptyView.setVisibility(View.GONE);
        if (bodyCard != null) bodyCard.setVisibility(View.GONE);
        status.setVisibility(View.GONE);
    }

    private void hideError() {
        errorCard.setVisibility(View.GONE);
        if (emptyView != null) emptyView.setVisibility(View.GONE);
        if (bodyCard != null) bodyCard.setVisibility(View.VISIBLE);
        status.setVisibility(View.VISIBLE);
    }

    private void loadCategories() {
        Jobs.run(new Jobs.Task<List<Models.Cat>>() {
            public List<Models.Cat> run() throws Exception { return Wenku.categories(); }
        }, new Jobs.Done<List<Models.Cat>>() {
            public void ok(List<Models.Cat> cats) {
                chipBar.removeAllViews();
                for (int i = 0; i < cats.size(); i++) {
                    final Models.Cat cat = cats.get(i);
                    TextView chip = Widgets.chip(act, cat.name, cat.id == activeClass, p);
                    chip.setTag(cat.id);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.rightMargin = Ui.dp(act, 8);
                    chip.setLayoutParams(lp);
                    chip.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View v) {
                            activeClass = cat.id;
                            topKey = null;
                            refreshPills();
                            refreshChips();
                            loadCurrent();
                        }
                    });
                    chipBar.addView(chip);
                }
            }
        });
    }

    private void refreshChips() {
        for (int i = 0; i < chipBar.getChildCount(); i++) {
            View v = chipBar.getChildAt(i);
            if (v instanceof TextView && v.getTag() != null) {
                TextView t = (TextView) v;
                boolean sel = topKey == null && ((Integer) t.getTag()) == activeClass;
                t.setBackground(sel ? Ui.pill(p.accent) : Ui.bg(p.card, 9999f, 1, p.dark ? p.sep : 0xFFE6E6EC));
                t.setTextColor(sel ? p.onAccent : p.text);
            }
        }
    }

    /** 搜索范围页签：文字自己画下划线。宽度跟着文字走，不会被下划线的定宽挤掉字。 */
    private final class TabView extends TextView {
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean active;

        TabView(boolean author) {
            super(act);
            setText(author ? "作者" : "书名");
            setTextSize(13.5f);
            setIncludeFontPadding(false);
            setGravity(Gravity.CENTER);
            setPadding(Ui.dp(act, 8), Ui.dp(act, 7), Ui.dp(act, 8), Ui.dp(act, 8));
            line.setColor(p.accent);
            setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    setSearchMode(((TabView) v).author ? Wenku.BY_AUTHOR : Wenku.BY_NAME, true);
                }
            });
        }

        boolean author;

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            if (!active) return;
            float h = Math.max(2f, Ui.dp(act, 1.2f));
            c.drawRect(Ui.dp(act, 6), getHeight() - h, getWidth() - Ui.dp(act, 6), getHeight(), line);
        }
    }

    private View makeTab(boolean author) {
        TabView t = new TabView(author);
        t.author = author;
        if (author) tabAuthor = t; else tabName = t;
        return t;
    }

    private void applyMode() {
        if (tabName == null) return;
        boolean byAuthor = searchMode == Wenku.BY_AUTHOR;
        tabName.active = !byAuthor;
        tabAuthor.active = byAuthor;
        tabName.setTextColor(byAuthor ? p.sub : p.text);
        tabName.setTypeface(byAuthor ? android.graphics.Typeface.DEFAULT : Ui.medium());
        tabAuthor.setTextColor(byAuthor ? p.text : p.sub);
        tabAuthor.setTypeface(byAuthor ? Ui.medium() : android.graphics.Typeface.DEFAULT);
        tabName.invalidate();
        tabAuthor.invalidate();
        et.setHint(byAuthor ? "搜索作者名，如「铃原千夏」" : "搜索书名，输入书号可直接打开");
    }

    /** 切换搜索范围；已经有关键词就顺手重搜一次，省得再按回车。 */
    private void setSearchMode(int mode, boolean research) {
        if (searchMode == mode && !research) { applyMode(); return; }
        searchMode = mode;
        Store.get(act).setSearchMode(mode);
        applyMode();
        String key = et.getText().toString().trim();
        if (research && key.length() > 0) search(key);
    }

    private void search(final String key) {
        if (key.matches("\\d{1,6}")) {
            Intent i = new Intent(act, DetailActivity.class);
            i.putExtra("aid", Integer.parseInt(key));
            i.putExtra("title", "");
            act.startActivity(i);
            Ui.fadeOpen(act);
            return;
        }
        final int mode = searchMode;
        final boolean byAuthor = mode == Wenku.BY_AUTHOR;
        final int seq = ++loadSeq;
        WebSearchEngine.cancel();
        CoverFetch.cancel();
        status.setVisibility(View.VISIBLE);
        status.setText((byAuthor ? "查找作者「" : "搜索「") + key + "」…");
        Jobs.run(new Jobs.Task<List<Models.Book>>() {
            public List<Models.Book> run() throws Exception { return Wenku.search(key, mode); }
        }, new Jobs.Done<List<Models.Book>>() {
            public void ok(List<Models.Book> books) {
              if (seq != loadSeq) return;
              try {
                hideError();
                setBooks(books);
                if (!books.isEmpty()) {
                    status.setText((byAuthor ? "作者「" : "「") + key + "」找到 " + books.size() + " 本");
                    hideEmpty();
                    list.setSelection(0);
                    return;
                }
                // 站点对普通请求只回 42 字节占位页：直接换浏览器内核在后台再搜一次，页面不用跳。
                if (Wenku.lastMiss == Wenku.MISS_BLOCK) {
                    browserSearch(key, byAuthor, seq);
                    return;
                }
                status.setVisibility(View.GONE);
                final int other = byAuthor ? Wenku.BY_NAME : Wenku.BY_AUTHOR;
                if (Wenku.lastMiss == Wenku.MISS_LOGIN) {
                    showLoginEmpty(key);
                    return;
                }
                boolean blocked = Wenku.lastMiss == Wenku.MISS_BLOCK;
                showEmpty(byAuthor ? "没有找到作者「" + key + "」" : "没有找到「" + key + "」这本书",
                        blocked ? "站点这次只回了一个几十字节的占位页，要用浏览器内核真实加载一次才拿得到书目"
                                : (byAuthor ? "换个笔名试试，或者改成按书名搜索" : "换个书名试试，或者改成按作者搜索"),
                        byAuthor ? "改按书名搜索" : "改按作者搜索",
                        new View.OnClickListener() {
                            public void onClick(View v) { setSearchMode(other, true); }
                        }, key, blocked);
              } catch (Throwable t) {
                Crash.save(act, t);
                showError("搜索结果渲染失败：" + t, new Runnable() { public void run() { search(key); } });
              }
            }
        }, new Jobs.Fail() {
            public void err(Exception e) {
                if (seq != loadSeq) return;
                showError(friendly(e), new Runnable() {
                    public void run() { search(key); }
                });
            }
        });
    }

    /** 普通请求被占位页挡住时，自动改用后台浏览器内核搜一次，结果直接铺到列表里。 */
    private void browserSearch(final String key, final boolean byAuthor, final int seq) {
        status.setVisibility(View.VISIBLE);
        status.setText("站点挡住了普通请求，正在用浏览器内核搜…");
        hideEmpty();
        if (bodyCard != null) bodyCard.setVisibility(View.VISIBLE);
        WebSearchEngine.run(act, key, byAuthor, new WebSearchEngine.Callback() {
            public void onBooks(List<Models.Book> books) {
                if (seq != loadSeq) return;
                try {
                    hideError();
                    hideEmpty();
                    setBooks(books);
                    status.setVisibility(View.VISIBLE);
                    status.setText((byAuthor ? "作者「" : "「") + key + "」找到 " + books.size() + " 本");
                    list.setSelection(0);
                    fillCovers(books);
                } catch (Throwable t) {
                    Crash.save(act, t);
                }
            }

            public void onFail(final String why) {
                if (seq != loadSeq) return;
                status.setVisibility(View.GONE);
                showEmpty(byAuthor ? "没有搜到作者「" + key + "」" : "没有搜到「" + key + "」这本书",
                        "浏览器内核这次也没拿到书目（" + why + "）。可以点下面再试一次，或者在网页里自己搜。",
                        "用浏览器内核搜（手动）",
                        new View.OnClickListener() {
                            public void onClick(View v) { openBrowserSearch(key); }
                        }, key, true);
            }
        });
    }

    /** 当前视角：有排行 key 就加载榜单，否则加载分类。 */
    private void loadCurrent() {
        if (topKey != null) loadTop(topKey);
        else browse(activeClass);
    }

    private void browse(final int classId) {
        if (topKey != null) { loadTop(topKey); return; }
        browseClass(classId);
    }

    private void browseClass(final int classId) {
        final int seq = ++loadSeq;
        status.setVisibility(View.VISIBLE);
        status.setText("加载中…");
        Jobs.run(new Jobs.Task<List<Models.Book>>() {
            public List<Models.Book> run() throws Exception { return Wenku.browse(classId, 1); }
        }, new Jobs.Done<List<Models.Book>>() {
            public void ok(List<Models.Book> books) {
                if (seq != loadSeq) return;
                hideError();
                setBooks(books);
                if (books.isEmpty() && Wenku.lastMiss == Wenku.MISS_BLOCK) {
                    browserBrowse(classId, seq);
                    return;
                }
                if (books.isEmpty()) {
                    status.setVisibility(View.VISIBLE);
                    status.setText("这个分类暂时没有内容");
                    showEmpty("这一类暂时没有内容", "换一个分类，或者直接搜索书名");
                } else {
                    status.setVisibility(View.GONE);
                    hideEmpty();
                }
            }
        }, new Jobs.Fail() {
            public void err(Exception e) {
                if (seq != loadSeq) return;
                showError(friendly(e), new Runnable() {
                    public void run() { browse(classId); }
                });
            }
        });
    }

    /** 搜索结果行里没有封面图：后台逐本打开详情页，抠到一张换一张。 */
    private void fillCovers(final List<Models.Book> books) {
        boolean need = false;
        for (int i = 0; i < books.size(); i++) {
            if (books.get(i).cover == null || books.get(i).cover.length() == 0) { need = true; break; }
        }
        if (!need) return;
        CoverFetch.run(act, books, new CoverFetch.Callback() {
            public void onCover(int aid, String url) {
                for (int i = 0; i < books.size(); i++) {
                    if (books.get(i).aid == aid) { books.get(i).cover = url; break; }
                }
                adapter.notifyDataSetChanged();
            }

            public void onDone() { }
        });
    }

    /** 分类页同样可能被占位页挡住：交给后台浏览器内核加载一次。 */
    private void browserBrowse(final int classId, final int seq) {
        status.setVisibility(View.VISIBLE);
        status.setText("站点挡住了普通请求，正在用浏览器内核加载分类…");
        hideEmpty();
        if (bodyCard != null) bodyCard.setVisibility(View.VISIBLE);
        String url = Store.get(act).siteBase() + "/modules/article/articlelist.php?class=" + classId;
        WebSearchEngine.runUrl(act, url, new WebSearchEngine.Callback() {
            public void onBooks(List<Models.Book> books) {
                if (seq != loadSeq) return;
                try {
                    hideError();
                    hideEmpty();
                    setBooks(books);
                    status.setVisibility(View.VISIBLE);
                    status.setText("浏览器内核加载到 " + books.size() + " 本");
                    list.setSelection(0);
                } catch (Throwable t) {
                    Crash.save(act, t);
                }
            }

            public void onFail(final String why) {
                if (seq != loadSeq) return;
                status.setVisibility(View.GONE);
                showEmpty("这一类暂时没有内容",
                        "浏览器内核也没加载出来（" + why + "）。换个分类，或者直接搜书名。", null, null, null, false);
            }
        });
    }

    // ==================================================================
    //  排行榜 / 筛选
    // ==================================================================

    private static final String[] STATUS_NAMES = { "全部", "连载中", "已完结" };
    private static final String[] LEN_NAMES = { "不限", "30 万字以上", "60 万字以上", "100 万字以上" };

    /** 两个胶囊的选中态：排行榜显示当前榜名，筛选只在有条件下才点亮。 */
    private void refreshPills() {
        int border = p.dark ? p.sep : 0xFFE6E6EC;
        if (rankBtn != null) {
            boolean on = topKey != null;
            rankBtn.setText(on ? "排行 · " + Wenku.TOP_NAMES[topIndex()] : "排行榜");
            rankBtn.setTextColor(on ? p.onAccent : p.accent);
            rankBtn.setBackground(on ? Ui.pill(p.accent) : Ui.bg(p.card, 9999f, 1, border));
        }
        if (filterBtn != null) {
            boolean on = filterStatus != 0 || filterLen != 0;
            filterBtn.setText(on ? "已筛选" : "筛选");
            filterBtn.setTextColor(on ? p.onAccent : p.accent);
            filterBtn.setBackground(on ? Ui.pill(p.accent) : Ui.bg(p.card, 9999f, 1, border));
        }
    }

    private int topIndex() {
        for (int i = 0; i < Wenku.TOP_KEYS.length; i++) if (Wenku.TOP_KEYS[i].equals(topKey)) return i;
        return 0;
    }

    /** 排行榜：站点 toplist.php 的六个榜；第一项是撤销。 */
    private void pickRank() {
        String[] items = new String[Wenku.TOP_NAMES.length + 1];
        items[0] = "回到分类浏览";
        for (int i = 0; i < Wenku.TOP_NAMES.length; i++) items[i + 1] = "按" + Wenku.TOP_NAMES[i] + "排行";
        int sel = topKey == null ? 0 : topIndex() + 1;
        Sheet.list(act, "排行榜", items, sel, new Sheet.Picked() {
            public void onPick(int index) {
                if (index == 0) {
                    topKey = null;
                } else {
                    topKey = Wenku.TOP_KEYS[index - 1];
                    activeClass = 0;
                }
                filterStatus = 0;
                filterLen = 0;
                refreshPills();
                refreshChips();
                loadCurrent();
            }
        });
    }

    /** 筛选：状态 + 字数，点一下就生效，不重新请求。 */
    private void pickFilter() {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(act, 20), Ui.dp(act, 4), Ui.dp(act, 20), Ui.dp(act, 6));

        box.addView(Widgets.sectionTitle(act, "连载状态", p.sub));
        final FlowRow stRow = chipRow(STATUS_NAMES, statusLabels(), filterStatus, true);
        box.addView(stRow);

        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gap.topMargin = Ui.dp(act, 14);
        box.addView(Widgets.sectionTitle(act, "字数", p.sub), gap);
        final FlowRow lnRow = chipRow(LEN_NAMES, filterLen, false);
        box.addView(lnRow);

        // 这批书目到底有没有可筛的信息：站点列表页经常不给状态和字数，
        // 不给的时候筛选就是「筛了不动」，得提前说清楚，别让人以为按钮坏了。
        boolean known = false;
        for (int i = 0; i < rawBooks.size(); i++) {
            Models.Book b = rawBooks.get(i);
            if (b == null) continue;
            if ((b.status != null && b.status.length() > 0) || (b.chars != null && b.chars.length() > 0)) { known = true; break; }
        }

        TextView note = new TextView(act);
        note.setText(rawBooks.isEmpty() ? "列表还没加载出来，等书目出来再筛。"
                : (known ? statusMix() + "\n站点没标状态或字数的书会保留。"
                         : "这个列表站点没给状态和字数，选了可能看不出变化。换一批书目再试更准。"));
        note.setTextSize(11.5f);
        note.setTextColor(Ui.alpha(p.sub, 0.9f));
        note.setLineSpacing(Ui.dp(act, 3), 1f);
        note.setPadding(0, Ui.dp(act, 12), 0, 0);
        box.addView(note);

        // 重置放成正文里的小字，主按钮留给「完成」——主按钮叫「重置」时，
        // 选完条件顺手一按就把刚选的全清了，看起来就像「筛选没反应」。
        TextView reset = new TextView(act);
        reset.setText("清除筛选条件");
        reset.setTextSize(13f);
        reset.setTypeface(Ui.medium());
        reset.setTextColor(p.accent);
        reset.setGravity(Gravity.RIGHT);
        reset.setIncludeFontPadding(false);
        reset.setPadding(0, Ui.dp(act, 14), 0, 0);
        reset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                filterStatus = 0;
                filterLen = 0;
                paintChips(stRow, STATUS_NAMES, 0);
                paintChips(lnRow, LEN_NAMES, 0);
                afterFilterChanged();
            }
        });
        box.addView(reset);

        Sheet.show(act, "筛选", null, box, "完成", new Sheet.Done() {
            public void done() { /* 选的时候已经生效了 */ }
        });
    }

    private FlowRow chipRow(final String[] names, int sel, final boolean isStatus) {
        return chipRow(names, null, sel, isStatus);
    }

    private FlowRow chipRow(final String[] names, final String[] labels, int sel, final boolean isStatus) {
        FlowRow row = new FlowRow(act, Ui.dp(act, 8), Ui.dp(act, 8));
        row.setPadding(0, Ui.dp(act, 8), 0, 0);
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView c = Widgets.chip(act, labels != null && i < labels.length ? labels[i] : names[i], i == sel, p);
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (isStatus) filterStatus = idx; else filterLen = idx;
                    View parent = (View) v.getParent();
                    if (parent instanceof ViewGroup) paintChips((ViewGroup) parent, names, idx);
                    afterFilterChanged();
                }
            });
            row.addView(c);
        }
        return row;
    }

    private void paintChips(ViewGroup row, String[] names, int sel) {
        if (row == null) return;
        for (int i = 0; i < row.getChildCount(); i++) {
            View v = row.getChildAt(i);
            if (!(v instanceof TextView)) continue;
            TextView t = (TextView) v;
            boolean on = i == sel;
            t.setTextColor(on ? p.onAccent : p.text);
            t.setBackground(on ? Ui.pill(p.accent) : Ui.bg(p.card, 9999f, 1, p.dark ? p.sep : 0xFFE6E6EC));
        }
    }

    private void afterFilterChanged() {
        refreshPills();
        applyFilter();
        // 筛空了就别急着收空态：applyFilter 刚把「没有符合条件」立起来，
        // 这里无条件 hideEmpty 会把它按回去，界面上只剩一张空白卡片。
        if (!rawBooks.isEmpty() && adapter != null && adapter.getCount() > 0) {
            hideEmpty();
            hideError();
        }
    }

    /** 胶囊上带数量：一眼看出哪个条件筛得动、哪个是 0。 */
    private String[] statusLabels() {
        if (rawBooks.isEmpty()) return null;
        int run = 0, done = 0;
        for (int i = 0; i < rawBooks.size(); i++) {
            Models.Book b = rawBooks.get(i);
            if (b == null) continue;
            String s = b.status == null ? "" : b.status;
            if (s.contains("连载")) run++;
            else if (s.contains("完结")) done++;
        }
        return new String[] { "全部 " + rawBooks.size(), "连载中 " + run, "已完结 " + done };
    }

    /** 这批书在站点上到底标了什么，直接算给用户看——省得「筛了不动」变成猜谜。 */
    private String statusMix() {
        int run = 0, done = 0, none = 0, chars = 0;
        for (int i = 0; i < rawBooks.size(); i++) {
            Models.Book b = rawBooks.get(i);
            if (b == null) continue;
            String s = b.status == null ? "" : b.status;
            if (s.contains("连载")) run++;
            else if (s.contains("完结")) done++;
            else none++;
            if (b.chars != null && b.chars.length() > 0) chars++;
        }
        return "这批 " + rawBooks.size() + " 本：连载中 " + run + "、已完结 " + done
                + "、未标注 " + none + "；字数标注 " + chars + " 本。";
    }

    /** 站点给的是原始列表，筛选只在本地过一遍：不破坏「找到 N 本」的语义。 */
    private void setBooks(List<Models.Book> books) {
        rawBooks = books == null ? new ArrayList<Models.Book>() : books;
        applyFilter();
    }

    private void applyFilter() {
        List<Models.Book> out = new ArrayList<Models.Book>();
        for (int i = 0; i < rawBooks.size(); i++) {
            if (passFilter(rawBooks.get(i))) out.add(rawBooks.get(i));
        }
        adapter.setData(out);
        boolean filtering = filterStatus != 0 || filterLen != 0;
        if (filtering && !rawBooks.isEmpty()) {
            status.setVisibility(View.VISIBLE);
            status.setText("筛出 " + out.size() + " / " + rawBooks.size() + " 本 · " + filterSummary());
        }
        if (filtering && !rawBooks.isEmpty() && out.isEmpty()) {
            String head = filterLen == 0
                    ? ("这 " + rawBooks.size() + " 本里没有「" + STATUS_NAMES[filterStatus] + "」")
                    : "这些书都不符合筛选条件";
            showEmpty(head, statusMix() + "\n放宽一点，或者清除筛选。", "清除筛选",
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            filterStatus = 0;
                            filterLen = 0;
                            refreshPills();
                            applyFilter();
                            hideEmpty();
                        }
                    });
        }
    }

    private String filterSummary() {
        StringBuilder sb = new StringBuilder();
        if (filterStatus != 0) sb.append(STATUS_NAMES[filterStatus]);
        if (filterLen != 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(LEN_NAMES[filterLen]);
        }
        return sb.toString();
    }

    private boolean passFilter(Models.Book b) {
        if (b == null) return false;
        if (filterStatus == 1 && !(b.status != null && b.status.contains("连载"))) return false;
        if (filterStatus == 2 && !(b.status != null && b.status.contains("完结"))) return false;
        if (filterLen > 0) {
            long need = filterLen == 1 ? 300000L : (filterLen == 2 ? 600000L : 1000000L);
            long n = charsOf(b.chars);
            if (n > 0 && n < need) return false;
        }
        return true;
    }

    /** 「1234567字」「123.4万字」都认；认不出返回 0（当作未知，不参与筛选）。 */
    private long charsOf(String s) {
        if (s == null) return 0;
        String t = s.replace(" ", "").replace(",", "").replace("，", "");
        boolean wan = t.contains("万");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+(?:\\.\\d+)?)").matcher(t);
        if (!m.find()) return 0;
        try {
            double v = Double.parseDouble(m.group(1));
            if (wan) v *= 10000d;
            return (long) v;
        } catch (Exception e) {
            return 0;
        }
    }

    /** 排行榜走普通请求；被占位页挡住时同样换浏览器内核。 */
    private void loadTop(final String key) {
        final int seq = ++loadSeq;
        WebSearchEngine.cancel();
        CoverFetch.cancel();
        status.setVisibility(View.VISIBLE);
        status.setText("加载「" + (key.equals(topKey) ? Wenku.TOP_NAMES[topIndex()] : Wenku.TOP_NAMES[0]) + "」排行…");
        Jobs.run(new Jobs.Task<List<Models.Book>>() {
            public List<Models.Book> run() throws Exception { return Wenku.toplist(key); }
        }, new Jobs.Done<List<Models.Book>>() {
            public void ok(List<Models.Book> books) {
                if (seq != loadSeq) return;
                try {
                    hideError();
                    setBooks(books);
                    if (!books.isEmpty()) {
                        hideEmpty();
                        status.setVisibility(View.VISIBLE);
                        status.setText("排行榜 · " + Wenku.TOP_NAMES[topIndex()] + " · " + books.size() + " 本");
                        list.setSelection(0);
                        fillCovers(books);
                        return;
                    }
                    // 榜单和分类一样被站点挡：普通请求要么被 302 回登录页，要么是占位页。
                    // 只要本地有登录 Cookie，就说明不是「没登录」，直接换内核带着会话再取一次。
                    boolean hasCookie = Store.get(act).cookie().length() > 0 || Wenku.isLoggedIn();
                    if (Wenku.lastMiss == Wenku.MISS_BLOCK || (Wenku.lastMiss == Wenku.MISS_LOGIN && hasCookie)) {
                        browserTop(key, seq);
                        return;
                    }
                    if (Wenku.lastMiss == Wenku.MISS_LOGIN) {
                        status.setVisibility(View.GONE);
                        showEmpty("站点要求先登录", "排行榜和分类一样是登录后才开放的，先在浏览器里登录一次。",
                                "去浏览器登录", new View.OnClickListener() {
                                    public void onClick(View v) { openLogin(); }
                                });
                        return;
                    }
                    status.setVisibility(View.GONE);
                    showEmpty("这个榜暂时取不到内容", "站点没有返回榜单，稍后再试，或者换一个榜。");
                } catch (Throwable t) {
                    Crash.save(act, t);
                    showError("排行渲染失败：" + t, new Runnable() { public void run() { loadTop(key); } });
                }
            }
        }, new Jobs.Fail() {
            public void err(Exception e) {
                if (seq != loadSeq) return;
                String m = e == null ? null : e.getMessage();
                // 路径变了、或者站点对榜单单独返回 404：直接换内核再试一次，不把错误甩给用户
                if (m != null && m.contains("404")) { browserTop(key, seq); return; }
                showError(friendly(e), new Runnable() { public void run() { loadTop(key); } });
            }
        });
    }

    private void browserTop(final String key, final int seq) {
        status.setVisibility(View.VISIBLE);
        status.setText("站点挡住了普通请求，正在用浏览器内核加载榜单…");
        hideEmpty();
        if (bodyCard != null) bodyCard.setVisibility(View.VISIBLE);
        WebSearchEngine.runUrl(act, Wenku.toplistUrl(key), new WebSearchEngine.Callback() {
            public void onBooks(List<Models.Book> books) {
                if (seq != loadSeq) return;
                try {
                    hideError();
                    hideEmpty();
                    setBooks(books);
                    status.setVisibility(View.VISIBLE);
                    status.setText("排行榜 · " + Wenku.TOP_NAMES[topIndex()] + " · " + books.size() + " 本");
                    list.setSelection(0);
                    fillCovers(books);
                } catch (Throwable t) {
                    Crash.save(act, t);
                }
            }

            public void onFail(final String why) {
                if (seq != loadSeq) return;
                status.setVisibility(View.GONE);
                showEmpty("这个榜没加载出来", "浏览器内核也没拿到榜单（" + why + "）。如果内核里停在登录页，先在「我的 → 登录」里登一次再回来。");
            }
        });
    }

    private String friendly(Exception e) {
        String m = e.getMessage();
        if (m == null || m.length() == 0) m = "网络不通，检查一下站点地址";
        if (m.indexOf("人机验证") >= 0) return "站点要求人机验证。点「浏览器验证」在里面走一遍，完成后会自动重试。";
        return m;
    }
}
