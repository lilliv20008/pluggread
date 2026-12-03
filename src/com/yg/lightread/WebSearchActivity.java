package com.yg.lightread;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 浏览器内核搜索：站点的 search.php 对普通 HTTP 请求可能只回一个空壳页面（几十字节、零书目），
 * 但同一个地址在 WebView 里往往能正常出结果。所以这里用 WebView 打开搜索结果页，
 * 允许用户在页面里自己再用站点的搜索框搜一遍，然后「收下书目」把这一页的书全部抓回 App。
 */
public class WebSearchActivity extends Activity {

    public static final String EXTRA_KEY = "key";
    public static final String EXTRA_AUTHOR = "author";

    private Ui.Pal p;
    private WebView web;
    private String key = "";
    private boolean author = false;
    private boolean done = false;
    private int pollRuns = 0;

    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getIntent() != null) {
            key = getIntent().getStringExtra(EXTRA_KEY);
            author = getIntent().getBooleanExtra(EXTRA_AUTHOR, false);
        }
        if (key == null) key = "";
        p = Ui.pal(this);
        Ui.applySystemBars(this, p.dark);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 6), Ui.statusHeight(this), Ui.dp(this, 14), 0);

        ImageView back = new ImageView(this);
        back.setImageDrawable(Icons.of(Icons.BACK, p.accent));
        back.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));

        TextView title = new TextView(this);
        title.setText("浏览器搜「" + key + "」");
        title.setTextSize(16.5f);
        title.setTextColor(p.text);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        bar.addView(title, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));

        TextView grab = new TextView(this);
        grab.setText("收下书目");
        grab.setTextSize(15.5f);
        grab.setTextColor(p.accent);
        grab.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        grab.setGravity(Gravity.CENTER);
        grab.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 6), 0);
        grab.setIncludeFontPadding(false);
        grab.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { harvest(); }
        });
        bar.addView(grab, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44)));
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44) + Ui.statusHeight(this)));

        View line = new View(this);
        line.setBackgroundColor(p.sep);
        root.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.5f))));

        TextView tip = new TextView(this);
        tip.setText("站点对普通请求常只回一个空壳页，这里用浏览器内核真实加载一次，顺带把验证过掉。"
                + "页面上出现书目会自动收下；如果还是空的，就在网页里的搜索框再搜一次。");
        tip.setTextSize(12.5f);
        tip.setTextColor(p.sub);
        tip.setLineSpacing(Ui.dp(this, 3), 1f);
        tip.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 10));
        root.addView(tip);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        // 必须和 Net 用同一条 UA：cf_clearance 与 UA 绑定，WebView 带 wv 时挑战根本过不去。
        s.setUserAgentString(Store.get(this).userAgent());

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= 21) cm.setAcceptThirdPartyCookies(web, true);
        String ck = Store.get(this).cookie();
        if (ck != null && ck.length() > 0) {
            String[] parts = ck.split(";");
            for (int i = 0; i < parts.length; i++) {
                String pair = parts[i].trim();
                if (pair.length() > 2) cm.setCookie(Store.get(this).siteBase(), pair + "; path=/");
            }
            cm.flush();
        }

        web.setWebViewClient(new WebViewClient() {
            public void onPageFinished(WebView v, String url) {
                syncCookie();
                startPolling();
            }
        });

        String type = author ? "author" : "articlename";
        String url = Store.get(this).siteBase() + "/modules/article/search.php?searchtype=" + type
                + "&searchkey=" + Net.enc(key, "GBK")
                + "&submit=" + Net.enc("搜索", "GBK");
        web.loadUrl(url);
        root.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private void syncCookie() {
        try {
            CookieManager.getInstance().flush();
            String raw = CookieManager.getInstance().getCookie(Store.get(this).siteBase());
            if (raw == null || raw.length() == 0) return;
            Store.get(this).setCookie(raw);
            Login.sync();
        } catch (Throwable ignored) { }
    }

    /**
     * 站点（Cloudflare 等）的验证页要先跑完 JS 才跳转，onPageFinished 只触发一次不够用，
     * 所以每 1.5 秒轻扫一次，最多 40 次（约 60 秒）；抓到书目就自己收下退出。
     */
    private void startPolling() {
        poll.removeCallbacksAndMessages(null);
        poll.post(new Runnable() {
            public void run() {
                if (done || isFinishing()) return;
                if (pollRuns++ >= 40) return;
                scan(true);
                poll.postDelayed(this, 1500);
            }
        });
    }

    private final android.os.Handler poll = new android.os.Handler(android.os.Looper.getMainLooper());

    /** 把当前页面的书目链接扫出来（书号 + 书名），交给书库。 */
    private void harvest() {
        scan(false);
    }

    private void scan(final boolean quiet) {
        if (done) return;
        syncCookie();
        final String js =
                "(function(){var out=[];var seen={};" +
                "var as=document.querySelectorAll('a[href]');" +
                "for(var i=0;i<as.length;i++){var h=as[i].getAttribute('href')||'';" +
                "var m=h.match(/\\/book\\/(\\d+)\\.htm/);if(!m)continue;var id=m[1];" +
                "var t=(as[i].textContent||'').replace(/\\s+/g,' ').trim();" +
                "if(!t){var im=as[i].querySelector('img');if(im){t=(im.getAttribute('alt')||im.getAttribute('title')||'').trim();}}" +
                "var cell=(as[i].closest?as[i].closest('td'):null)||as[i].parentNode;" +
                "var extra=cell?(cell.textContent||'').replace(/\\s+/g,' ').trim():'';" +
                "if(extra.length>140)extra=extra.substring(0,140);" +
                "var am=extra.match(/作者\\s*[：:]\\s*([^\\s]+)/);var au=am?am[1]:'';" +
                "var sm=extra.match(/状态\\s*[：:]\\s*([^\\s]+)/);var st=sm?sm[1]:'';" +
                "if(seen[id]){if(!seen[id].t&&t)seen[id].t=t;if(!seen[id].a&&au)seen[id].a=au;if(!seen[id].s&&st)seen[id].s=st;continue;}" +
                "seen[id]={t:t,a:au,s:st};}" +
                "var r=[];for(var k in seen){r.push(k+'\u0001'+seen[k].t+'\u0001'+seen[k].a+'\u0001'+seen[k].s);}" +
                "return r.join('\\n');})()";
        web.evaluateJavascript(js, new android.webkit.ValueCallback<String>() {
            public void onReceiveValue(String value) {
                android.util.Log.i("LRWEB", "js=" + value);
                List<Models.Book> books = parse(value);
                if (books.isEmpty()) {
                    if (!quiet) {
                        Toast.makeText(WebSearchActivity.this, "这一页没有书目链接，在网页里再搜一次试试", Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                done = true;
                Wenku.browserBooks = books;
                if (Wenku.onBrowserBooks != null) Wenku.onBrowserBooks.run();
                Toast.makeText(WebSearchActivity.this, "已收下 " + books.size() + " 本", Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    /** JS 返回的是 JSON 字符串：每行 "书号\u0001书名\u0001作者\u0001状态"，整体被包了一层引号。 */
    private static List<Models.Book> parse(String json) {
        List<Models.Book> out = new ArrayList<Models.Book>();
        if (json == null) return out;
        String s = json.trim();
        if (s.length() >= 2 && s.charAt(0) == '"') s = unescape(s.substring(1, s.length() - 1));
        String[] lines = s.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String ln = lines[i].trim();
            int bar = ln.indexOf('\u0001');
            String idPart = bar > 0 ? ln.substring(0, bar) : ln;
            String rest = bar > 0 ? ln.substring(bar + 1) : "";
            String[] f = rest.split("\u0001", -1);
            String titlePart = f.length > 0 ? f[0].trim() : "";
            String auPart = f.length > 1 ? f[1].trim() : "";
            String stPart = f.length > 2 ? f[2].trim() : "";
            try {
                int aid = Integer.parseInt(idPart.trim());
                if (aid <= 0) continue;
                Models.Book bk = new Models.Book();
                bk.aid = aid;
                bk.title = titlePart.length() > 0 ? titlePart : ("书号 " + aid);
                bk.author = auPart;
                bk.status = stPart;
                out.add(bk);
            } catch (Exception ignored) { }
        }
        return out;
    }

    private static String unescape(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                if (n == 'n') sb.append('\n');
                else if (n == 't') sb.append('\t');
                else if (n == 'r') sb.append('\r');
                else if (n == '"') sb.append('"');
                else if (n == '\\') sb.append('\\');
                else if (n == 'u' && i + 4 < s.length()) {
                    try {
                        sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                        i += 4;
                    } catch (Exception e) { sb.append('u'); }
                } else sb.append(n);
            } else sb.append(c);
        }
        return sb.toString();
    }
}
