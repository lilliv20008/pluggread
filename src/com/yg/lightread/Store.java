package com.yg.lightread;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class Store {

    public static final int THEME_FOLLOW = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_DARK = 2;

    private static Store INST;
    private final Context app;
    private final SharedPreferences p;

    private Store(Context c) {
        app = c.getApplicationContext();
        p = app.getSharedPreferences("lightread", Context.MODE_PRIVATE);
    }

    public static synchronized Store get(Context c) {
        if (INST == null) INST = new Store(c);
        return INST;
    }

    public Context ctx() { return app; }

    public int themeMode() { return p.getInt("theme", THEME_FOLLOW); }
    public void setThemeMode(int v) { p.edit().putInt("theme", v).apply(); }

    public int accent() { return p.getInt("accent", 0xFF007AFF); }
    public void setAccent(int c) { p.edit().putInt("accent", c).apply(); }

    /** 翻页动画：0 无、1 淡入、2 滑动。 */
    public int pageAnim() { return p.getInt("pageAnim", 2); }
    public void setPageAnim(int v) { p.edit().putInt("pageAnim", v).apply(); }

    /** 书库搜索范围：0 书名、1 作者。 */
    public int searchMode() { return p.getInt("searchMode", 0); }
    public void setSearchMode(int v) { p.edit().putInt("searchMode", v).apply(); }

    /** 音量键翻页。 */
    public boolean volKeys() { return p.getBoolean("volKeys", true); }
    public void setVolKeys(boolean v) { p.edit().putBoolean("volKeys", v).apply(); }

    public int readerBg() { return p.getInt("readerBg", 0); }
    public void setReaderBg(int v) { p.edit().putInt("readerBg", v).apply(); }

    public float fontSp() { return p.getFloat("fontSp", 19f); }
    public void setFontSp(float v) { p.edit().putFloat("fontSp", v).apply(); }

    public float lineMul() { return p.getFloat("lineMul", 1.7f); }
    public void setLineMul(float v) { p.edit().putFloat("lineMul", v).apply(); }

    public float paraGap() { return p.getFloat("paraGap", 0.9f); }
    public void setParaGap(float v) { p.edit().putFloat("paraGap", v).apply(); }

    public int fontFamily() { return p.getInt("fontFamily", 0); }
    public void setFontFamily(int v) { p.edit().putInt("fontFamily", v).apply(); }

    public boolean keepOn() { return p.getBoolean("keepOn", true); }
    public void setKeepOn(boolean v) { p.edit().putBoolean("keepOn", v).apply(); }

    public float brightness() { return p.getFloat("brightness", -1f); }
    public void setBrightness(float v) { p.edit().putFloat("brightness", v).apply(); }

    public String siteBase() {
        String s = p.getString("site", "https://www.wenku8.cc");
        if (s == null || s.length() == 0) s = "https://www.wenku8.cc";
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }
    public void setSiteBase(String v) { p.edit().putString("site", v).apply(); }

    public String cookie() { return p.getString("cookie", ""); }
    /** Cookie 变更计数：MainActivity 用它决定要不要重建当前页。 */
    public static long cookieStamp = 0;
    public void setCookie(String v) { p.edit().putString("cookie", v).apply(); cookieStamp++; }

    /** 自定义 UA：空串表示用 App.UA。Cloudflare 的 cf_clearance 与 UA 绑定，改这里要和粘贴的 Cookie 配套。 */
    public String userAgent() {
        String s = p.getString("ua", "");
        return s == null || s.length() == 0 ? App.defaultUa(App.ctx()) : s.trim();
    }
    public boolean hasCustomUa() { String s = p.getString("ua", ""); return s != null && s.length() > 0; }
    public void setUserAgent(String v) { p.edit().putString("ua", v == null ? "" : v.trim()).apply(); }

    public String userName() { return p.getString("user", ""); }
    public void setUserName(String v) { p.edit().putString("user", v).apply(); }

    public boolean isDark() {
        int m = themeMode();
        if (m == THEME_LIGHT) return false;
        if (m == THEME_DARK) return true;
        int night = app.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    public List<Models.ShelfItem> shelf() { return Models.ShelfItem.list(p.getString("shelf", "[]")); }

    public void saveShelf(List<Models.ShelfItem> items) {
        JSONArray a = new JSONArray();
        for (int i = 0; i < items.size(); i++) a.put(items.get(i).toJson());
        p.edit().putString("shelf", a.toString()).apply();
    }

    public Models.ShelfItem shelfItem(int aid) {
        List<Models.ShelfItem> l = shelf();
        for (int i = 0; i < l.size(); i++) if (l.get(i).aid == aid) return l.get(i);
        return null;
    }

    public void upsert(Models.ShelfItem item) {
        List<Models.ShelfItem> l = shelf();
        boolean found = false;
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).aid == item.aid) {
                item.ts = System.currentTimeMillis();
                l.set(i, item);
                found = true;
                break;
            }
        }
        if (!found) {
            item.ts = System.currentTimeMillis();
            l.add(0, item);
        }
        saveShelf(l);
    }

    public void remove(int aid) {
        List<Models.ShelfItem> l = shelf();
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).aid == aid) { l.remove(i); break; }
        }
        saveShelf(l);
    }

    public void saveProgress(int aid, int chapterIndex, int page, String chapterTitle) {
        Models.ShelfItem s = shelfItem(aid);
        if (s == null) return;
        s.chapterIndex = chapterIndex;
        s.page = page;
        s.chapterTitle = chapterTitle == null ? "" : chapterTitle;
        s.ts = System.currentTimeMillis();
        List<Models.ShelfItem> l = shelf();
        for (int i = 0; i < l.size(); i++) if (l.get(i).aid == aid) { l.set(i, s); break; }
        saveShelf(l);
    }

    public JSONObject progressOf(int aid) {
        try {
            JSONObject all = new JSONObject(p.getString("prog", "{}"));
            return all.optJSONObject(String.valueOf(aid));
        } catch (Exception e) { return null; }
    }

    public void putProgress(int aid, int ci, int page) {
        try {
            JSONObject all = new JSONObject(p.getString("prog", "{}"));
            JSONObject o = new JSONObject();
            o.put("ci", ci);
            o.put("page", page);
            all.put(String.valueOf(aid), o);
            p.edit().putString("prog", all.toString()).apply();
        } catch (Exception ignored) { }
    }
}