package com.yg.lightread;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 阅读页：正文画在 ReaderView 上，上下两条带只在点中间时出现。
 * 顶部：返回 + 书名/章节 + 书架收藏；底部：章节滑杆 + 四个动作 + 排版抽屉。
 */
public class ReaderActivity extends Activity implements ReaderView.L {

    private ReaderView rv;
    private Ui.InkPal k;
    private Store st;

    private int aid;
    private String bookTitle = "";
    private String bookAuthor = "";
    private List<Models.Chapter> all = new ArrayList<Models.Chapter>();
    private List<Models.Chapter> text = new ArrayList<Models.Chapter>();
    private int index = 0;
    private final Map<String, String> cache = new HashMap<String, String>();

    private LinearLayout topBar, bottomBox, bottomBar, settingsBox, drawerHead;
    private ScrollView settingsScroll;
    private View topLine, bottomLine, scrim, topFade;
    private TextView titleView, subtitleView, chapterView, chapterCountView;
    private ImageView shelfIcon;
    private SlimSlider chapterSlider;
    private boolean menuShown;
    private boolean loading;
    private int startChapter;
    private int startPage;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        st = Store.get(this);
        aid = getIntent().getIntExtra("aid", 0);
        bookTitle = getIntent().getStringExtra("title");
        if (bookTitle == null) bookTitle = "";
        startChapter = getIntent().getIntExtra("chapter", 0);
        startPage = getIntent().getIntExtra("page", 0);

        k = Ui.inkPal(this);
        styleWindow();
        if (st.keepOn()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        applyBrightness(st.brightness());

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(k.bg);

        rv = new ReaderView(this);
        rv.setListener(this);
        rv.setInsets(Ui.statusHeight(this), Ui.navHeight(this));
        rv.applyStyle();
        root.addView(rv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        scrim = new View(this);
        scrim.setBackgroundColor(0xFF000000);
        scrim.setAlpha(0f);
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (settingsScroll.getVisibility() == View.VISIBLE) toggleSettings(); }
        });
        root.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildTopBar(root);
        buildBottom(root);

        setContentView(root);
        loadDetail();
    }

    private void styleWindow() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        getWindow().setStatusBarColor(k.panel);
        getWindow().setNavigationBarColor(k.panel);
        int flags = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        if (k.dark) flags = 0;
        else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private void applyBrightness(float v) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = v < 0 ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE : Ui.clampf(v, 0.02f, 1f);
        getWindow().setAttributes(lp);
    }

    // ---------------------------------------------------------------- 顶栏

    private void buildTopBar(FrameLayout root) {
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(k.panel);
        topBar.setPadding(Ui.dp(this, 6), Ui.statusHeight(this) + Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 8));
        topBar.setClickable(true);
        topBar.setAlpha(0f);
        topBar.setTranslationY(-Ui.dp(this, 10));

        ImageView back = new ImageView(this);
        back.setImageDrawable(Icons.of(Icons.BACK, k.panelText));
        setTap(back, 40, new Runnable() { public void run() { finish(); } });
        topBar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.leftMargin = Ui.dp(this, 8);
        topBar.addView(mid, mlp);

        titleView = new TextView(this);
        titleView.setText(bookTitle);
        titleView.setTextSize(14.5f);
        titleView.setTypeface(Ui.medium());
        titleView.setTextColor(k.panelText);
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mid.addView(titleView);

        subtitleView = new TextView(this);
        subtitleView.setTextSize(11.5f);
        subtitleView.setTextColor(k.sub);
        subtitleView.setSingleLine(true);
        subtitleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        subtitleView.setPadding(0, Ui.dp(this, 2), 0, 0);
        mid.addView(subtitleView);

        shelfIcon = new ImageView(this);
        setTap(shelfIcon, 40, new Runnable() { public void run() { toggleShelf(); } });
        topBar.addView(shelfIcon, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        updateShelfIcon();

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP;
        root.addView(topBar, lp);

        topLine = new View(this);
        topLine.setBackgroundColor(k.sep);
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.5f)));
        llp.gravity = Gravity.TOP;
        root.addView(topLine, llp);
        topLine.setAlpha(0f);
        topBar.post(new Runnable() {
            public void run() { ((FrameLayout.LayoutParams) topLine.getLayoutParams()).topMargin = topBar.getHeight(); topLine.requestLayout(); }
        });
    }

    private void setTap(View v, int sizeDp, final Runnable r) {
        v.setPadding(Ui.dp(this, (sizeDp - 20) / 2f), Ui.dp(this, (sizeDp - 20) / 2f), Ui.dp(this, (sizeDp - 20) / 2f), Ui.dp(this, (sizeDp - 20) / 2f));
        v.setBackground(Ui.ripple(Ui.alpha(k.panelText, 0.08f), Ui.dp(this, 9999f), null));
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) { r.run(); }
        });
    }

    private void updateShelfIcon() {
        boolean on = st.shelfItem(aid) != null;
        if (shelfIcon != null) shelfIcon.setImageDrawable(Icons.of(Icons.STAR, on ? k.accent : Ui.alpha(k.panelText, 0.55f)));
    }

    private void toggleShelf() {
        Models.ShelfItem it = st.shelfItem(aid);
        if (it == null) {
            Models.ShelfItem s = new Models.ShelfItem();
            s.aid = aid;
            s.title = bookTitle;
            s.author = bookAuthor;
            s.cover = "";
            s.chapterIndex = index;
            s.chapterTitle = text.isEmpty() ? "" : text.get(Math.min(index, text.size() - 1)).title;
            s.page = rv.page();
            s.total = text.size();
            s.ts = System.currentTimeMillis();
            st.upsert(s);
            Toast.makeText(this, "已加入书架", Toast.LENGTH_SHORT).show();
        } else {
            st.remove(aid);
            Toast.makeText(this, "已移出书架", Toast.LENGTH_SHORT).show();
        }
        updateShelfIcon();
    }

    // ---------------------------------------------------------------- 底栏

    private void buildBottom(FrameLayout root) {
        bottomBox = new LinearLayout(this);
        bottomBox.setOrientation(LinearLayout.VERTICAL);
        bottomBox.setClickable(true);
        bottomBox.setAlpha(0f);
        bottomBox.setTranslationY(Ui.dp(this, 14));
        bottomBox.setBackground(sheetBg());
        bottomBox.setElevation(Ui.dp(this, 14));

        drawerHead = new LinearLayout(this);
        drawerHead.setGravity(Gravity.CENTER);
        drawerHead.setVisibility(View.GONE);
        View grip = new View(this);
        grip.setBackground(Ui.bg(Ui.alpha(k.panelText, 0.16f), Ui.dp(this, 2)));
        drawerHead.addView(grip, new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 4)));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(this, 8);
        hlp.bottomMargin = Ui.dp(this, 6);
        bottomBox.addView(drawerHead, hlp);

        settingsScroll = new ScrollView(this);
        settingsScroll.setBackgroundColor(0x00000000);
        settingsScroll.setVerticalScrollBarEnabled(false);
        settingsScroll.setVisibility(View.GONE);
        settingsBox = buildSettings();
        settingsScroll.addView(settingsBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bottomBox.addView(settingsScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.VERTICAL);
        bottomBar.setBackgroundColor(0x00000000);
        bottomBar.setPadding(0, 0, 0, Ui.dp(this, 6) + Ui.navHeight(this) / 2);

        bottomLine = new View(this);
        bottomLine.setBackgroundColor(k.sep);
        bottomBar.addView(bottomLine, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.5f))));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), Ui.dp(this, 2));

        chapterView = new TextView(this);
        chapterView.setTextSize(13f);
        chapterView.setTypeface(Ui.medium());
        chapterView.setTextColor(k.panelText);
        chapterView.setSingleLine(true);
        chapterView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(chapterView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        chapterCountView = new TextView(this);
        chapterCountView.setTextSize(12f);
        chapterCountView.setTextColor(k.sub);
        chapterCountView.setPadding(Ui.dp(this, 12), 0, 0, 0);
        chapterCountView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        row.addView(chapterCountView);
        bottomBar.addView(row);

        chapterSlider = new SlimSlider(this);
        chapterSlider.setColors(Ui.alpha(k.panelText, 0.12f), k.panel, k.panel);
        chapterSlider.setAccent(k.accent);
        chapterSlider.setup(0f, 1f, 0f, new SlimSlider.OnChange() {
            public void onChange(float v, boolean user) {
                if (user) loadChapter(Ui.clamp(Math.round(v), 0, Math.max(0, text.size() - 1)), 0);
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 24));
        slp.leftMargin = Ui.dp(this, 8);
        slp.rightMargin = Ui.dp(this, 8);
        bottomBar.addView(chapterSlider, slp);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 4));
        btns.addView(action("目录", Icons.LIST, new Runnable() { public void run() { showDirectory(); } }));
        btns.addView(action("上一章", Icons.BACK, new Runnable() { public void run() { loadChapter(index - 1, 0); } }));
        btns.addView(action("下一章", Icons.CHEVRON, new Runnable() { public void run() { loadChapter(index + 1, 0); } }));
        btns.addView(action("排版", Icons.FONT, new Runnable() { public void run() { toggleSettings(); } }));
        bottomBar.addView(btns);

        bottomBox.addView(bottomBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        topFade = new View(this);
        topFade.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP,
                new int[] { k.panel, Ui.alpha(k.panel, 0f) }));
        topFade.setAlpha(0f);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 56));
        flp.gravity = Gravity.BOTTOM;
        root.addView(topFade, flp);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        root.addView(bottomBox, lp);

        bottomBox.post(new Runnable() {
            public void run() {
                ((FrameLayout.LayoutParams) topFade.getLayoutParams()).bottomMargin = bottomBox.getHeight();
                topFade.requestLayout();
            }
        });
    }

    private View action(String label, int glyph, final Runnable act) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 6));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(Icons.of(glyph, Ui.alpha(k.panelText, 0.9f)));
        col.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 21), Ui.dp(this, 21)));
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(11f);
        t.setTextColor(k.sub);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 5), 0, 0);
        col.addView(t);
        col.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { act.run(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        col.setLayoutParams(lp);
        return col;
    }

    // ---------------------------------------------------------------- 排版抽屉

    private LinearLayout buildSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 12));
        box.setClickable(true);

        box.addView(groupLabel("排版"));

        final TextView sizeVal = valueText();
        box.addView(stepper("字号", sizeVal, this, new Runnable() {
            public void run() {
                st.setFontSp(Ui.clampf(st.fontSp() - 1f, 13f, 34f));
                sizeVal.setText(String.valueOf((int) st.fontSp()));
                rv.applyStyle();
            }
        }, new Runnable() {
            public void run() {
                st.setFontSp(Ui.clampf(st.fontSp() + 1f, 13f, 34f));
                sizeVal.setText(String.valueOf((int) st.fontSp()));
                rv.applyStyle();
            }
        }));
        sizeVal.setText(String.valueOf((int) st.fontSp()));

        final TextView lineVal = valueText();
        box.addView(stepper("行距", lineVal, this, new Runnable() {
            public void run() {
                st.setLineMul(Ui.clampf(st.lineMul() - 0.05f, 1.2f, 2.4f));
                lineVal.setText(String.format("%.2f", st.lineMul()));
                rv.applyStyle();
            }
        }, new Runnable() {
            public void run() {
                st.setLineMul(Ui.clampf(st.lineMul() + 0.05f, 1.2f, 2.4f));
                lineVal.setText(String.format("%.2f", st.lineMul()));
                rv.applyStyle();
            }
        }));
        lineVal.setText(String.format("%.2f", st.lineMul()));

        final TextView paraVal = valueText();
        box.addView(stepper("段距", paraVal, this, new Runnable() {
            public void run() {
                st.setParaGap(Ui.clampf(st.paraGap() - 0.1f, 0f, 2.4f));
                paraVal.setText(String.format("%.2f", st.paraGap()));
                rv.applyStyle();
            }
        }, new Runnable() {
            public void run() {
                st.setParaGap(Ui.clampf(st.paraGap() + 0.1f, 0f, 2.4f));
                paraVal.setText(String.format("%.2f", st.paraGap()));
                rv.applyStyle();
            }
        }));
        paraVal.setText(String.format("%.2f", st.paraGap()));

        box.addView(groupLabel("字体"));
        Segmented fam = new Segmented(this);
        fam.setColors(Ui.alpha(k.panelText, 0.055f), Ui.alpha(k.accent, 0.16f), k.sub, k.accent);
        fam.setAccent(k.accent);
        fam.setup(new String[] { "默认", "衬线", "等宽" }, st.fontFamily(), new Segmented.OnSelect() {
            public void onSelect(int i) {
                st.setFontFamily(i);
                rv.applyStyle();
            }
        });
        box.addView(fam, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 32)));

        box.addView(groupLabel("底色"));
        int[] colors = inkColors();
        box.addView(Widgets.swatchRow(this, colors, colors[Ui.clamp(st.readerBg(), 0, colors.length - 1)],
                Ui.alpha(k.panelText, 0.28f), new Widgets.OnPick() {
                    public void onPick(int color) {
                        int[] cs = inkColors();
                        for (int i = 0; i < cs.length; i++) if (cs[i] == color) st.setReaderBg(i);
                        recreateReader();
                    }
                }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        box.addView(groupLabel("翻页"));
        Segmented animSeg = new Segmented(this);
        animSeg.setColors(Ui.alpha(k.panelText, 0.055f), Ui.alpha(k.accent, 0.16f), k.sub, k.accent);
        animSeg.setAccent(k.accent);
        animSeg.setup(new String[] { "无动画", "淡入", "滑动" }, st.pageAnim(), new Segmented.OnSelect() {
            public void onSelect(int i) {
                st.setPageAnim(i);
                rv.applyStyle();
            }
        });
        box.addView(animSeg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 32)));

        final TextView bl = valueText();
        LinearLayout blRow = new LinearLayout(this);
        blRow.setOrientation(LinearLayout.HORIZONTAL);
        blRow.setGravity(Gravity.CENTER_VERTICAL);
        blRow.addView(groupLabel("亮度"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bl.setText(st.brightness() < 0 ? "跟随系统" : Math.round(st.brightness() * 100) + "%");
        bl.setTextSize(12f);
        bl.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        blRow.addView(bl);
        box.addView(blRow);

        SlimSlider bs = new SlimSlider(this);
        bs.setColors(Ui.alpha(k.panelText, 0.12f), k.panel, k.panel);
        bs.setAccent(k.accent);
        float cur = st.brightness() < 0 ? 0f : st.brightness();
        bs.setup(0f, 1f, cur, new SlimSlider.OnChange() {
            public void onChange(float v, boolean user) {
                if (v < 0.04f) {
                    st.setBrightness(-1f);
                    bl.setText("跟随系统");
                    if (user) applyBrightness(-1f);
                } else {
                    st.setBrightness(v);
                    bl.setText(Math.round(v * 100) + "%");
                    if (user) applyBrightness(v);
                }
            }
        });
        box.addView(bs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 26)));

        LinearLayout volRow = new LinearLayout(this);
        volRow.setOrientation(LinearLayout.HORIZONTAL);
        volRow.setGravity(Gravity.CENTER_VERTICAL);
        volRow.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
        TextView vt = new TextView(this);
        vt.setText("音量键翻页");
        vt.setTextSize(14f);
        vt.setTextColor(k.panelText);
        volRow.addView(vt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        IosSwitch volSwitch = new IosSwitch(this);
        volSwitch.setOnColor(k.accent);
        volSwitch.setOffColor(k.chip);
        volSwitch.setChecked(st.volKeys());
        volSwitch.setOnChange(new IosSwitch.OnChange() {
            public void onChanged(boolean v) { st.setVolKeys(v); }
        });
        volRow.addView(volSwitch, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 28)));
        box.addView(volRow);

        return box;
    }

    /** 底部面板：只有上圆角，读起来像一张从下面推上来的纸。 */
    private android.graphics.drawable.GradientDrawable sheetBg() {
        float r = Ui.dp(this, 20);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(k.panel);
        g.setCornerRadii(new float[] { r, r, r, r, 0, 0, 0, 0 });
        return g;
    }

    private int[] inkColors() {
        return new int[] { 0xFFFAFAF8, 0xFFFFFFFF, 0xFFF5EBDA, 0xFFE7EDE2, 0xFF1B1D21, 0xFF000000 };
    }

    private TextView groupLabel(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(11.5f);
        t.setTypeface(Ui.medium());
        t.setTextColor(k.sub);
        t.setLetterSpacing(0.10f);
        t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        return t;
    }

    private TextView valueText() {
        TextView v = new TextView(this);
        v.setTextSize(14f);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setTextColor(k.accent);
        v.setGravity(Gravity.CENTER);
        v.setSingleLine(true);
        return v;
    }

    /** 一行：左标题 + 右「− 值 +」 步进器，比滑杆更准。 */
    private View stepper(String label, TextView value, Activity a, final Runnable dec, final Runnable inc) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(a, 42));

        TextView t = new TextView(a);
        t.setText(label);
        t.setTextSize(14f);
        t.setTextColor(k.panelText);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.addView(stepBtn("\u2212", dec), new LinearLayout.LayoutParams(Ui.dp(a, 34), Ui.dp(a, 32)));
        row.addView(value, new LinearLayout.LayoutParams(Ui.dp(a, 52), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(stepBtn("+", inc), new LinearLayout.LayoutParams(Ui.dp(a, 34), Ui.dp(a, 32)));
        return row;
    }

    private View stepBtn(String glyph, final Runnable act) {
        TextView b = new TextView(this);
        b.setText(glyph);
        b.setTextSize(17f);
        b.setTypeface(Ui.medium());
        b.setTextColor(k.panelText);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.ripple(Ui.alpha(k.panelText, 0.10f), Ui.dp(this, 12), Ui.bg(Ui.alpha(k.panelText, 0.06f), Ui.dp(this, 12))));
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { act.run(); }
        });
        return b;
    }

    private void recreateReader() {
        int ci = index, pg = rv.page();
        remember(aid, ci, pg, text.isEmpty() ? "" : text.get(Math.min(ci, text.size() - 1)).title);
        recreate();
    }

    private void toggleSettings() {
        boolean show = settingsScroll.getVisibility() != View.VISIBLE;
        settingsScroll.setVisibility(show ? View.VISIBLE : View.GONE);
        drawerHead.setVisibility(show ? View.VISIBLE : View.GONE);
        if (scrim != null) {
            scrim.animate().cancel();
            if (show) {
                scrim.setVisibility(View.VISIBLE);
                scrim.animate().alpha(0.22f).setDuration(200).start();
            } else {
                scrim.animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
                    public void run() { if (scrim != null) scrim.setVisibility(View.GONE); }
                }).start();
            }
        }
        if (show) {
            int max = Math.round(getResources().getDisplayMetrics().heightPixels * 0.60f);
            settingsBox.measure(View.MeasureSpec.makeMeasureSpec(getResources().getDisplayMetrics().widthPixels, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int h = Math.min(max, settingsBox.getMeasuredHeight());
            ViewGroup.LayoutParams lp = settingsScroll.getLayoutParams();
            lp.height = h;
            settingsScroll.setLayoutParams(lp);
            if (topFade != null) bottomBox.post(new Runnable() {
                public void run() {
                    ((FrameLayout.LayoutParams) topFade.getLayoutParams()).bottomMargin = bottomBox.getHeight();
                    topFade.requestLayout();
                }
            });
        }
    }

    private void setMenu(boolean show) {
        menuShown = show;
        topBar.animate().alpha(show ? 1f : 0f).translationY(show ? 0 : -Ui.dp(this, 10)).setDuration(170).start();
        topLine.animate().alpha(show ? 1f : 0f).setDuration(170).start();
        bottomBox.animate().alpha(show ? 1f : 0f).translationY(show ? 0 : Ui.dp(this, 14)).setDuration(170).start();
        if (topFade != null) topFade.animate().alpha(show ? 1f : 0f).setDuration(170).start();
        if (topFade != null) {
            ((FrameLayout.LayoutParams) topFade.getLayoutParams()).bottomMargin = bottomBox.getHeight();
            topFade.requestLayout();
        }
        if (!show) {
            settingsScroll.setVisibility(View.GONE);
            drawerHead.setVisibility(View.GONE);
            if (scrim != null && scrim.getVisibility() == View.VISIBLE) {
                scrim.animate().cancel();
                scrim.animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
                    public void run() { if (scrim != null) scrim.setVisibility(View.GONE); }
                }).start();
            }
        }
    }

    private void showDirectory() {
        if (text.isEmpty()) return;
        String[] items = new String[text.size()];
        for (int i = 0; i < text.size(); i++) items[i] = text.get(i).title;
        Sheet.list(this, "目录 · " + text.size() + " 章", items, index, new Sheet.Picked() {
            public void onPick(int i) { loadChapter(i, 0); }
        });
    }

    // ---------------------------------------------------------------- 数据

    private void loadDetail() {
        final int aidF = aid;
        Jobs.run(new Jobs.Task<Models.BookDetail>() {
            public Models.BookDetail run() throws Exception { return Wenku.detail(aidF); }
        }, new Jobs.Done<Models.BookDetail>() {
            public void ok(Models.BookDetail d) {
                if (d == null) return;
                if (d.book.title != null && d.book.title.length() > 0) bookTitle = d.book.title;
                bookAuthor = d.book.author;
                titleView.setText(bookTitle);
                rv.setBook(bookTitle);
                all = d.chapters;
                text.clear();
                for (int i = 0; i < all.size(); i++) if (!all.get(i).volume) text.add(all.get(i));
                Models.ShelfItem onShelf = st.shelfItem(aidF);
                if (onShelf != null) {
                    onShelf.title = bookTitle;
                    onShelf.author = d.book.author;
                    onShelf.cover = d.book.cover;
                    onShelf.total = text.size();
                    st.upsert(onShelf);
                }
                if (text.size() > 0) {
                    chapterSlider.setup(0f, Math.max(1, text.size() - 1), index, new SlimSlider.OnChange() {
                        public void onChange(float v, boolean user) {
                            if (user) loadChapter(Ui.clamp(Math.round(v), 0, Math.max(0, text.size() - 1)), 0);
                        }
                    });
                }

                int lastCi = -1, lastPage = 0;
                if (onShelf != null && onShelf.chapterIndex > 0) {
                    lastCi = onShelf.chapterIndex;
                    lastPage = onShelf.page;
                } else {
                    org.json.JSONObject pr = st.progressOf(aidF);
                    if (pr != null) {
                        lastCi = pr.optInt("ci", -1);
                        lastPage = pr.optInt("page", 0);
                    }
                }
                if (startChapter > 0) {
                    loadChapter(Ui.clamp(startChapter, 0, Math.max(0, text.size() - 1)), Math.max(startPage, 0));
                } else if (lastCi > 0 && lastCi < text.size()) {
                    loadChapter(lastCi, Math.max(lastPage, 0));
                } else {
                    loadChapter(0, 0);
                }
            }
        }, new Jobs.Fail() {
            public void err(Exception e) {
                Toast.makeText(ReaderActivity.this, "加载书目失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadChapter(final int i, final int page) {
        if (text.isEmpty()) return;
        if (i < 0) { Toast.makeText(this, "已经是第一章", Toast.LENGTH_SHORT).show(); return; }
        if (i >= text.size()) { Toast.makeText(this, "已经是最后一章", Toast.LENGTH_SHORT).show(); return; }
        if (loading) return;
        loading = true;
        final Models.Chapter ch = text.get(i);
        final String cached = cache.get(ch.url);

        Jobs.run(new Jobs.Task<String>() {
            public String run() throws Exception {
                if (cached != null) return cached;
                return Wenku.chapterText(Wenku.abs(ch.url));
            }
        }, new Jobs.Done<String>() {
            public void ok(String body) {
                loading = false;
                boolean crossed = i != index;
                cache.put(ch.url, body);
                index = i;
                rv.setBook(bookTitle);
                rv.render(ch.title, body, page == -2 ? 0 : page);
                if (crossed) {
                    // 换章：正文淡入，像翻到新的一页，而不是硬切
                    rv.setAlpha(0f);
                    rv.setTranslationY(Ui.dp(ReaderActivity.this, 8));
                    rv.animate().alpha(1f).translationY(0f).setDuration(260).start();
                } else {
                    rv.setAlpha(1f);
                    rv.setTranslationY(0f);
                }
                remember(aid, index, 0, ch.title);
                updateChapterUi();
                prefetch(i + 1);
                prefetch(i - 1);
            }
        }, new Jobs.Fail() {
            public void err(Exception e) {
                loading = false;
                Toast.makeText(ReaderActivity.this, "正文加载失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void remember(int bookId, int chapterIndex, int page, String chapterTitle) {
        st.putProgress(bookId, chapterIndex, page);
        if (st.shelfItem(bookId) != null) st.saveProgress(bookId, chapterIndex, page, chapterTitle);
    }

    private void prefetch(int i) {
        if (i < 0 || i >= text.size()) return;
        final Models.Chapter ch = text.get(i);
        if (cache.containsKey(ch.url)) return;
        Jobs.run(new Jobs.Task<String>() {
            public String run() throws Exception { return Wenku.chapterText(Wenku.abs(ch.url)); }
        }, new Jobs.Done<String>() {
            public void ok(String body) { cache.put(ch.url, body); }
        });
    }

    private void updateChapterUi() {
        if (text.isEmpty()) return;
        String t = text.get(Math.min(index, text.size() - 1)).title;
        chapterView.setText(t);
        chapterCountView.setText((index + 1) + "/" + text.size() + " 章");
        subtitleView.setText("第 " + (index + 1) + " 章 · 共 " + text.size() + " 章");
        if (chapterSlider != null) chapterSlider.setValue(index);
        updateShelfIcon();
    }

    @Override public boolean onKeyDown(int keyCode, android.view.KeyEvent e) {
        if (st.volKeys() && rv != null) {
            if (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN) { rv.nextPage(); return true; }
            if (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP) { rv.prevPage(); return true; }
        }
        return super.onKeyDown(keyCode, e);
    }

    @Override public boolean onKeyUp(int keyCode, android.view.KeyEvent e) {
        if (st.volKeys() && (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN
                || keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP)) return true;
        return super.onKeyUp(keyCode, e);
    }

    @Override public void finish() {
        super.finish();
        Ui.fadeClose(this);
    }

    @Override public void onPrevChapter() { loadChapter(index - 1, -1); }

    @Override public void onNextChapter() { loadChapter(index + 1, 0); }

    @Override public void onCenterTap() { setMenu(!menuShown); }

    @Override public void onPageChanged(int page, int total) {
        String t = text.isEmpty() ? "" : text.get(Math.min(index, text.size() - 1)).title;
        remember(aid, index, page, t);
        if (chapterCountView != null && text.size() > 0) {
            final String lbl = (index + 1) + "/" + text.size() + " 章 · " + (page + 1) + "/" + total + " 页";
            chapterCountView.post(new Runnable() {
                public void run() {
                    chapterCountView.setText(lbl);
                    chapterCountView.requestLayout();
                }
            });
        }
    }
}
