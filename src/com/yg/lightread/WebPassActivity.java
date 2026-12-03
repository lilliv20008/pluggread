package com.yg.lightread;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 浏览器验证：站点被 Cloudflare 之类的人机校验挡住时，
 * 在这里用系统 WebView 走一遍验证 / 登录，再把 Cookie 交回给 App。
 */
public class WebPassActivity extends Activity {

    /** 可选：直接打开的网址（比如站点登录页），不传就是站点首页。 */
    public static final String EXTRA_URL = "url";

    private Ui.Pal p;
    private WebView web;
    private boolean loginMode;

    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String target = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_URL);
        loginMode = target != null && target.length() > 0;
        p = Ui.pal(this);
        Ui.applySystemBars(this, p.dark);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 6), Ui.statusHeight(this), Ui.dp(this, 14), 0);
        bar.setBackgroundColor(p.bg);

        ImageView back = new ImageView(this);
        back.setImageDrawable(Icons.of(Icons.BACK, p.accent));
        back.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { save(); }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));

        TextView title = new TextView(this);
        title.setText(loginMode ? "在浏览器里登录" : "浏览器验证");
        title.setTextSize(16.5f);
        title.setTextColor(p.text);
        title.setSingleLine(true);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        bar.addView(title, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));

        TextView done = new TextView(this);
        done.setText("完成");
        done.setTextSize(15.5f);
        done.setTextColor(p.accent);
        done.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        done.setGravity(Gravity.CENTER);
        done.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 6), 0);
        done.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { save(); }
        });
        bar.addView(done, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44)));
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44) + Ui.statusHeight(this)));

        View line = new View(this);
        line.setBackgroundColor(p.sep);
        root.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.5f))));

        TextView tip = new TextView(this);
        tip.setText(loginMode
                ? "在下面这张网页里正常登录（校验码也在这里填），登录好后点右上角「完成」，App 会自动记住登录状态。"
                : "站点被人机校验挡住时，在这里走一遍验证或登录，App 会沿用这里的 Cookie。完成后点右上角「完成」。");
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
        // 没自定义 UA 就沿用 WebView 原生 UA，和 Net 的请求头保持一致
        // 必须和 Net 用同一条 UA：cf_clearance 与 UA 绑定，WebView 带 wv 时挑战根本过不去。
        s.setUserAgentString(Store.get(this).userAgent());
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= 21) cm.setAcceptThirdPartyCookies(web, true);
        web.setWebViewClient(new WebViewClient() {
            public void onPageFinished(WebView v, String url) { harvest(); }
        });
        String openUrl = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_URL);
        web.loadUrl(loginMode && openUrl != null ? openUrl : Store.get(this).siteBase() + "/");
        root.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private void harvest() {
        CookieManager cm = CookieManager.getInstance();
        cm.flush();
        String raw = cm.getCookie(Store.get(this).siteBase());
        if (raw == null || raw.length() == 0) return;
        Map<String, String> m = new LinkedHashMap<String, String>();
        merge(m, Store.get(this).cookie());
        merge(m, raw);
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : m.entrySet()) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        Store.get(this).setCookie(sb.toString());
        Login.sync();
    }

    private static void merge(Map<String, String> m, String raw) {
        if (raw == null) return;
        String[] parts = raw.split(";");
        for (int i = 0; i < parts.length; i++) {
            int eq = parts[i].indexOf('=');
            if (eq > 0) m.put(parts[i].substring(0, eq).trim(), parts[i].substring(eq + 1).trim());
        }
    }

    private void save() {
        harvest();
        String ck = Store.get(this).cookie();
        boolean has = ck != null && ck.length() > 0;
        String un = Store.get(this).userName();
        String msg = !has ? "还没拿到 Cookie，先在页面里完成验证"
                : (un != null && un.length() > 0 ? "已保存，账号：" + un : "已保存，回书架刷新试试");
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        finish();
    }

    public void onBackPressed() { save(); }
}