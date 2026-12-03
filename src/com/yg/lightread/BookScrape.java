package com.yg.lightread;

import java.util.ArrayList;
import java.util.List;

/**
 * 从站点搜索页里抠书目：书号、书名、作者、连载状态。
 * JS 用 \t 分隔字段、\n 分隔行，返回的是被 JSON 包了一层的字符串。
 */
public final class BookScrape {

    private BookScrape() { }

    public static String url(String base, String key, boolean author) {
        return base + "/modules/article/search.php?searchtype=" + (author ? "author" : "articlename")
                + "&searchkey=" + Net.enc(key, "GBK")
                + "&submit=" + Net.enc("搜索", "GBK");
    }

    /** 扫全页的书目链接；单元格里的「作者 ：X 状态：Y」一起带走。 */
    public static final String JS =
            "(function(){var seen={};var as=document.querySelectorAll('a[href]');" +
            "for(var i=0;i<as.length;i++){var h=as[i].getAttribute('href')||'';" +
            "var m=h.match(/\\/book\\/(\\d+)\\.htm/);if(!m)continue;var id=m[1];" +
            "var t=(as[i].textContent||'').replace(/\\s+/g,' ').trim();" +
            "if(!t){var im=as[i].querySelector('img');if(im){t=(im.getAttribute('alt')||im.getAttribute('title')||'').trim();}}" +
            "var cell=(as[i].closest?as[i].closest('td'):null)||as[i].parentNode;" +
            "var extra=cell?(cell.textContent||'').replace(/\\s+/g,' ').trim():'';" +
            "if(extra.length>140)extra=extra.substring(0,140);" +
            "var im2=as[i].querySelector('img')||(cell?cell.querySelector('img'):null);" +
            "var src=im2?(im2.getAttribute('src')||im2.getAttribute('data-src')||im2.getAttribute('data-original')||''):'';" +
            "if(src.length>0&&src.indexOf('http')!==0){try{src=new URL(src,location.href).href;}catch(e2){src='';}}" +
            "var am=extra.match(/作者\\s*[：:]\\s*([^\\s]+)/);var au=am?am[1]:'';" +
            "var sm=extra.match(/状态\\s*[：:]\\s*([^\\s]+)/);var st=sm?sm[1]:'';" +
            "if(seen[id]){if(!seen[id].t&&t)seen[id].t=t;if(!seen[id].a&&au)seen[id].a=au;if(!seen[id].s&&st)seen[id].s=st;if(!seen[id].c&&src)seen[id].c=src;continue;}" +
            "seen[id]={t:t,a:au,s:st,c:src};}" +
            "var r=[];for(var k in seen){r.push(k+'\\t'+seen[k].t+'\\t'+seen[k].a+'\\t'+seen[k].s+'\\t'+seen[k].c);}" +
            "return r.join('\\n');})()";

    public static List<Models.Book> parse(String json) {
        List<Models.Book> out = new ArrayList<Models.Book>();
        if (json == null) return out;
        String s = json.trim();
        if (s.length() >= 2 && s.charAt(0) == '"') s = unescape(s.substring(1, s.length() - 1));
        String[] lines = s.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String ln = lines[i];
            if (ln.length() == 0) continue;
            String[] f = ln.split("\t", -1);
            try {
                int aid = Integer.parseInt(f[0].trim());
                if (aid <= 0) continue;
                Models.Book b = new Models.Book();
                b.aid = aid;
                b.title = f.length > 1 && f[1].trim().length() > 0 ? f[1].trim() : ("书号 " + aid);
                b.author = f.length > 2 ? f[2].trim() : "";
                b.status = f.length > 3 ? f[3].trim() : "";
                b.cover = f.length > 4 ? f[4].trim() : "";
                out.add(b);
            } catch (Exception ignored) { }
        }
        return out;
    }

    /** evaluateJavascript 回来的是 JSON 字符串，这里把转义还原。 */
    public static String unescape(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                if (n == 'n') sb.append('\n');
                else if (n == 't') sb.append('\t');
                else if (n == 'r') sb.append('\r');
                else if (n == '"') sb.append('"');
                else if (n == '/') sb.append('/');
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
