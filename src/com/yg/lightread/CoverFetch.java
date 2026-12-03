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
 * 搜索页的书目行里没有封面图，封面只印在每本书自己的详情页上。
 * 这里按顺序在后台用浏览器内核打开每本书的详情页，抠出最大的那张图当封面，
 * 抓到一张就回调一张，列表里的占位色块会被真实封面逐张替换。
 */
public final class CoverFetch {

    public interface Callback {
        void onCover(int aid, String url);
        void onDone();
    }

    private static final String JS =
            "(function(){function abs(u){if(!u)return '';if(u.indexOf('http')===0)return u;" +
            "try{return new URL(u,location.href).href;}catch(e){return '';}}" +
            "var best='',area=0,ims=document.images;" +
            "for(var i=0;i<ims.length;i++){var im=ims[i];" +
            "var w=im.naturalWidth||im.width||0,h=im.naturalHeight||im.height||0;" +
            "if(w<60||h<60)continue;" +
            "var s=abs(im.getAttribute('src')||im.getAttribute('data-src')||'');" +
            "if(!s)continue;if(/logo|icon|banner|avatar|advert/i.test(s))continue;" +
            "if(w*h>area){area=w*h;best=s;}}" +
            "return best;})()";

    private static CoverFetch running;

    private final Activity act;
    private final List<Models.Book> books;
    private final Callback cb;
    private final WebView web;
    private final Handler h = new Handler(Looper.getMainLooper());
    private int at = -1;
    private int ticks = 0;
    private boolean done = false;

    private CoverFetch(Activity a, List<Models.Book> b, Callback c, WebView w) {
        act = a; books = b; cb = c; web = w;
    }

    public static void cancel() {
        if (running != null) running.stop();
        running = null;
    }

    public static void run(Activity act, List<Models.Book> books, Callback cb) {
        cancel();
        if (act == null || act.isFinishing() || books == null || books.isEmpty()) { cb.onDone(); return; }
        WebView w = new WebView(act);
        final CoverFetch f = new CoverFetch(act, books, cb, w);
        running = f;

        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true);
        s.setUserAgentString(Store.get(act).userAgent());
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);

        w.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String url) {
                f.h.removeCallbacksAndMessages(null);
                f.h.postDelayed(new Runnable() { public void run() { f.grab(); } }, 500);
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

        f.next();
    }

    private void next() {
        at++;
        if (at >= books.size()) { done(); return; }
        ticks = 0;
        try {
            web.loadUrl(Store.get(act).siteBase() + "/book/" + books.get(at).aid + ".htm");
        } catch (Throwable t) {
            done();
            return;
        }
        h.postDelayed(new Runnable() { public void run() { grab(); } }, 5000);
    }

    private void grab() {
        if (done) return;
        if (ticks++ > 1) { next(); return; }
        try {
            web.evaluateJavascript(JS, new ValueCallback<String>() {
                public void onReceiveValue(String value) {
                    if (done) return;
                    String url = value == null ? "" : BookScrape.unescape(value.trim());
                    if (url.length() > 4 && at < books.size()) {
                        cb.onCover(books.get(at).aid, url);
                    }
                    h.postDelayed(new Runnable() { public void run() { next(); } }, 250);
                }
            });
        } catch (Throwable t) {
            next();
        }
    }

    private void done() {
        if (done) return;
        stop();
        cb.onDone();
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
