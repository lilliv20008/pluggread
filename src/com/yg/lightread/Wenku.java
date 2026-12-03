package com.yg.lightread;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Wenku {

    public static class ApiException extends IOException {
        public ApiException(String m) { super(m); }
    }

    private static final Pattern ROW = Pattern.compile("<tr[^>]*>(.*?)</tr>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern BLINK = Pattern.compile("href=[\"']([^\"']*?/book/(\\d+)\\.htm[^\"']*)[\"'][^>]*>(.*?)</a>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
    private static final Pattern IMG = Pattern.compile("<img[^>]+src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern CELL = Pattern.compile("(?is)<td[^>]*class=[\"'](vcss|ccss)[\"'][^>]*>(.*?)</td>");

    private static final String[] AD_MARKS = new String[] {
            "wenku8", "轻小说文库", "请记住本站", "最新最全", "手机阅读", "加入书签",
            "上一章", "下一章", "返回目录", "章节目录", "本书目录", "www.", "http://",
            "https://", "笔趣阁", "全文阅读"
    };

    public static String base() { return Store.get(App.ctx()).siteBase(); }

    /** 站点把未登录请求重定向到登录页时，给出明确提示而不是「没有结果」。 */
    static void needLogin(Net.Resp r) throws ApiException {
        if (r == null) return;
        String u = r.url == null ? "" : r.url.toLowerCase();
        if (u.contains("/login.php")) {
            throw new ApiException("这个站点要登录才能看列表：点「我的 → 文库账号」登录，或用「浏览器登录」。");
        }
    }

    public static String abs(String url) {
        if (url == null) return "";
        String u = url.trim();
        if (u.startsWith("http://") || u.startsWith("https://")) return u;
        if (u.startsWith("//")) return "https:" + u;
        if (u.startsWith("/")) return base() + u;
        try { return new URL(new URL(base() + "/"), u).toString(); } catch (Exception e) { return base() + "/" + u; }
    }

    /**
     * 列表页往往没有封面图，但站点的封面地址是可推导的：
     * http://img.wenku8.com/image/{aid/1000}/{aid}/{aid}s.jpg（aid 38 -> /image/0/38/38s.jpg）。
     */
    public static String coverUrl(int aid) {
        if (aid <= 0) return "";
        String b = base();
        String host;
        if (b.contains("wenku8")) host = "http://img.wenku8.com";
        else host = b;
        return host + "/image/" + (aid / 1000) + "/" + aid + "/" + aid + "s.jpg";
    }

    private static int aidOf(String url) {
        Matcher m = Pattern.compile("/book/(\\d+)\\.htm").matcher(url == null ? "" : url);
        if (m.find()) return Integer.parseInt(m.group(1));
        return 0;
    }

    /** 搜索范围：0 书名（站点 searchtype=articlename）、1 作者（searchtype=author）。 */
    public static final int BY_NAME = 0;
    public static final int BY_AUTHOR = 1;

    /** 上次搜索实际用到的地址和结果，出问题时给「我的 → 关于」里的诊断用。 */
    public static String searchTrace = "";

    /** 上次搜索没结果的真实原因：决定空态里给哪个出口。 */
    public static final int MISS_NONE = 0;    // 站点确实没有这本书
    public static final int MISS_LOGIN = 1;   // 站点要求先登录（回的是登录页）
    public static final int MISS_BLOCK = 2;   // 回的是几十字节的占位/拦截页
    public static int lastMiss = MISS_NONE;

    /** 浏览器内核搜到并交回来的书目：WebSearchActivity 写入，书库切回来时消费一次。 */
    public static List<Models.Book> browserBooks = null;
    /** 浏览器内核抓到书目后回调（书库页在场时立刻铺开，不必等切页）。 */
    public static Runnable onBrowserBooks = null;

    public static List<Models.Book> search(String key) throws IOException {
        return search(key, BY_NAME);
    }

    /**
     * 站点是 GBK 页面：searchkey 用 UTF-8 百分号编码发过去，服务端按 GBK 解就成了乱码，
     * 页面能打开却「零结果」——这正是「搜什么都说没找到」的原因。
     * 所以按 GBK / UTF-8 / 带 do=search / POST 依次试，谁先出结果用谁；
     * 都通但都没结果才算真的没有。每次尝试的地址和响应都记进 searchTrace，方便回传定位。
     */
    public static List<Models.Book> search(String key, int mode) throws IOException {
        String type = mode == BY_AUTHOR ? "author" : "articlename";
        String page = base() + "/modules/article/search.php";
        StringBuilder trace = new StringBuilder();
        trace.append("站点 ").append(base()).append('\n');
        trace.append(mode == BY_AUTHOR ? "按作者" : "按书名").append(" 「").append(key).append("」\n");
        trace.append(cookieNote()).append('\n');
        lastMiss = MISS_NONE;
        IOException last = null;
        boolean anyOk = false;
        // 依次尝试：编码（GBK/UTF-8 两种）、参数形态（带 submit / 不带 / 带 page / 带 do）、方法（GET/POST）。
        // 谁先拿到带书目的页面用谁；响应体短到像空壳（< 120B，实测真站回 42B）的不算数，继续下一种。
        String[] plans = new String[] { "GET:GBK", "GET:UTF-8", "GET:GBK:nosubmit",
                "GET:GBK:page", "GET:GBK:do", "POST:GBK", "POST:UTF-8" };
        String bestBody = "";
        for (int i = 0; i < plans.length; i++) {
            String[] plan = plans[i].split(":");
            String extra = plan.length > 2 ? plan[2] : "";
            try {
                Net.Resp resp;
                if (plan[0].equals("GET")) {
                    String cs = plan[1];
                    String u = page + "?searchtype=" + type + "&searchkey=" + Net.enc(key, cs);
                    if (!extra.equals("nosubmit") && !extra.equals("page")) {
                        u += "&submit=" + Net.enc("搜索", cs);
                    }
                    if (extra.equals("page")) u += "&page=1";
                    if (extra.equals("do")) u += "&do=search";
                    resp = Net.get(u);
                } else {
                    String cs = plan[1];
                    String form = "searchtype=" + type + "&searchkey=" + Net.enc(key, cs)
                            + "&submit=" + Net.enc("搜索", cs);
                    resp = Net.post(page, form, cs);
                }
                int len = resp.body == null ? 0 : resp.body.length();
                if (len > bestBody.length()) bestBody = resp.body;
                // 空壳页面（站点有时对游客吐一个 42 字节的空 HTML）当失败，继续试下一种
                List<Models.Book> out = len < 120 ? new ArrayList<Models.Book>() : collect(resp);
                anyOk = true;
                trace.append(plans[i]).append(" → HTTP ").append(resp.code).append(" / ").append(len).append("B");
                if (resp.url != null && resp.url.contains("/book/")) trace.append(" 跳到详情页");
                else if (out.isEmpty()) {
                    if (len < 120) trace.append(" 空壳页面");
                    else if (resp.body != null && resp.body.contains("没有找到")) trace.append(" 站点说没有");
                    else trace.append(" 页面里没有书目行");
                }
                trace.append(" / 命中 ").append(out.size()).append('\n');
                if (!out.isEmpty()) {
                    searchTrace = trace.toString();
                    return out;
                }
            } catch (Net.ChallengeException ce) {
                searchTrace = trace.append(plans[i]).append(" → 需要人机验证").toString();
                throw ce;
            } catch (IOException e) {
                last = e;
                trace.append(plans[i]).append(" → ").append(e.getClass().getSimpleName())
                        .append(' ').append(e.getMessage()).append('\n');
            }
        }
        if (bestBody.length() > 0) {
            String low = bestBody.toLowerCase();
            if (low.contains("frmlogin") || low.contains("login.php")) lastMiss = MISS_LOGIN;
            else if (bestBody.length() < 120) lastMiss = MISS_BLOCK;
            trace.append("返回内容 ").append(bestBody.length()).append("B：\n").append(snippet(bestBody)).append('\n');
            if (bestBody.length() < 400 && bestBody.indexOf("<html>") >= 0) {
                trace.append("这不是站点的搜索结果页，像是反爬/验证层返回的占位页。\n"
                        + "回到搜索页点「用浏览器内核搜」过一次，抓到书目后 Cookie 会留在 App 里。\n");
            }
        }
        searchTrace = trace.toString();
        if (!anyOk && last != null) throw last;
        return new ArrayList<Models.Book>();
    }

    /** 诊断用：Cookie 数量与是否带反爬令牌（有令牌说明浏览器内核已经把验证过掉了）。 */
    private static String cookieNote() {
        String ck = Store.get(App.ctx()).cookie();
        if (ck == null || ck.length() == 0) return "Cookie 0 项";
        int n = 0;
        boolean token = false;
        String[] ps = ck.split(";");
        for (int i = 0; i < ps.length; i++) {
            String p = ps[i];
            if (p.indexOf('=') <= 0) continue;
            n++;
            String low = p.toLowerCase();
            if (low.contains("clearance") || low.contains("cf_bm") || low.contains("acw_sc")
                    || low.contains("jsluid") || low.contains("jieqi")) token = true;
        }
        return "Cookie " + n + " 项" + (token ? "（含站点令牌）" : "");
    }

    /** 诊断用：把返回内容压成一行可读片段。 */
    private static String snippet(String s) {
        if (s == null) return "";
        String t = s.replace("\r", "").replace("\n", "\u23ce").replace("\t", " ");
        while (t.indexOf("  ") >= 0) t = t.replace("  ", " ");
        return t.length() > 300 ? t.substring(0, 300) + "…" : t;
    }

    /** 一次搜索响应 → 书目列表（直接跳到详情页、搜索结果表、兜底扫链接三条路）。 */
    private static List<Models.Book> collect(Net.Resp r) throws IOException {
        if (r.url != null && r.url.contains("/book/")) {
            List<Models.Book> one = new ArrayList<Models.Book>();
            Models.Book b = parseHeader(r.body, aidOf(r.url));
            if (b.title.length() > 0) one.add(b);
            if (!one.isEmpty()) return one;
        }
        needLogin(r);
        List<Models.Book> out = parseList(r.body);
        if (out.isEmpty() && r.body != null && r.body.contains("/book/")) out = linkFallback(r.body);
        return out;
    }

    /** 列表类请求（分类/排行）也顺手判一次缺席原因：StoreTab 据此决定要不要换浏览器内核。 */
    private static void markMiss(String body) {
        if (body == null) { lastMiss = MISS_BLOCK; return; }
        String low = body.toLowerCase();
        if (low.contains("frmlogin") || low.contains("login.php")) { lastMiss = MISS_LOGIN; return; }
        lastMiss = body.length() < 120 ? MISS_BLOCK : MISS_NONE;
    }

    public static String classUrl(int classId, int page) {
        StringBuilder sb = new StringBuilder(base() + "/modules/article/articlelist.php?class=" + classId);
        if (page > 1) sb.append("&page=").append(page);
        return sb.toString();
    }

    public static List<Models.Book> browse(int classId, int page) throws IOException {
        return listing(classUrl(classId, page));
    }

    /** 排行榜：站点 /modules/article/toplist.php?t=allvisit|allvote|monthvisit|weekvisit|dayvisit|postdate。
     *  注意路径必须带 /modules/article/ —— 根目录下的 /toplist.php 是 404 页。 */
    public static final String[] TOP_KEYS = { "allvisit", "allvote", "monthvisit", "weekvisit", "dayvisit", "postdate" };
    public static final String[] TOP_NAMES = { "总点击", "总推荐", "月点击", "周点击", "日点击", "最近更新" };

    public static String toplistUrl(String key) {
        return base() + "/modules/article/toplist.php?t=" + (key == null || key.length() == 0 ? "allvisit" : key);
    }

    public static List<Models.Book> toplist(String key) throws IOException {
        return listing(toplistUrl(key));
    }

    /** 分类页和排行榜页结构一样（一堆 /book/N.htm 行），走同一套解析。 */
    private static List<Models.Book> listing(String url) throws IOException {
        lastMiss = MISS_NONE;
        Net.Resp r = Net.get(url);
        needLogin(r);
        markMiss(r.body);
        List<Models.Book> out = parseList(r.body);
        if (out.isEmpty()) out = linkFallback(r.body);
        return out;
    }

    public static List<Models.Cat> categories() throws IOException {
        List<Models.Cat> out = new ArrayList<Models.Cat>();
        out.add(new Models.Cat(0, "全部"));
        try {
            String html = Net.get(base() + "/modules/article/articlelist.php?class=0").body;
            Matcher m = Pattern.compile("(?i)href=[\"'][^\"']*articlelist\\.php\\?class=(\\d+)[^\"']*[\"'][^>]*>([^<]{1,12})</a>").matcher(html);
            while (m.find()) {
                int id = Integer.parseInt(m.group(1));
                String name = Html.decode(m.group(2)).trim();
                if (name.length() == 0 || id == 0) continue;
                boolean dup = false;
                for (int i = 0; i < out.size(); i++) if (out.get(i).id == id) dup = true;
                if (!dup) out.add(new Models.Cat(id, name));
            }
        } catch (Exception ignored) { }
        // 站点被挡时宁可只留「全部」，也不编造 id：假分类只会把用户送进错误的书架。
        return out;
    }

    public static Models.BookDetail detail(int aid) throws IOException {
        Net.Resp r = Net.get(base() + "/book/" + aid + ".htm");
        needLogin(r);
        Models.BookDetail d = new Models.BookDetail();
        d.book = parseHeader(r.body, aid);
        if (d.book.title.length() == 0) throw new ApiException("无法解析书籍信息，请检查站点地址");
        String cat = catalogUrl(r.body, aid);
        try {
            Net.Resp c = Net.get(cat);
            needLogin(c);
            d.chapters = parseChapters(c.body, cat);
        } catch (Exception ignored) { }
        if (d.chapters.isEmpty()) d.chapters = parseChapters(r.body, base() + "/book/" + aid + ".htm");
        return d;
    }

    private static String catalogUrl(String html, int aid) {
        Matcher m = Pattern.compile("(?i)href=[\"']([^\"']*/novel/[^\"']*/index\\.htm)[\"']").matcher(html == null ? "" : html);
        if (m.find()) return abs(m.group(1));
        return base() + "/novel/0/" + aid + "/index.htm";
    }

    public static String chapterText(String url) throws IOException {
        Net.Resp r = Net.get(abs(url));
        String html = r.body;
        String c = Html.div(html, "content");
        if (c == null) c = Html.div(html, "chaptercontent");
        if (c == null) c = Html.div(html, "htmlContent");
        String text = Html.text(c != null ? c : html);
        text = filter(text);
        if (text.replace(" ", "").length() < 20) {
            throw new ApiException("内容为空，可能需要在「我的」中登录后再读");
        }
        return text;
    }

    private static String filter(String text) {
        String[] lines = text.split("\n");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            String ln = lines[i].trim();
            if (ln.length() == 0) { sb.append("\n"); continue; }
            boolean bad = false;
            if (ln.length() < 120) {
                for (int k = 0; k < AD_MARKS.length; k++) {
                    if (ln.toLowerCase().contains(AD_MARKS[k].toLowerCase())) { bad = true; break; }
                }
            }
            if (!bad) sb.append(ln).append("\n");
        }
        String out = sb.toString();
        while (out.contains("\n\n\n")) out = out.replace("\n\n\n", "\n\n");
        return out.trim();
    }

    private static Models.Book parseHeader(String html, int aid) {
        Models.Book b = new Models.Book();
        b.aid = aid;
        String t = Html.first("(?is)<div[^>]*id=[\"']title[\"'][^>]*>(.*?)</div>", html, 1);
        if (t == null) t = Html.first("(?is)<title>(.*?)</title>", html, 1);
        String title = Html.strip(t);
        int bar = title.indexOf('_');
        if (bar > 0) title = title.substring(0, bar);
        bar = title.indexOf(" - ");
        if (bar > 0) title = title.substring(0, bar);
        b.title = title.trim();

        b.author = field(html, "作[\\s\\u3000]*者", 40);
        b.status = field(html, "状[\\s\\u3000]*态", 20);
        b.chars = field(html, "字[\\s\\u3000]*数", 20);
        b.update = field(html, "更[\\s\\u3000]*新", 30);
        if (b.status.length() == 0) b.status = field(html, "连载", 20);

        Matcher mi = IMG.matcher(html);
        while (mi.find()) {
            String src = mi.group(1);
            String low = src.toLowerCase();
            if (low.contains("wenku8") && (low.endsWith(".jpg") || low.endsWith(".png") || low.endsWith(".jpeg") || low.contains("/image/"))) {
                b.cover = abs(src);
                break;
            }
        }
        if (b.cover == null || b.cover.length() == 0) b.cover = coverUrl(aid);
        String intro = Html.first("(?is)简[\\s\\u3000]*介\\s*[：:]\\s*(?:<[^>]*>)*\\s*([^<]{10,4000})", html, 1);
        if (intro == null) intro = Html.div(html, "intro");
        if (intro == null) {
            intro = Html.first("(?is)<div[^>]*style=[\"'][^\"']*font-size\\s*:\\s*14px[^\"']*[\"'][^>]*>(.*?)</div>", html, 1);
        }
        b.intro = Html.text(intro);
        return b;
    }

    private static String field(String html, String label, int max) {
        String v = Html.first("(?is)" + label + "\\s*[：:]\\s*(?:<[^>]*>)*\\s*([^<>\\n]{1," + max + "})", html, 1);
        if (v == null) return "";
        return Html.decode(v).trim();
    }

    private static List<Models.Chapter> parseChapters(String html, String pageUrl) {
        List<Models.Chapter> out = new ArrayList<Models.Chapter>();
        String scope = Html.div(html, "content");
        if (scope == null) scope = html;
        String bookUrl = pageUrl == null ? base() + "/" : pageUrl;
        Matcher m = CELL.matcher(scope);
        while (m.find()) {
            boolean vol = m.group(1).equalsIgnoreCase("vcss");
            String inner = m.group(2);
            String title = Html.strip(inner).trim();
            title = title.replaceAll("\\s+", " ");
            if (vol) {
                if (title.length() > 0) out.add(new Models.Chapter(title, "", true));
                continue;
            }
            String href = Html.first("href=[\"']([^\"']+)[\"']", inner, 1);
            if (href != null && title.length() > 0 && !href.contains("/book/")) {
                out.add(new Models.Chapter(title, resolve(bookUrl, href), false));
            }
        }
        if (out.isEmpty()) {
            Matcher a = BLINK.matcher(scope);
            while (a.find()) {
                String title = Html.strip(a.group(3)).trim();
                if (title.length() > 0) out.add(new Models.Chapter(title, resolve(bookUrl, a.group(1)), false));
            }
        }
        if (out.isEmpty()) {
            Matcher a = Pattern.compile("(?is)<a[^>]+href=[\"']([^\"']*/novel/[^\"']+?/(?:\\d+)\\.htm)[\"'][^>]*>(.*?)</a>").matcher(scope);
            while (a.find()) {
                String title = Html.strip(a.group(2)).trim();
                if (title.length() == 0) continue;
                out.add(new Models.Chapter(title, resolve(bookUrl, a.group(1)), false));
            }
        }
        return out;
    }

    private static String resolve(String baseUrl, String rel) {
        try { return new URL(new URL(baseUrl), rel).toString(); } catch (Exception e) { return abs(rel); }
    }

    private static List<Models.Book> parseList(String html) {
        List<Models.Book> out = new ArrayList<Models.Book>();
        if (html == null) return out;
        Matcher row = ROW.matcher(html);
        while (row.find()) {
            String chunk = row.group(1);
            Matcher link = BLINK.matcher(chunk);
            if (!link.find()) continue;
            Models.Book b = new Models.Book();
            b.aid = Integer.parseInt(link.group(2));
            b.title = Html.strip(link.group(3)).trim();
            if (b.title.length() == 0) continue;
            b.author = field(chunk, "作[\\s\\u3000]*者", 40);
            if (b.author.length() == 0) {
                String t = Html.text(chunk);
                String[] parts = t.split("\\s+");
                for (int i = 0; i < parts.length; i++) {
                    String s = parts[i].trim();
                    if (s.length() >= 1 && s.length() <= 14 && !s.equals(b.title) && !s.matches("[0-9，,。.\\s]+") && i > 0) {
                        b.author = s;
                        break;
                    }
                }
            }
            // 分类列表里状态/字数可能在某个单元格：本地筛选要用到，缺了就等于「筛不出来」
            if (b.status.length() == 0) {
                String st = Html.first("(?is)(连载中|已完结|已完成)", chunk, 1);
                if (st != null) b.status = st;
            }
            if (b.chars.length() == 0) {
                String ch = Html.first("(?is)([0-9][0-9.,]*)\\s*万?\\s*字", chunk, 1);
                if (ch != null) b.chars = ch.replaceAll("\\s+", "");
            }
            Matcher mi = IMG.matcher(chunk);
            if (mi.find()) b.cover = abs(mi.group(1));
            if (b.cover == null || b.cover.length() == 0) b.cover = coverUrl(b.aid);
            boolean dup = false;
            for (int i = 0; i < out.size(); i++) if (out.get(i).aid == b.aid) dup = true;
            if (!dup) out.add(b);
        }
        return out;
    }

    private static List<Models.Book> linkFallback(String html) {
        List<Models.Book> out = new ArrayList<Models.Book>();
        Matcher m = BLINK.matcher(html);
        while (m.find()) {
            Models.Book b = new Models.Book();
            b.aid = Integer.parseInt(m.group(2));
            b.title = Html.strip(m.group(3)).trim();
            if (b.title.length() == 0) continue;
            b.cover = coverUrl(b.aid);
            boolean dup = false;
            for (int i = 0; i < out.size(); i++) if (out.get(i).aid == b.aid) dup = true;
            if (!dup) out.add(b);
        }
        return out;
    }

    // ==================================================================
    //  登录：整个流程围绕「同一个会话」设计
    // ==================================================================

    /** 登录页解析结果：提交端点、校验码地址、隐藏字段、页面字符集。 */
    public static class LoginForm {
        public String pageUrl = "";
        public String action = "";
        public String captchaUrl = "";
        public String charset = "GBK";
        public boolean hasCaptcha;
        public boolean hasUseCookie;
        public boolean hasSubmitField;
        public final Map<String, String> hidden = new LinkedHashMap<String, String>();
        public byte[] image;
    }

    public static class LoginResult {
        public boolean ok;
        public String message = "";
        public String user = "";
        /** 失败原因是校验码 → 界面应当换一张图重试。 */
        public boolean retryCaptcha;
    }

    private static final Pattern FORM = Pattern.compile("(?is)<form\\b([^>]*)>(.*?)</form>");
    private static final Pattern INPUT = Pattern.compile("(?is)<input\\b([^>]*)>");
    private static final Pattern SELECT = Pattern.compile("(?is)<select\\b[^>]*name=[\"']?([\\w\\[\\]]+)");
    private static final Pattern ATTR = Pattern.compile("(?is)([\\w:-]+)\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))");

    private static String attr(String tag, String name) {
        Matcher m = ATTR.matcher(tag == null ? "" : tag);
        while (m.find()) {
            if (m.group(1).equalsIgnoreCase(name)) {
                String v = m.group(3) != null ? m.group(3) : (m.group(4) != null ? m.group(4) : m.group(5));
                return Html.decode(v == null ? "" : v).trim();
            }
        }
        return null;
    }

    /**
     * 打开登录页：拿到真正要提交的 action、校验码图片地址和隐藏字段，
     * 顺手取一张校验码（同一个会话内，图片与提交必须配套）。
     */
    public static LoginForm openLogin() throws IOException {
        String start = base() + "/login.php";
        Net.Resp r = Net.get(start, true);
        LoginForm f = new LoginForm();
        f.pageUrl = r.url == null || r.url.length() == 0 ? start : r.url;
        parseLoginPage(f, r.body);
        if (f.captchaUrl.length() > 0) f.image = fetchCaptcha(f.captchaUrl);
        return f;
    }

    private static void parseLoginPage(LoginForm f, String html) {
        if (html == null) html = "";
        Matcher mc = Pattern.compile("(?i)charset\\s*=\\s*[\"']?([\\w-]+)").matcher(html);
        if (mc.find()) {
            String cs = mc.group(1).toUpperCase();
            if (cs.startsWith("GB")) f.charset = "GBK";
            else if (cs.startsWith("UTF")) f.charset = "UTF-8";
        }
        f.action = "";

        Matcher mf = FORM.matcher(html);
        String bestBody = null, bestTag = null;
        while (mf.find()) {
            String head = mf.group(1);
            String body = mf.group(2);
            String low = body.toLowerCase();
            boolean hasPwd = low.contains("type=\"password\"") || low.contains("type='password'") || low.contains("name=password");
            boolean hasCode = low.contains("checkcode") || low.contains("验证码") || low.contains("校验码");
            if (hasPwd) {
                bestTag = head;
                bestBody = body;
                if (hasCode) break;
            }
        }
        if (bestBody == null) {
            // 没有 form 标签的镜像：退化成老规矩
            f.action = base() + "/login.php";
            f.captchaUrl = base() + "/checkcode.php";
            f.hasCaptcha = html.contains("checkcode") || html.contains("验证码");
            f.hidden.put("action", "login");
            return;
        }
        String act = attr(bestTag, "action");
        f.action = act == null || act.length() == 0 ? f.pageUrl : abs(act);
        if (f.action.contains("?")) { /* 保留站点自带的查询串，例如 ?do=submit */ }

        String low = bestBody.toLowerCase();
        f.hasCaptcha = low.contains("checkcode") || low.contains("验证码") || low.contains("校验码");
        f.hasUseCookie = low.contains("usecookie");
        f.hasSubmitField = low.contains("type=\"submit\"") && low.contains("name=\"submit\"");

        Matcher mi = INPUT.matcher(bestBody);
        while (mi.find()) {
            String tag = mi.group(1);
            String name = attr(tag, "name");
            if (name == null || name.length() == 0) continue;
            String type = attr(tag, "type");
            String value = attr(tag, "value");
            if (type != null && type.equalsIgnoreCase("hidden")) {
                f.hidden.put(name, value == null ? "" : value);
            }
        }
        if (!f.hidden.containsKey("action")) f.hidden.put("action", "login");

        Matcher mg = Pattern.compile("(?is)<img\\b[^>]*>").matcher(bestBody);
        while (mg.find()) {
            String tag = mg.group(0);
            String src = attr(tag, "src");
            if (src == null || src.length() == 0) continue;
            String lowSrc = src.toLowerCase();
            if (lowSrc.contains("checkcode") || lowSrc.contains("captcha") || lowSrc.contains("verify") || lowSrc.contains("code")) {
                f.captchaUrl = abs(src);
                break;
            }
        }
        if (f.captchaUrl == null || f.captchaUrl.length() == 0) {
            f.captchaUrl = f.hasCaptcha ? base() + "/checkcode.php" : "";
        }
        if (!f.hasCaptcha) f.captchaUrl = "";

        Matcher ms = SELECT.matcher(bestBody);
        while (ms.find()) {
            if (ms.group(1).equalsIgnoreCase("usecookie")) f.hasUseCookie = true;
        }
    }

    /** 校验码必须每次带随机参数——否则 CDN/代理会把上一张旧图发回来，图和会话对不上，永远「校验码错误」。 */
    private static String withRand(String url) {
        String u = url;
        String sep = u.contains("?") ? "&" : "?";
        return u + sep + "rand=" + System.currentTimeMillis() + (int) (Math.random() * 1000);
    }

    private static byte[] fetchCaptcha(String url) throws IOException {
        String[] tries = { withRand(url), url, withRand(base() + "/checkcode.php"), base() + "/checkcode.php" };
        IOException last = null;
        for (int i = 0; i < tries.length; i++) {
            try {
                byte[] d = Net.raw(tries[i], true);
                if (isImage(d)) return d;
            } catch (IOException e) {
                last = e;
            }
        }
        if (last != null) throw last;
        return null;
    }

    /** 换一张校验码（同一个会话，只是让站点重新生成一张）。 */
    public static byte[] reloadCaptcha(LoginForm f) throws IOException {
        if (f == null) return null;
        String url = f.captchaUrl != null && f.captchaUrl.length() > 0 ? f.captchaUrl : base() + "/checkcode.php";
        f.image = fetchCaptcha(url);
        return f.image;
    }

    private static boolean isImage(byte[] d) {
        if (d == null || d.length < 100) return false;
        if ((d[0] & 0xFF) == 0x89 && d[1] == 'P') return true;
        if ((d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8) return true;
        if (d[0] == 'G' && d[1] == 'I' && d[2] == 'F') return true;
        if (d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F') return true;
        if (d[0] == 'B' && d[1] == 'M') return true;
        return false;
    }

    /**
     * 提交登录。表单字段按站点页面上的真实定义来拼：隐藏字段 + 账号 + 密码 + 校验码，
     * 编码用页面自己的字符集，避免 GBK 站点把中文账号当成乱码。
     */
    public static LoginResult submit(LoginForm f, String user, String pass, String code) throws IOException {
        if (f == null) f = openLogin();
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : f.hidden.entrySet()) {
            if (sb.length() > 0) sb.append('&');
            sb.append(Net.enc(e.getKey(), f.charset)).append('=').append(Net.enc(e.getValue(), f.charset));
        }
        append(sb, "username", user, f.charset);
        append(sb, "password", pass, f.charset);
        String cc = code == null ? "" : code.trim().replace(" ", "");
        if (f.hasCaptcha || cc.length() > 0) append(sb, "checkcode", cc, f.charset);
        if (f.hasUseCookie) append(sb, "usecookie", "315360000", f.charset);
        if (f.hasSubmitField) append(sb, "submit", "登录", f.charset);

        String url = f.action == null || f.action.length() == 0 ? base() + "/login.php" : f.action;
        Net.Resp r;
        try {
            r = Net.post(url, sb.toString(), f.charset);
        } catch (Net.ChallengeException e) {
            LoginResult lr = new LoginResult();
            lr.message = "登录前先过人机验证：点「浏览器验证」，在里面登录一次即可";
            lr.retryCaptcha = false;
            return lr;
        }
        return judge(r, user);
    }

    private static void append(StringBuilder sb, String k, String v, String charset) {
        if (sb.length() > 0) sb.append('&');
        sb.append(Net.enc(k, charset)).append('=').append(Net.enc(v, charset));
    }

    private static LoginResult judge(Net.Resp r, String user) {
        Store st = Store.get(App.ctx());
        LoginResult lr = new LoginResult();
        String body = r.body == null ? "" : r.body;
        String cookie = st.cookie() == null ? "" : st.cookie();
        boolean cookieLogin = cookie.contains("jieqiUser") || cookie.contains("jieqiUserName") || cookie.contains("uid=");
        String name = Login.nameFromCookie(cookie);

        // 1) 看 Cookie：文库登录成功后一定会下发 jieqiUserInfo
        if (cookieLogin) {
            lr.ok = true;
            lr.user = name != null && name.length() > 0 ? name : user;
            st.setUserName(lr.user);
            return lr;
        }
        // 2) 看页面：登录成功页/首页有「退出」「个人资料」，且不再停留在登录页
        boolean stillLogin = r.url != null && r.url.toLowerCase().contains("login.php");
        boolean loggedMark = body.contains("退出") || body.contains("个人资料") || body.contains("我的书架") || body.contains("用户中心");
        if (loggedMark && !stillLogin) {
            lr.ok = true;
            lr.user = name != null && name.length() > 0 ? name : user;
            st.setUserName(lr.user);
            return lr;
        }
        // 3) 失败：只按具体措辞判断原因，不再"页面上有校验码三个字就说校验码错"
        lr.message = reason(body);
        lr.retryCaptcha = lr.message.indexOf("校验码") >= 0 || lr.message.indexOf("验证码") >= 0;
        if (lr.retryCaptcha) lr.message = "校验码不对，已换了一张";
        return lr;
    }

    /** 从登录失败页里读出真正的原因。 */
    private static String reason(String body) {
        String b = body == null ? "" : body;
        if (b.length() == 0) return "站点没有返回内容，检查站点地址";
        if (has(b, "校验码", "错误") || has(b, "验证码", "错误") || has(b, "校验码", "不正确")
                || has(b, "验证码", "不正确") || has(b, "校验码", "失效") || has(b, "验证码", "失效")
                || has(b, "校验码", "过期") || has(b, "校验码", "为空") || has(b, "验证码", "为空")) {
            return "校验码错误";
        }
        if (has(b, "密码", "错误") || has(b, "密码", "不正确") || has(b, "密码", "不对")) return "密码不对";
        if (has(b, "用户名", "不存在") || has(b, "用户", "不存在")) return "这个用户名不存在";
        if (has(b, "用户名", "错误") || has(b, "账号", "错误")) return "账号或密码不对";
        if (b.contains("禁止") || b.contains("封禁") || b.contains("锁定") || b.contains("未审核")) return "账号被限制，去网页里看看提示";
        if (b.contains("关闭") || b.contains("停站") || b.contains("維護") || b.contains("维护")) {
            return "这个站点已经关站或维护中，换一个镜像地址";
        }
        if (b.contains("频繁") || b.contains("太快") || b.contains("稍后")) return "操作太频繁，过一会儿再试";
        if (b.toLowerCase().contains("cloudflare") || b.contains("人机")) return "站点要求人机验证，点「浏览器验证」";
        return "登录没成功，站点没给出原因（可能是站点改版或需要验证）";
    }

    private static boolean has(String body, String a, String b) {
        int i = body.indexOf(a);
        while (i >= 0) {
            int end = Math.min(body.length(), i + a.length() + 12);
            if (body.substring(i, end).contains(b)) return true;
            i = body.indexOf(a, i + 1);
        }
        return false;
    }

    /** 兼容旧调用：已经在登录页会话里的情况下直接提交。 */
    public static LoginResult login(String user, String pass, String code) throws IOException {
        return submit(openLogin(), user, pass, code);
    }

    /** 「测试连接」：确认站点地址能通，顺带报告登录状态。 */
    public static String probe() throws IOException {
        long t0 = System.currentTimeMillis();
        Net.Resp r = Net.get(base() + "/", true);
        long ms = System.currentTimeMillis() - t0;
        String who = isLoggedIn() ? ("已登录" + (Store.get(App.ctx()).userName().length() > 0 ? "：" + Store.get(App.ctx()).userName() : "")) : "未登录";
        return "连接正常 · " + ms + " ms · " + who;
    }

    public static boolean isLoggedIn() {
        String ck = Store.get(App.ctx()).cookie();
        return ck != null && (ck.contains("jieqiUser") || ck.contains("jieqiUserName"));
    }

    public static void logout() {
        Store.get(App.ctx()).setCookie("");
        Store.get(App.ctx()).setUserName("");
    }
}
