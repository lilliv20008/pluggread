package com.yg.lightread;

/** JVM 测试用 Store：把 SharedPreferences 换成内存 Map。 */
public final class Store {
    private static Store INST;
    private final java.util.Map<String,String> m = new java.util.HashMap<String,String>();
    public static long cookieStamp = 0;
    public static synchronized Store get(Object c) { if (INST == null) INST = new Store(); return INST; }
    public String siteBase() {
        String s = m.get("site");
        if (s == null || s.length() == 0) s = "https://www.wenku8.cc";
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }
    public void setSiteBase(String v) { m.put("site", v); }
    public String cookie() { String s = m.get("cookie"); return s == null ? "" : s; }
    public void setCookie(String v) { m.put("cookie", v == null ? "" : v); cookieStamp++; }
    public String userAgent() { String s = m.get("ua"); return s == null || s.length() == 0 ? App.FALLBACK_UA : s; }
    public boolean hasCustomUa() { String s = m.get("ua"); return s != null && s.length() > 0; }
    public void setUserAgent(String v) { m.put("ua", v); }
    public String userName() { String s = m.get("user"); return s == null ? "" : s; }
    public void setUserName(String v) { m.put("user", v == null ? "" : v); }
}
