package com.yg.lightread;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.util.List;

/**
 * 后台用浏览器内核跑一次站点搜索。
 *
 * 站点的 search.php 对普通 HTTP 请求一律只回 42 字节占位页（拦截在 TLS/指纹层，
 * 换编码、换方法、带登录 Cookie 都一样），但同一条地址在 WebView 里能正常出结果。
 * 所以这里把 WebView 缩成 2×2、透明度 0 挂在窗口上，轮询页面里的书目链接，
 * 抓到就回调，用户全程看不到这个页面。
 */
public final class WebSearchEngine {

    public interface Callback {
        void onBooks(List<Models.Book> books);
        void onFail(String why);
    }

    private static WebSearchEngine running;

    private final Activity act;
    private final Callback cb;
    private final WebView web;
    private final Handler h = new Handler(Looper.getMainLooper());
    private int ticks = 0;
    private boolean polling = false;
    private boolean done = false;

    private WebSearchEngine(Activity a, Callback c, WebView w) { act = a; cb = c; web = w; }

    /** 同一时刻只跑一个，新的搜索会顶掉旧的。 */
    public static void cancel() {
        if (running != null) running.stop();
        running = null;
    }

    public static void run(final Activity act, final String key, final boolean author, final Callback cb) {
        start(act, BookScrape.url(Store.get(act).siteBase(), key, author), cb);
    }

    /** 同一个内核也能加载任意列表页（分类浏览、排行榜之类）。 */
    public static void runUrl(final Activity act, final String url, final Callback cb) {
        start(act, url, cb);
    }

    private static void start(final Activity act, final String url, final Callback cb) {
        cancel();
        if (act == null || act.isFinishing()) { cb.onFail("页面已关闭"); return; }
        final WebView w = new WebView(act);
        final WebSearchEngine e = new WebSearchEngine(act, cb, w);
        running = e;
        BookScrape.lastUrl = url;
        BookScrape.lastRows = 0;
        BookScrape.lastSample = "";
        BookScrape.lastTitle = "";

        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUserAgentString(Store.get(act).userAgent());

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(w, true);
        String ck = Store.get(act).cookie();
        if (ck != null && ck.length() > 0) {
            String[] parts = ck.split(";");
            for (int i = 0; i < parts.length; i++) {
                String pair = parts[i].trim();
                if (pair.length() > 2) cm.setCookie(Store.get(act).siteBase(), pair + "; path=/");
            }
            cm.flush();
        }

        w.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String url) {
                e.syncCookie();
                e.startPolling();
            }
        });

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(2, 2);
        lp.leftMargin = -4;
        lp.topMargin = -4;
        try {
            ViewGroup root = (ViewGroup) act.getWindow().getDecorView();
            root.addView(w, lp);
            w.setAlpha(0f);
        } catch (Throwable ignored) { }

        try {
            w.loadUrl(url);
        } catch (Throwable t) {
            e.fail("打不开搜索页");
            return;
        }
        e.h.postDelayed(new Runnable() { public void run() { e.poll(); } }, 2000);
    }

    private void startPolling() { poll(); }

    private void poll() {
        if (done) return;
        if (ticks++ > 24) { fail("等了 40 秒没有结果"); return; }
        try {
            web.evaluateJavascript(BookScrape.JS, new ValueCallback<String>() {
                public void onReceiveValue(String value) {
                    if (done) return;
                    List<Models.Book> books = BookScrape.parse(value);
                    if (!books.isEmpty()) { ok(books); return; }
                    h.postDelayed(new Runnable() { public void run() { poll(); } }, 900);
                }
            });
        } catch (Throwable t) {
            h.postDelayed(new Runnable() { public void run() { poll(); } }, 900);
        }
    }

    private void ok(List<Models.Book> books) {
        if (done) return;
        BookScrape.lastRows = books.size();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < books.size() && i < 5; i++) {
            Models.Book b = books.get(i);
            if (i > 0) sb.append(" / ");
            sb.append(b.title);
            if (b.status != null && b.status.length() > 0) sb.append("（").append(b.status).append("）");
        }
        BookScrape.lastSample = sb.toString();
        syncCookie();
        cb.onBooks(books);
        // 页面标题另取一次：榜单页/登录页/首页一眼能分出来，抓错页时不用再猜。
        // 回调可能不来（页面正在跳转），所以挂一个兜底定时器，到点直接收工。
        final boolean[] closed = { false };
        h.postDelayed(new Runnable() {
            public void run() { if (!closed[0]) { closed[0] = true; stop(); } }
        }, 500);
        try {
            web.evaluateJavascript("document.title", new ValueCallback<String>() {
                public void onReceiveValue(String v) {
                    BookScrape.lastTitle = v == null ? "" : BookScrape.unescape(v.replace("\"", ""));
                    if (!closed[0]) { closed[0] = true; stop(); }
                }
            });
        } catch (Throwable ignored) {
            if (!closed[0]) { closed[0] = true; stop(); }
        }
    }

    private void fail(String why) {
        if (done) return;
        stop();
        cb.onFail(why);
    }

    private void syncCookie() {
        try {
            CookieManager.getInstance().flush();
            String raw = CookieManager.getInstance().getCookie(Store.get(act).siteBase());
            if (raw == null || raw.length() == 0) return;
            Store.get(act).setCookie(raw);
            Login.sync();
        } catch (Throwable ignored) { }
    }

    private void stop() {
        done = true;
        if (running == this) running = null;
        h.removeCallbacksAndMessages(null);
        try {
            ViewGroup parent = (ViewGroup) web.getParent();
            if (parent != null) parent.removeView(web);
            web.loadUrl("about:blank");
            web.destroy();
        } catch (Throwable ignored) { }
    }
}
