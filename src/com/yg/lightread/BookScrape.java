package com.yg.lightread;

import java.util.ArrayList;
import java.util.List;

/**
 * 从站点页面里抠书目：书号、书名、作者、状态、字数、封面。
 *
 * 按「表格行」抓，不按整页链接。站点侧栏也全是 /book/N.htm，整页扫会把侧栏先抓到，
 * 六个榜单于是抓出同一批书。一行的判据是可量化的：至少两个单元格、含书目链接、
 * 自己不套表格（套表格的是整页布局壳，一行能装下全站内容）。
 * 行数不够时退回整页链接（首页、搜索结果等非常规结构）。
 *
 * JS 用 \t 分隔字段、\n 分隔行，返回的是被 JSON 包了一层的字符串。
 */
public final class BookScrape {

    private BookScrape() { }

    /** 最近一次内核抓取的诊断信息，给「我的 → 抓取诊断」看。 */
    public static String lastUrl = "";
    public static int lastRows = 0;
    public static String lastSample = "";
    /** 抓取那一刻页面自己的标题——用来确认打开的是不是榜单页，而不是登录页/首页。 */
    public static String lastTitle = "";

    public static String url(String base, String key, boolean author) {
        return base + "/modules/article/search.php?searchtype=" + (author ? "author" : "articlename")
                + "&searchkey=" + Net.enc(key, "GBK")
                + "&submit=" + Net.enc("搜索", "GBK");
    }

    public static final String JS = "(function(){\nfunction bm(h){var m=(h||'').match(/\\/book\\/(\\d+)\\.htm/);return m?m[1]:0;}\nfunction rowOf(tr,minTd){\nif(tr.getElementsByTagName('table').length)return null;\nvar tds=tr.getElementsByTagName('td');\nif(tds.length<minTd)return null;\nvar as=tr.getElementsByTagName('a');var a=null;\nfor(var i=0;i<as.length;i++){if(bm(as[i].getAttribute('href')||'')){a=as[i];break;}}\nif(!a)return null;\nvar id=bm(a.getAttribute('href'));\nvar t=(a.textContent||'').replace(/\\s+/g,' ').trim();\nif(!t){var im0=a.getElementsByTagName('img')[0];if(im0)t=(im0.getAttribute('alt')||im0.getAttribute('title')||'').trim();}\nif(!t)return null;\nvar all=(tr.textContent||'').replace(/\\s+/g,' ');\nvar au='';\nfor(var k=0;k<tds.length;k++){var cx=(tds[k].textContent||'').replace(/\\s+/g,'');\nif(cx.indexOf('作者')>=0){var v=cx.replace(/^.*?作者[：:]?/,'');au=v.replace(/(连载中|已完结|已完成|字数|分类|状态|更新).*$/,'');break;}}\nvar st='';\nfor(var k2=0;k2<tds.length;k2++){var tx=(tds[k2].textContent||'').replace(/\\s+/g,'').trim();\nif(/^(连载中|已完结|已完成|连载|完结)$/.test(tx)){st=tx;break;}}\nif(!st){var sm=all.match(/(连载中|已完结|已完成)/);if(sm)st=sm[1];}\nvar ch='';var cm=all.match(/([0-9][0-9.,]*)\\s*万?\\s*字/);if(cm)ch=cm[0].replace(/\\s+/g,'');\nvar im=tr.getElementsByTagName('img')[0];\nvar src=im?(im.getAttribute('src')||im.getAttribute('data-src')||''):'';\nif(src&&src.indexOf('http')!==0){try{src=new URL(src,location.href).href;}catch(e2){src='';}}\nreturn {id:id,t:t,a:au,s:st,ch:ch,c:src};\n}\nfunction take(minTd,seen,order){\nvar trs=document.getElementsByTagName('tr');\nfor(var i=0;i<trs.length;i++){\nvar r=rowOf(trs[i],minTd);if(!r)continue;\nif(seen[r.id]){var o=seen[r.id];\nif(!o.t&&r.t)o.t=r.t;if(!o.a&&r.a)o.a=r.a;if(!o.s&&r.s)o.s=r.s;\nif(!o.ch&&r.ch)o.ch=r.ch;if(!o.c&&r.c)o.c=r.c;continue;}\nseen[r.id]={t:r.t,a:r.a,s:r.s,ch:r.ch,c:r.c};order.push(r.id);\n}\n}\nvar seen={};var order=[];\ntake(2,seen,order);\nif(order.length<3){var as2=document.getElementsByTagName('a');\nfor(var i2=0;i2<as2.length;i2++){var id2=bm(as2[i2].getAttribute('href')||'');if(!id2||seen[id2])continue;\nvar t2=(as2[i2].textContent||'').replace(/\\s+/g,' ').trim();if(!t2)continue;\nseen[id2]={t:t2,a:'',s:'',ch:'',c:''};order.push(id2);}}\nvar out=[];\nfor(var i3=0;i3<order.length;i3++){var v=seen[order[i3]];\nout.push(order[i3]+'\\t'+v.t+'\\t'+v.a+'\\t'+v.s+'\\t'+v.ch+'\\t'+v.c);}\nreturn out.join('\\n');})()";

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
                b.chars = f.length > 4 ? f[4].trim() : "";
                b.cover = f.length > 5 ? f[5].trim() : "";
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
