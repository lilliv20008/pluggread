package com.yg.lightread;

import android.app.Application;
import android.content.Context;

public class App extends Application {

    /**
     * 统一对外 UA：干净的 Chrome 移动端标识，不带 WebView 的 "; wv" 标记。
     * 系统 WebView 的默认 UA 里带 wv，Cloudflare 会认定「自动化浏览器」并下发过不去的挑战页，
     * 普通 HTTP 请求也会被塞空壳页；所以 WebView 和 Net 都强制用这一条。
     */
    public static final String FALLBACK_UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36";
    private static String uaCache;

    /**
     * App 请求与内置 WebView 用同一个 UA。
     * Cloudflare 下发的 cf_clearance 与 UA 绑定，「浏览器验证」通过后如果 App 用另一个 UA 请求，
     * 拿着这个 Cookie 一样会被判 403，所以这里默认取 WebView 的真实 UA。
     */
    public static String defaultUa(Context c) {
        return FALLBACK_UA;
    }

    private static App INST;

    @Override
    public void onCreate() {
        super.onCreate();
        INST = this;
        Crash.install();
        Store.get(this);
    }

    public static App inst() { return INST; }

    public static Context ctx() { return INST; }
}