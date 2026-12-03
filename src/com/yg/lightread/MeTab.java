package com.yg.lightread;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 我的：账号卡 + 外观 / 阅读 / 站点 / 通用 / 关于 五组设置。 */
public class MeTab extends LinearLayout {

    private final Activity act;
    private final Ui.Pal p;
    private final Store store;

    private static final int[] ACCENTS = { 0xFF007AFF, 0xFF34C759, 0xFFFF9F0A, 0xFFFF3B30, 0xFFAF52DE, 0xFFFF2D55, 0xFF00C2C7, 0xFF8E8E93 };
    /** 与 Ui.inkPal 的 6 种底色一一对应（0 跟随主题，显示为主题纸色）。 */
    private static int[] inks(Ui.Pal pal) {
        return new int[] { pal.dark ? 0xFF141518 : 0xFFFAFAF8, 0xFFFFFFFF, 0xFFF5EBDA,
                0xFFE7EDE2, 0xFF1B1D21, 0xFF000000 };
    }

    public MeTab(Activity a, Ui.Pal pal) {
        super(a);
        act = a;
        p = pal;
        store = Store.get(a);
        setOrientation(VERTICAL);
        setBackgroundColor(pal.bg);

        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(true);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(VERTICAL);
        col.setPadding(0, 0, 0, Ui.dp(a, 28));
        sv.addView(col, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        col.addView(Widgets.largeTitle(a, "我的", pal.text));
        col.addView(accountCard());
        accHint = Widgets.hint(a, "登录后部分章节才能正常显示；站点可选任意镜像。", pal.sub);
        col.addView(accHint);

        // ---- 外观 ----
        col.addView(Widgets.sectionTitle(a, "外观", pal.sub));
        LinearLayout look = Widgets.card(a, pal, Ui.R_CARD);
        Segmented theme = new Segmented(a);
        theme.setPadding(Ui.dp(a, 13), Ui.dp(a, 13), Ui.dp(a, 13), Ui.dp(a, 6));
        theme.setColors(p.sunken, p.card, p.sub, p.text);
        theme.setup(new String[] { "跟随系统", "浅色", "深色" }, store.themeMode(), new Segmented.OnSelect() {
            public void onSelect(int i) {
                store.setThemeMode(i);
                ((MainActivity) act).retheme();
            }
        });
        look.addView(theme);
        look.addView(Widgets.lineInset(a, pal.sep, 16));

        LinearLayout accentBox = new LinearLayout(a);
        accentBox.setOrientation(VERTICAL);
        accentBox.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 4));
        TextView accentLabel = Widgets.label(a, "强调色", p.text, 15.5f);
        accentLabel.setPadding(Ui.dp(a, 2), 0, 0, 0);
        accentBox.addView(accentLabel);
        accholder = new LinearLayout(a);
        accholder.setOrientation(VERTICAL);
        accentBox.addView(accholder);
        look.addView(accentBox);
        col.addView(look);
        paintAccents();

        // ---- 阅读 ----
        col.addView(Widgets.sectionTitle(a, "阅读", pal.sub));
        LinearLayout read = Widgets.card(a, pal, Ui.R_CARD);

        final TextView fontVal = Widgets.label(a, ((int) store.fontSp()) + " sp", p.sub, 13.5f);
        read.addView(sliderRow("字号", fontVal));
        SlimSlider fs = new SlimSlider(a);
        fs.setPadding(Ui.dp(a, 16), Ui.dp(a, 0), Ui.dp(a, 16), Ui.dp(a, 4));
        fs.setColors(p.sunken, p.card, p.accent);
        fs.setAccent(p.accent);
        fs.setup(13f, 34f, store.fontSp(), new SlimSlider.OnChange() {
            public void onChange(float v, boolean user) {
                store.setFontSp(v);
                fontVal.setText(((int) v) + " sp");
            }
        });
        read.addView(fs);

        final TextView lineVal = Widgets.label(a, String.format("%.2f", store.lineMul()), p.sub, 13.5f);
        read.addView(sliderRow("行距", lineVal));
        SlimSlider ls = new SlimSlider(a);
        ls.setPadding(Ui.dp(a, 16), Ui.dp(a, 0), Ui.dp(a, 16), Ui.dp(a, 8));
        ls.setColors(p.sunken, p.card, p.accent);
        ls.setAccent(p.accent);
        ls.setup(1.2f, 2.4f, store.lineMul(), new SlimSlider.OnChange() {
            public void onChange(float v, boolean user) {
                store.setLineMul(v);
                lineVal.setText(String.format("%.2f", v));
            }
        });
        read.addView(ls);

        read.addView(Widgets.lineInset(a, pal.sep, 16));
        LinearLayout famBox = new LinearLayout(a);
        famBox.setOrientation(VERTICAL);
        famBox.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 8));
        TextView famLabel = Widgets.label(a, "字体", p.text, 15.5f);
        famLabel.setPadding(Ui.dp(a, 2), 0, 0, Ui.dp(a, 8));
        famBox.addView(famLabel);
        Segmented fam = new Segmented(a);
        fam.setColors(p.sunken, p.card, p.sub, p.text);
        fam.setup(new String[] { "默认", "衬线", "等宽" }, store.fontFamily(), new Segmented.OnSelect() {
            public void onSelect(int i) { store.setFontFamily(i); }
        });
        famBox.addView(fam, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        read.addView(famBox);

        read.addView(Widgets.lineInset(a, pal.sep, 16));
        LinearLayout animBox = new LinearLayout(a);
        animBox.setOrientation(VERTICAL);
        animBox.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 10));
        TextView animLabel = Widgets.label(a, "翻页动画", p.text, 15.5f);
        animLabel.setPadding(Ui.dp(a, 2), 0, 0, Ui.dp(a, 8));
        animBox.addView(animLabel);
        Segmented animSeg = new Segmented(a);
        animSeg.setColors(p.sunken, p.card, p.sub, p.text);
        animSeg.setup(new String[] { "无", "淡入", "滑动" }, store.pageAnim(), new Segmented.OnSelect() {
            public void onSelect(int i) { store.setPageAnim(i); }
        });
        animBox.addView(animSeg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        read.addView(animBox);

        read.addView(Widgets.lineInset(a, pal.sep, 16));
        LinearLayout volRow = new LinearLayout(a);
        volRow.setOrientation(LinearLayout.HORIZONTAL);
        volRow.setGravity(Gravity.CENTER_VERTICAL);
        volRow.setMinimumHeight(Ui.dp(a, 48));
        volRow.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 16), Ui.dp(a, 10));
        volRow.addView(Widgets.label(a, "音量键翻页", p.text, 16f), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        IosSwitch vol = new IosSwitch(a);
        vol.setOnColor(p.accent);
        vol.setOffColor(p.chip);
        vol.setChecked(store.volKeys());
        vol.setOnChange(new IosSwitch.OnChange() {
            public void onChanged(boolean v) { store.setVolKeys(v); }
        });
        volRow.addView(vol, new LinearLayout.LayoutParams(Ui.dp(a, 51), Ui.dp(a, 31)));
        read.addView(volRow);

        read.addView(Widgets.lineInset(a, pal.sep, 16));
        LinearLayout bgBox = new LinearLayout(a);
        bgBox.setOrientation(VERTICAL);
        bgBox.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 2));
        TextView bgLabel = Widgets.label(a, "阅读背景", p.text, 15.5f);
        bgLabel.setPadding(Ui.dp(a, 2), 0, 0, 0);
        bgBox.addView(bgLabel);
        int[] inks = inks(pal);
        bgBox.addView(Widgets.swatchRow(a, inks, inks[Ui.clamp(store.readerBg(), 0, inks.length - 1)], p.sep, new Widgets.OnPick() {
            public void onPick(int color) {
                int[] set = inks(pal);
                for (int k = 0; k < set.length; k++) if (set[k] == color) store.setReaderBg(k);
            }
        }));
        read.addView(bgBox);
        col.addView(read);

        // ---- 站点 ----
        col.addView(Widgets.sectionTitle(a, "站点", pal.sub));
        LinearLayout site = Widgets.card(a, pal, Ui.R_CARD);
        site.addView(rowClick("站点地址", store.siteBase(), Icons.GLOBE, new Runnable() {
            public void run() { siteDialog(); }
        }));
        site.addView(Widgets.lineInset(a, pal.sep, 16));
        final String un = store.userName();
        site.addView(rowClick("文库账号", un == null || un.length() == 0 ? "未登录" : un, Icons.KEY, new Runnable() {
            public void run() { loginDialog(); }
        }));
        site.addView(Widgets.lineInset(a, pal.sep, 16));
        site.addView(rowClick("测试连接", "点一下试试", Icons.SIGNAL, new Runnable() {
            public void run() { probe(); }
        }));
        site.addView(Widgets.lineInset(a, pal.sep, 16));
        site.addView(rowClick("浏览器登录", "在网页里填校验码", Icons.GLOBE, new Runnable() {
            public void run() {
                Intent i = new Intent(act, WebPassActivity.class);
                i.putExtra(WebPassActivity.EXTRA_URL, store.siteBase() + "/login.php");
                act.startActivityForResult(i, 9001);
            }
        }));
        site.addView(Widgets.lineInset(a, pal.sep, 16));
        site.addView(rowClick("浏览器验证", "被拦截时点这里", Icons.SHIELD, new Runnable() {
            public void run() { act.startActivityForResult(new Intent(act, WebPassActivity.class), 9001); }
        }));
        site.addView(Widgets.lineInset(a, pal.sep, 16));
        site.addView(rowClick("自定义 UA", store.hasCustomUa() ? "已自定义" : "默认", Icons.PERSON, new Runnable() {
            public void run() { uaDialog(); }
        }));
        site.addView(Widgets.lineInset(a, pal.sep, 16));
        site.addView(rowClick("粘贴 Cookie", cookieCount() > 0 ? cookieCount() + " 项" : "未设置", Icons.LINK, new Runnable() {
            public void run() { cookieDialog(); }
        }));
        col.addView(site);

        // ---- 通用 ----
        col.addView(Widgets.sectionTitle(a, "通用", pal.sub));
        LinearLayout gen = Widgets.card(a, pal, Ui.R_CARD);
        LinearLayout keepRow = new LinearLayout(a);
        keepRow.setOrientation(HORIZONTAL);
        keepRow.setGravity(Gravity.CENTER_VERTICAL);
        keepRow.setMinimumHeight(Ui.dp(a, Ui.ROW_MIN));
        keepRow.setPadding(Ui.dp(a, 16), Ui.dp(a, 10), Ui.dp(a, 16), Ui.dp(a, 10));
        keepRow.addView(Widgets.label(a, "阅读时保持屏幕常亮", p.text, 16f), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        IosSwitch kc = new IosSwitch(a);
        kc.setOnColor(p.accent);
        kc.setOffColor(p.chip);
        kc.setChecked(store.keepOn());
        kc.setOnChange(new IosSwitch.OnChange() {
            public void onChanged(boolean v) { store.setKeepOn(v); }
        });
        keepRow.addView(kc, new LinearLayout.LayoutParams(Ui.dp(a, 51), Ui.dp(a, 31)));
        gen.addView(keepRow);
        gen.addView(Widgets.lineInset(a, pal.sep, 16));
        gen.addView(rowClick("清除封面缓存", null, Icons.TRASH, new Runnable() {
            public void run() {
                Covers.clear(act);
                Toast.makeText(act, "已清除", Toast.LENGTH_SHORT).show();
            }
        }));
        col.addView(gen);

        // ---- 关于 ----
        col.addView(Widgets.sectionTitle(a, "关于", pal.sub));
        LinearLayout about = Widgets.card(a, pal, Ui.R_CARD);
        about.addView(rowText("版本", versionName(), Icons.STAR));
        final String crash = Crash.last(act);
        if (crash != null && crash.length() > 0) {
            about.addView(Widgets.lineInset(a, pal.sep, 16));
            about.addView(rowClick("崩溃日志", "上次闪退的原因", Icons.WARN, new Runnable() {
                public void run() { showCrash(Crash.last(act)); }
            }));
        }
        diagBox = new LinearLayout(a);
        diagBox.setOrientation(LinearLayout.VERTICAL);
        about.addView(diagBox);
        scrapeBox = new LinearLayout(a);
        scrapeBox.setOrientation(LinearLayout.VERTICAL);
        about.addView(scrapeBox);
        about.addView(Widgets.lineInset(a, pal.sep, 16));
        TextView note = new TextView(a);
        note.setText("阅读内容来自轻小说文库（wenku8）。本应用只提供阅读界面，请支持正版与作者。");
        note.setTextSize(12.5f);
        note.setTextColor(p.sub);
        note.setLineSpacing(Ui.dp(a, 3), 1f);
        note.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 15));
        about.addView(note);
        col.addView(about);
        refreshDiagnostics();
    }

    /** 搜索失败后「搜索诊断」才出现；切回本页时补一次，不用重启 App。 */
    public void refreshDiagnostics() {
        if (diagBox == null) return;
        String trace = Wenku.searchTrace;
        boolean has = trace != null && trace.length() > 0;
        if (has && diagBox.getChildCount() == 0) {
            diagBox.addView(Widgets.lineInset(act, p.sep, 16));
            diagBox.addView(rowClick("搜索诊断", "上次搜索走了哪几步", Icons.SEARCH, new Runnable() {
                public void run() { showText("搜索诊断", "复制这段发给开发者即可", Wenku.searchTrace, false); }
            }));
        } else if (!has && diagBox.getChildCount() > 0) {
            diagBox.removeAllViews();
        }

        // 浏览器内核抓取：拿到的地址、行数、头几本书。榜单/分类抓错块时靠它定位。
        boolean got = BookScrape.lastRows > 0;
        if (got && scrapeBox.getChildCount() == 0) {
            scrapeBox.addView(Widgets.lineInset(act, p.sep, 16));
            scrapeBox.addView(rowClick("抓取诊断", "上次内核抓到 " + BookScrape.lastRows + " 本", Icons.GLOBE, new Runnable() {
                public void run() { showText("抓取诊断", "复制这段发给开发者即可", scrapeText(), false); }
            }));
        } else if (!got && scrapeBox.getChildCount() > 0) {
            scrapeBox.removeAllViews();
        }
    }

    private String scrapeText() {
        StringBuilder sb = new StringBuilder();
        sb.append("地址：").append(BookScrape.lastUrl).append('\n');
        if (BookScrape.lastTitle.length() > 0) sb.append("页面：").append(BookScrape.lastTitle).append('\n');
        sb.append("抓到：").append(BookScrape.lastRows).append(" 本\n");
        sb.append("样本：").append(BookScrape.lastSample).append('\n');
        sb.append("站点：").append(store.siteBase()).append('\n');
        sb.append("版本：").append(versionName()).append('\n');
        return sb.toString();
    }

    /** 崩溃堆栈：可滚动、可一键复制，方便直接发回来定位。 */
    private void showCrash(String text) {
        showText("崩溃日志", "复制这段发给开发者即可", text, true);
    }

    /** 一段长文本（堆栈、搜索诊断）：等宽、可选中、可一键复制。clearAfter 复制后清掉崩溃记录。 */
    private void showText(String title, String sub, final String text, final boolean clearAfter) {
        if (text == null || text.length() == 0) return;
        android.widget.ScrollView sv = new android.widget.ScrollView(act);
        TextView tv = new TextView(act);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setTextColor(p.text);
        tv.setLineSpacing(Ui.dp(act, 4), 1f);
        tv.setTextIsSelectable(true);
        int pad = Ui.dp(act, 16);
        tv.setPadding(pad, Ui.dp(act, 10), pad, Ui.dp(act, 12));
        sv.addView(tv);
        sv.setVerticalScrollBarEnabled(true);
        sv.setScrollBarFadeDuration(0);
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        // 文本少的时候别留一大块空白：先按内容量一次，最多 260dp
        int maxH = Ui.dp(act, 260);
        int wrapW = act.getResources().getDisplayMetrics().widthPixels - Ui.dp(act, 96);
        tv.measure(android.view.View.MeasureSpec.makeMeasureSpec(wrapW, android.view.View.MeasureSpec.AT_MOST),
                android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
        int topPad = Ui.dp(act, 10);
        int lineH = Math.max(1, tv.getLineHeight());
        int boxH = Math.min(Math.max(tv.getMeasuredHeight(), Ui.dp(act, 60)), maxH);
        // 内容被截断时按整行对齐，别让最后一行只露半截字
        if (boxH >= maxH) {
            int lines = Math.max(3, (maxH - topPad - Ui.dp(act, 6)) / lineH);
            boxH = topPad + lines * lineH;
        }
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, boxH));
        Sheet.show(act, title, sub, box, clearAfter ? "复制并清空" : "复制", new Sheet.Done() {
            public void done() {
                android.content.ClipboardManager cm = (android.content.ClipboardManager) act.getSystemService(Activity.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText(title, text));
                android.widget.Toast.makeText(act, "已复制", android.widget.Toast.LENGTH_SHORT).show();
                if (clearAfter) Crash.clear(act);
            }
        });
    }

    private LinearLayout accholder;
    private LinearLayout diagBox;
    private LinearLayout scrapeBox;

    private void paintAccents() {
        accholder.removeAllViews();
        accholder.addView(Widgets.swatchRow(act, ACCENTS, store.accent(), p.sep, new Widgets.OnPick() {
            public void onPick(int color) {
                store.setAccent(color);
                ((MainActivity) act).retheme();
            }
        }));
    }

    private LinearLayout sliderRow(String label, TextView value) {
        LinearLayout r = new LinearLayout(act);
        r.setOrientation(HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(act, 16), Ui.dp(act, 14), Ui.dp(act, 16), 0);
        r.addView(Widgets.label(act, label, p.text, 16f), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(value);
        return r;
    }

    private LinearLayout rowClick(String title, String value, int icon, final Runnable action) {
        LinearLayout r = Widgets.rowFull(act, icon, title, value, null, p.text, p.sub, true, Ui.alpha(p.text, 0.06f));
        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { action.run(); }
        });
        return r;
    }

    private LinearLayout rowText(String title, String value, int icon) {
        return Widgets.rowFull(act, icon, title, value, null, p.text, p.sub, false, 0);
    }

    private TextView accName, accSub, accAction, accHint;

    /** 登录状态可能在别的页面变化（浏览器登录 / 粘贴 Cookie），切回「我的」时刷一下账号卡。 */
    public void refreshAccount() {
        Login.sync();
        String name = store.userName();
        boolean logged = name != null && name.length() > 0;
        if (accName != null) accName.setText(logged ? name : "未登录");
        if (accSub != null) {
            accSub.setText(logged ? "已登录轻小说文库"
                    : (store.siteBase().replaceFirst("^https?://", "") + " · 部分章节需要登录"));
        }
        if (accHint != null) accHint.setVisibility(logged ? View.GONE : View.VISIBLE);
        if (accAction != null) {
            accAction.setText(logged ? "退出" : "登录");
            accAction.setTextColor(logged ? p.sub : p.onAccent);
            accAction.setBackground(logged ? Ui.bg(p.chip, 9999f) : Ui.pill(p.accent));
        }
    }

    private LinearLayout accountCard() {
        LinearLayout card = Widgets.card(act, p, Ui.R_CARD);
        card.setPadding(Ui.dp(act, 16), Ui.dp(act, 16), Ui.dp(act, 16), Ui.dp(act, 16));
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        String name = store.userName();
        boolean logged = name != null && name.length() > 0;
        accName = null; accSub = null; accAction = null;

        FrameLike avatar = new FrameLike(act, p, logged ? name.substring(0, 1).toUpperCase() : "?");
        row.addView(avatar, new LinearLayout.LayoutParams(Ui.dp(act, 52), Ui.dp(act, 52)));

        LinearLayout mid = new LinearLayout(act);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.leftMargin = Ui.dp(act, 14);
        row.addView(mid, mlp);

        TextView t = new TextView(act);
        t.setText(logged ? name : "未登录");
        t.setTextSize(17f);
        t.setTypeface(Ui.medium());
        t.setTextColor(p.text);
        mid.addView(t);
        accName = t;

        TextView sub = new TextView(act);
        sub.setText(logged ? "已登录轻小说文库" : (store.siteBase().replaceFirst("^https?://", "") + " · 部分章节需要登录"));
        sub.setTextSize(12.5f);
        sub.setTextColor(p.sub);
        sub.setPadding(0, Ui.dp(act, 3), 0, 0);
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mid.addView(sub);
        accSub = sub;

        TextView action = new TextView(act);
        action.setText(logged ? "退出" : "登录");
        action.setTextSize(13.5f);
        action.setTypeface(Ui.medium());
        action.setGravity(Gravity.CENTER);
        action.setTextColor(logged ? p.sub : p.onAccent);
        action.setBackground(logged ? Ui.bg(p.chip, 9999f) : Ui.pill(p.accent));
        action.setPadding(Ui.dp(act, 16), Ui.dp(act, 9), Ui.dp(act, 16), Ui.dp(act, 9));
        accAction = action;
        action.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (store.userName() != null && store.userName().length() > 0) {
                    Wenku.logout();
                    Toast.makeText(act, "已退出登录", Toast.LENGTH_SHORT).show();
                    ((MainActivity) act).retheme();
                } else {
                    loginDialog();
                }
            }
        });
        row.addView(action);
        card.addView(row);
        return card;
    }

    /** 头像：圆形色块 + 首字母。 */
    static class FrameLike extends View {
        private final String letter;
        private final Ui.Pal pal;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint textPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        FrameLike(android.content.Context c, Ui.Pal p, String s) {
            super(c);
            pal = p;
            letter = s;
            textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            textPaint.setTextAlign(android.graphics.Paint.Align.CENTER);
            textPaint.setColor(p.accent);
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight();
            paint.setColor(pal.accentSoft);
            c.drawCircle(w / 2f, h / 2f, Math.min(w, h) / 2f, paint);
            textPaint.setTextSize(h * 0.42f);
            float baseline = h / 2f - (textPaint.descent() + textPaint.ascent()) / 2f;
            c.drawText(letter, w / 2f, baseline, textPaint);
        }
    }

    private String versionName() {
        try {
            return getContext().getPackageManager().getPackageInfo(getContext().getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0";
        }
    }

    private int cookieCount() {
        String raw = store.cookie();
        if (raw == null || raw.length() == 0) return 0;
        int n = 0;
        String[] parts = raw.split(";");
        for (int i = 0; i < parts.length; i++) if (parts[i].indexOf('=') > 0) n++;
        return n;
    }

    private void probe() {
        Toast.makeText(act, "正在测试…", Toast.LENGTH_SHORT).show();
        Jobs.run(new Jobs.Task<String>() {
            public String run() throws Exception { return Wenku.probe(); }
        }, new Jobs.Done<String>() {
            public void ok(String s) { Toast.makeText(act, s, Toast.LENGTH_LONG).show(); }
        }, new Jobs.Fail() {
            public void err(Exception e) {
                Toast.makeText(act, "连接失败：" + (e.getMessage() == null ? "未知错误" : e.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void uaDialog() {
        final EditText et = Sheet.field(act, "留空使用默认（跟着 WebView 的真实 UA）", store.hasCustomUa() ? store.userAgent() : "", false);
        et.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        Sheet.show(act, "自定义 UA", "只有在要和浏览器 Cookie 配套时才需要改，留空恢复默认。", Sheet.inset(act, et), "保存", new Sheet.Done() {
            public void done() {
                String s = et.getText().toString().trim();
                store.setUserAgent(s);
                Toast.makeText(act, s.length() == 0 ? "已恢复默认 UA" : "已保存 UA", Toast.LENGTH_SHORT).show();
                ((MainActivity) act).retheme();
            }
        });
    }

    private void cookieDialog() {
        final EditText et = Sheet.field(act, "cf_clearance=...; PHPSESSID=...", store.cookie(), false);
        et.setSingleLine(false);
        et.setMinLines(3);
        et.setMaxLines(6);
        et.setGravity(Gravity.TOP | Gravity.START);
        Sheet.show(act, "粘贴 Cookie", "从电脑浏览器复制 Cookie 粘到这里，再把这个浏览器的 UA 填进「自定义 UA」。", Sheet.inset(act, et), "保存", new Sheet.Done() {
            public void done() {
                String s = et.getText().toString().trim();
                store.setCookie(s);
                Login.sync();
                Toast.makeText(act, s.length() == 0 ? "已清空 Cookie" : "已保存 Cookie", Toast.LENGTH_SHORT).show();
                ((MainActivity) act).retheme();
            }
        });
    }

    private void siteDialog() {
        final EditText et = Sheet.field(act, "https://www.wenku8.cc", store.siteBase(), false);
        et.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        Sheet.show(act, "站点地址", "可用 https://www.wenku8.cc（www.wenku8.net 已是停站存档页）。填完会自动去重斜杠。", Sheet.inset(act, et), "保存", new Sheet.Done() {
            public void done() {
                String s = et.getText().toString().trim();
                if (s.length() > 0) {
                    if (!s.startsWith("http")) s = "https://" + s;
                    while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
                    store.setSiteBase(s);
                    ((MainActivity) act).retheme();
                }
            }
        });
    }

    // ------------------------------------------------------------------
    //  登录：整个弹层自己管理状态（不关窗重试、换图、错误提示）
    // ------------------------------------------------------------------

    private void loginDialog() {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(act, 20), Ui.dp(act, 6), Ui.dp(act, 20), Ui.dp(act, 4));

        final EditText u = Sheet.field(act, "用户名", store.userName(), false);
        final EditText pw = Sheet.field(act, "密码", null, true);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.bottomMargin = Ui.dp(act, 10);
        box.addView(u, flp);

        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.bottomMargin = Ui.dp(act, 10);
        box.addView(pw, plp);

        // 校验码行：输入框 + 可点的图片 + 刷新
        final EditText code = Sheet.field(act, "校验码", null, false);
        final ImageView cap = new ImageView(act);
        cap.setScaleType(ImageView.ScaleType.FIT_CENTER);
        cap.setBackground(Ui.bg(p.sunken, Ui.dp(act, 10)));
        cap.setPadding(Ui.dp(act, 4), Ui.dp(act, 4), Ui.dp(act, 4), Ui.dp(act, 4));
        final TextView capHint = new TextView(act);
        capHint.setText("加载中");
        capHint.setTextSize(11.5f);
        capHint.setTextColor(p.sub);
        capHint.setGravity(Gravity.CENTER);
        final android.widget.FrameLayout capBox = new android.widget.FrameLayout(act);
        capBox.setBackground(Ui.bg(p.sunken, Ui.dp(act, 10), 1, p.sep));
        capBox.addView(cap, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        capBox.addView(capHint, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout codeRow = new LinearLayout(act);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);
        codeRow.setGravity(Gravity.CENTER_VERTICAL);
        codeRow.addView(code, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.dp(act, 104), Ui.dp(act, 46));
        clp.leftMargin = Ui.dp(act, 10);
        codeRow.addView(capBox, clp);

        final ImageView refresh = new ImageView(act);
        refresh.setImageDrawable(Icons.of(Icons.REFRESH, p.accent));
        refresh.setPadding(Ui.dp(act, 10), Ui.dp(act, 10), Ui.dp(act, 10), Ui.dp(act, 10));
        refresh.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { /* 占位，下面绑定到当前 handle */ }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(act, 42), Ui.dp(act, 46));
        rlp.leftMargin = Ui.dp(act, 4);
        codeRow.addView(refresh, rlp);
        box.addView(codeRow);

        TextView tip = new TextView(act);
        tip.setText("校验码看不清就点图片换一张；也可以直接用「浏览器登录」。");
        tip.setTextSize(11.5f);
        tip.setTextColor(p.sub);
        tip.setPadding(0, Ui.dp(act, 8), 0, 0);
        box.addView(tip);

        TextView alt = new TextView(act);
        alt.setText("改用浏览器登录 ›");
        alt.setTextSize(13.5f);
        alt.setTypeface(Ui.medium());
        alt.setTextColor(p.accent);
        alt.setPadding(0, Ui.dp(act, 10), 0, 0);
        box.addView(alt);

        final Wenku.LoginForm[] form = new Wenku.LoginForm[1];
        final Sheet.Handle sheet = Sheet.showStay(act, "登录轻小说文库", null, box, "登录", null);
        final boolean[] loading = new boolean[1];
        final boolean[] submitting = new boolean[1];

        alt.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                sheet.dismiss();
                Intent i = new Intent(act, WebPassActivity.class);
                i.putExtra(WebPassActivity.EXTRA_URL, store.siteBase() + "/login.php");
                act.startActivityForResult(i, 9001);
            }
        });

        final Runnable loadCap = new Runnable() {
            public void run() {
                if (loading[0]) return;
                loading[0] = true;
                capHint.setVisibility(View.VISIBLE);
                capHint.setText("加载中");
                cap.setImageBitmap(null);
                Jobs.run(new Jobs.Task<byte[]>() {
                    public byte[] run() throws Exception {
                        if (form[0] == null) form[0] = Wenku.openLogin();
                        else return Wenku.reloadCaptcha(form[0]);
                        return form[0].image;
                    }
                }, new Jobs.Done<byte[]>() {
                    public void ok(byte[] d) {
                        loading[0] = false;
                        Wenku.LoginForm f = form[0];
                        if (f == null) return;
                        if (!f.hasCaptcha) {
                            code.setVisibility(View.GONE);
                            capBox.setVisibility(View.GONE);
                            refresh.setVisibility(View.GONE);
                            return;
                        }
                        if (d == null || d.length == 0) {
                            capHint.setText("点此重取");
                            sheet.setError("站点没给校验码图片，点一下右边的刷新");
                            return;
                        }
                        android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(d, 0, d.length);
                        cap.setImageBitmap(bm);
                        capHint.setVisibility(bm == null ? View.VISIBLE : View.GONE);
                        if (bm == null) capHint.setText("点此重取");
                    }
                }, new Jobs.Fail() {
                    public void err(Exception e) {
                        loading[0] = false;
                        capHint.setVisibility(View.VISIBLE);
                        capHint.setText("点此重取");
                        sheet.setError("拿不到校验码：" + msg(e));
                    }
                });
            }
        };

        View.OnClickListener reload = new View.OnClickListener() {
            public void onClick(View v) {
                if (submitting[0]) return;
                form[0] = null;
                code.setText("");
                sheet.clearError();
                loadCap.run();
            }
        };
        capBox.setOnClickListener(reload);
        refresh.setOnClickListener(reload);

        loadCap.run();

        // 「登录」按钮：自己接管提交，失败就留在弹层里换图重试
        sheet.positive.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (submitting[0]) return;
                final String name = u.getText().toString().trim();
                final String pass = pw.getText().toString();
                final String cc = code.getText().toString().trim();
                if (name.length() == 0 || pass.length() == 0) {
                    sheet.setError("账号和密码都要填");
                    return;
                }
                Wenku.LoginForm f = form[0];
                if (f != null && f.hasCaptcha && cc.length() == 0) {
                    sheet.setError("先填图片里的校验码");
                    return;
                }
                submitting[0] = true;
                sheet.clearError();
                sheet.busy(true, "登录中…");
                Jobs.run(new Jobs.Task<Wenku.LoginResult>() {
                    public Wenku.LoginResult run() throws Exception {
                        Wenku.LoginForm f2 = form[0] == null ? Wenku.openLogin() : form[0];
                        return Wenku.submit(f2, name, pass, cc);
                    }
                }, new Jobs.Done<Wenku.LoginResult>() {
                    public void ok(Wenku.LoginResult r) {
                        submitting[0] = false;
                        sheet.busy(false, null);
                        if (r == null) { sheet.setError("登录没有返回结果，再试一次"); return; }
                        if (r.ok) {
                            Login.sync();
                            sheet.dismiss();
                            Toast.makeText(act, "已登录：" + (r.user == null || r.user.length() == 0 ? name : r.user), Toast.LENGTH_SHORT).show();
                            ((MainActivity) act).retheme();
                            return;
                        }
                        sheet.setError(r.message == null || r.message.length() == 0 ? "登录没成功，再试一次" : r.message);
                        if (r.retryCaptcha) {
                            form[0] = null;
                            code.setText("");
                            form[0] = null;
                            loading[0] = false;
                            loadCap.run();
                        }
                    }
                }, new Jobs.Fail() {
                    public void err(Exception e) {
                        submitting[0] = false;
                        sheet.busy(false, null);
                        sheet.setError("登录出错：" + msg(e));
                        form[0] = null;
                        loading[0] = false;
                        loadCap.run();
                    }
                });
            }
        });
    }

    private String msg(Exception e) {
        String m = e.getMessage();
        if (m == null || m.length() == 0) m = e.getClass().getSimpleName();
        return m;
    }
}
