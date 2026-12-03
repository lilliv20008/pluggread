package com.yg.lightread;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.net.ssl.SSLException;

/**
 * 网络层。三条硬规则：
 * 1) 手动跟随重定向：POST 撞到 301/302/303 之后一律改 GET，否则会把表单重放到目标页（多数站点回 404/405，
 *    登录其实已经成功却报「登录出错」）；
 * 2) 每个请求都读写同一份 Cookie，写回立即落盘 —— 验证码图片和登录提交必须共用同一个会话；
 * 3) 取验证码这类资源强制 no-cache，并由调用方补随机参数，避免 CDN/代理把旧图发回来。
 */
public final class Net {

    public static class Resp {
        public String body = "";
        public int code = 0;
        public String url = "";
    }

    /** 人机校验（Cloudflare 等）单独一类，UI 据此给出「浏览器验证」入口。 */
    public static class ChallengeException extends IOException {
        public ChallengeException() { super("站点要求人机验证，请到「我的 → 站点 → 浏览器验证」完成后重试"); }
    }

    public static String enc(String s) { return enc(s, "UTF-8"); }

    public static String enc(String s, String charset) {
        try { return URLEncoder.encode(s == null ? "" : s, charset == null ? "UTF-8" : charset); }
        catch (Exception e) { return ""; }
    }

    private static Map<String, String> cookieMap() {
        Map<String, String> m = new LinkedHashMap<String, String>();
        String raw = Store.get(App.ctx()).cookie();
        if (raw != null) {
            String[] parts = raw.split(";");
            for (int i = 0; i < parts.length; i++) {
                int eq = parts[i].indexOf('=');
                if (eq > 0) m.put(parts[i].substring(0, eq).trim(), parts[i].substring(eq + 1).trim());
            }
        }
        return m;
    }

    private static String join(Map<String, String> m) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : m.entrySet()) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    private static void saveCookies(Map<String, String> m) {
        String s = join(m);
        if (!s.equals(Store.get(App.ctx()).cookie())) Store.get(App.ctx()).setCookie(s);
    }

    /** 收下响应里的 Set-Cookie。 */
    private static void absorb(HttpURLConnection c) {
        try {
            Map<String, List<String>> all = c.getHeaderFields();
            List<String> set = null;
            for (Map.Entry<String, List<String>> e : all.entrySet()) {
                String k = e.getKey();
                if (k != null && k.equalsIgnoreCase("Set-Cookie")) { set = e.getValue(); break; }
            }
            if (set == null || set.isEmpty()) return;
            Map<String, String> ck = cookieMap();
            for (int i = 0; i < set.size(); i++) {
                String sc = set.get(i);
                if (sc == null) continue;
                int semi = sc.indexOf(';');
                String pair = semi > 0 ? sc.substring(0, semi) : sc;
                int eq = pair.indexOf('=');
                if (eq <= 0) continue;
                String name = pair.substring(0, eq).trim();
                String value = pair.substring(eq + 1).trim();
                if (value.length() == 0) ck.remove(name);
                else ck.put(name, value);
            }
            saveCookies(ck);
        } catch (Exception ignored) { }
    }

    private static void applyHeaders(HttpURLConnection c, boolean noCache) {
        Store s = Store.get(App.ctx());
        c.setRequestProperty("User-Agent", s.userAgent());
        c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        c.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.6");
        String ref = s.siteBase();
        c.setRequestProperty("Referer", ref.endsWith("/") ? ref : ref + "/");
        if (noCache) {
            c.setRequestProperty("Cache-Control", "no-cache, no-store, max-age=0");
            c.setRequestProperty("Pragma", "no-cache");
        }
        String ck = join(cookieMap());
        if (ck.length() > 0) c.setRequestProperty("Cookie", ck);
    }

    public static Resp get(String url) throws IOException { return request("GET", url, null, "UTF-8", false); }

    public static Resp get(String url, boolean noCache) throws IOException {
        return request("GET", url, null, "UTF-8", noCache);
    }

    public static Resp post(String url, String form) throws IOException { return post(url, form, "UTF-8"); }

    /** 表单按站点自身字符集提交：GBK 站点的中文账号必须用 GBK 编码，否则会被判成用户名或密码错误。 */
    public static Resp post(String url, String form, String charset) throws IOException {
        return request("POST", url, form, charset == null ? "UTF-8" : charset, false);
    }

    private static Resp request(String method, String url, String form, String charset, boolean noCache) throws IOException {
        String cur = url;
        String body = form;
        String verb = method;
        int hops = 0;
        while (hops < 8) {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(cur).openConnection();
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(15000);
                c.setReadTimeout(25000);
                c.setUseCaches(false);
                applyHeaders(c, noCache);
                if ("POST".equals(verb)) {
                    c.setRequestMethod("POST");
                    c.setDoOutput(true);
                    c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                    byte[] out = (body == null ? "" : body).getBytes(Charset.forName(charset));
                    c.setFixedLengthStreamingMode(out.length);
                    OutputStream os = c.getOutputStream();
                    os.write(out);
                    os.flush();
                    os.close();
                }
                int code = c.getResponseCode();
                absorb(c);
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = c.getHeaderField("Location");
                    if (loc != null && loc.length() > 0) {
                        cur = new URL(new URL(cur), loc).toString();
                        if (code != 307 && code != 308) { verb = "GET"; body = null; }
                        hops++;
                        continue;
                    }
                }
                byte[] data = readAll(code >= 400 ? c.getErrorStream() : c.getInputStream());
                Resp r = new Resp();
                r.code = code;
                r.url = cur;
                r.body = decode(data, c.getContentType());
                if (isChallenge(code, r.body)) throw new ChallengeException();
                if (code >= 400) throw new IOException("站点返回 HTTP " + code + (code == 404 ? "（页面不存在）" : ""));
                return r;
            } catch (IOException e) {
                throw friendly(e);
            } finally {
                if (c != null) c.disconnect();
            }
        }
        throw new IOException("重定向次数过多，检查站点地址");
    }

    /** 取原始字节（验证码图片），带 Cookie / UA，默认禁缓存。 */
    public static byte[] raw(String url) throws IOException { return raw(url, true); }

    public static byte[] raw(String url, boolean noCache) throws IOException {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(true);
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setUseCaches(false);
            applyHeaders(c, noCache);
            c.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/png,image/*,*/*;q=0.8");
            int code = c.getResponseCode();
            absorb(c);
            if (code >= 400) {
                byte[] err = readAll(c.getErrorStream());
                if (isChallenge(code, decode(err, c.getContentType()))) throw new ChallengeException();
                throw new IOException("站点返回 HTTP " + code);
            }
            return readAll(c.getInputStream());
        } catch (IOException e) {
            throw friendly(e);
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static boolean isChallenge(int code, String body) {
        if (body == null) return false;
        if (code != 403 && code != 429 && code != 503) return false;
        String s = body.toLowerCase();
        return s.contains("cf_chl_opt") || s.contains("challenges.cloudflare.com")
                || s.contains("just a moment") || s.contains("attention required")
                || s.contains("checking your browser");
    }

    /** 网络异常翻译成人话，UI 直接显示。 */
    static IOException friendly(IOException e) {
        if (e instanceof ChallengeException) return e;
        if (e instanceof UnknownHostException) return new IOException("域名解析不了，检查站点地址或网络");
        if (e instanceof SocketTimeoutException) return new IOException("连接超时，站点响应太慢");
        if (e instanceof ConnectException) return new IOException("连不上站点，域名或端口不对");
        if (e instanceof SSLException) return new IOException("HTTPS 握手失败，可试着把站点地址改成 http://");
        String m = e.getMessage();
        if (m != null && (m.startsWith("站点返回") || m.startsWith("域名") || m.startsWith("连接") )) return e;
        String low = m == null ? "" : m.toLowerCase();
        if (low.contains("unexpected end of stream") || low.contains("connection reset")
                || low.contains("broken pipe") || low.contains("failed to connect")
                || low.contains("econnrefused") || low.contains("connection refused")) {
            return new IOException("连不上站点（连接被断开），检查网络或换个站点地址");
        }
        if (low.contains("unable to resolve host") || low.contains("unknownhost")) {
            return new IOException("域名解析不了，检查站点地址或网络");
        }
        return new IOException(m == null || m.length() == 0 ? "网络异常" : m);
    }

    private static byte[] readAll(InputStream in) throws IOException {
        if (in == null) return new byte[0];
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return bos.toByteArray();
    }

    public static String decode(byte[] data, String ctype) {
        String cs = null;
        if (ctype != null) {
            String low = ctype.toLowerCase();
            int i = low.indexOf("charset=");
            if (i >= 0) {
                cs = low.substring(i + 8).trim();
                int semi = cs.indexOf(';');
                if (semi > 0) cs = cs.substring(0, semi);
                cs = cs.replace("\"", "").trim();
            }
        }
        if (cs == null) {
            int n = Math.min(data.length, 2048);
            String head = new String(data, 0, n, Charset.forName("ISO-8859-1")).toLowerCase();
            int i = head.indexOf("charset=");
            if (i >= 0) {
                String t = head.substring(i + 8);
                StringBuilder sb = new StringBuilder();
                for (int k = 0; k < t.length(); k++) {
                    char ch = t.charAt(k);
                    if (Character.isLetterOrDigit(ch) || ch == '-' || ch == '_') sb.append(ch);
                    else break;
                }
                cs = sb.toString();
            }
        }
        if (cs == null || cs.length() == 0) cs = "utf-8";
        if (cs.equals("gb2312") || cs.equals("gbk") || cs.equals("gb18030")) cs = "GBK";
        try {
            Charset c = Charset.forName(cs);
            String s = new String(data, c);
            if (s.indexOf('\ufffd') >= 0 && !cs.equalsIgnoreCase("utf-8")) {
                return new String(data, Charset.forName("UTF-8"));
            }
            return s;
        } catch (Exception e) {
            try { return new String(data, Charset.forName("GBK")); } catch (Exception e2) { return new String(data); }
        }
    }
}
