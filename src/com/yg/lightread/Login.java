package com.yg.lightread;

import java.net.URLDecoder;

/** 从站点 Cookie 里读出登录状态：文库把用户名放在 jieqiUserName 或 jieqiUserInfo 里。 */
public final class Login {

    private Login() { }

    public static String nameFromCookie(String raw) {
        if (raw == null || raw.length() == 0) return null;
        String[] parts = raw.split(";");
        String direct = null, info = null;
        for (int i = 0; i < parts.length; i++) {
            String s = parts[i].trim();
            int eq = s.indexOf('=');
            if (eq <= 0) continue;
            String k = s.substring(0, eq).trim();
            String v = s.substring(eq + 1).trim();
            if (k.equalsIgnoreCase("jieqiUserName") || k.equalsIgnoreCase("username")) direct = v;
            else if (k.equalsIgnoreCase("jieqiUserInfo")) info = v;
        }
        String got = direct;
        if ((got == null || got.length() == 0) && info != null) {
            String[] f = info.split("[&;,|]");
            for (int i = 0; i < f.length; i++) {
                int eq = f[i].indexOf('=');
                if (eq > 0 && f[i].substring(0, eq).trim().equalsIgnoreCase("jieqiUserName"))
                    got = f[i].substring(eq + 1).trim();
            }
        }
        if (got == null || got.length() == 0 || got.equalsIgnoreCase("guest")) return null;
        try {
            got = URLDecoder.decode(got, "UTF-8");
        } catch (Exception e) {
            try {
                got = new String(got.getBytes("ISO-8859-1"), "GBK");
            } catch (Exception ignored) { }
        }
        return got;
    }

    /** 根据已保存的 Cookie 更新「我的 → 文库账号」的显示名。 */
    public static void sync() {
        Store s = Store.get(App.ctx());
        String u = nameFromCookie(s.cookie());
        if (u != null && u.length() > 0) s.setUserName(u);
        else if (s.cookie() == null || s.cookie().length() == 0) s.setUserName("");
    }
}
