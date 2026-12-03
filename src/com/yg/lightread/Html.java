package com.yg.lightread;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Html {

    private static final Pattern SCRIPT = Pattern.compile("(?is)<(script|style|noscript)[^>]*>.*?</\\1>");
    private static final Pattern COMMENT = Pattern.compile("(?s)<!--.*?-->");
    private static final Pattern DIVTAG = Pattern.compile("(?i)<div\\b|</div\\s*>");

    public static String clean(String s) {
        if (s == null) return "";
        String t = SCRIPT.matcher(s).replaceAll(" ");
        t = COMMENT.matcher(t).replaceAll("");
        return t;
    }

    public static String decode(String s) {
        if (s == null) return "";
        String t = s;
        t = t.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
             .replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
             .replace("&middot;", "·").replace("&hellip;", "…").replace("&mdash;", "—")
             .replace("&ldquo;", "“").replace("&rdquo;", "”").replace("&lsquo;", "‘")
             .replace("&rsquo;", "’").replace("&times;", "×").replace("&copy;", "©");
        StringBuilder sb = new StringBuilder(t.length());
        int i = 0;
        while (i < t.length()) {
            char c = t.charAt(i);
            if (c == '&' && i + 3 < t.length() && t.charAt(i + 1) == '#') {
                int end = t.indexOf(';', i);
                if (end > i + 2 && end - i < 10) {
                    String num = t.substring(i + 2, end);
                    try {
                        int cp;
                        if (num.startsWith("x") || num.startsWith("X")) cp = Integer.parseInt(num.substring(1), 16);
                        else cp = Integer.parseInt(num);
                        sb.appendCodePoint(cp);
                        i = end + 1;
                        continue;
                    } catch (Exception ignored) { }
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    public static String strip(String html) {
        if (html == null) return "";
        String h = clean(html);
        h = h.replaceAll("(?i)<br\\s*/?>", "\n");
        h = h.replaceAll("(?i)</p\\s*>", "\n\n");
        h = h.replaceAll("(?i)</div\\s*>", "\n");
        h = h.replaceAll("(?i)</tr\\s*>", "\n");
        h = h.replaceAll("(?i)</td\\s*>", " ");
        h = h.replaceAll("(?s)<[^>]*>", "");
        h = decode(h);
        h = h.replace('\u00a0', ' ').replace('\u3000', ' ');
        h = h.replace("\r", "");
        return h;
    }

    public static String text(String html) {
        String t = strip(html);
        String[] lines = t.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        int blanks = 0;
        for (int i = 0; i < lines.length; i++) {
            String ln = lines[i].trim();
            ln = ln.replaceAll("[ \t]+", " ");
            if (ln.length() == 0) {
                blanks++;
                if (blanks > 1) continue;
                sb.append("\n");
                continue;
            }
            blanks = 0;
            sb.append(ln).append("\n");
        }
        return sb.toString().trim();
    }

    public static String div(String html, String id) {
        if (html == null) return null;
        int idx = html.indexOf("id=\"" + id + "\"");
        if (idx < 0) idx = html.indexOf("id='" + id + "'");
        if (idx < 0) return null;
        int start = html.lastIndexOf("<div", idx);
        if (start < 0) start = html.lastIndexOf("<DIV", idx);
        if (start < 0) return null;
        Matcher m = DIVTAG.matcher(html);
        m.region(start, html.length());
        int depth = 0;
        while (m.find()) {
            String g = m.group();
            if (g.startsWith("</")) {
                depth--;
                if (depth == 0) return html.substring(start, m.end());
            } else {
                depth++;
            }
        }
        return html.substring(start);
    }

    public static List<String> all(String re, String src, int group) {
        List<String> out = new ArrayList<String>();
        if (src == null) return out;
        Matcher m = Pattern.compile(re, Pattern.DOTALL | Pattern.CASE_INSENSITIVE).matcher(src);
        while (m.find()) out.add(m.group(group));
        return out;
    }

    public static String first(String re, String src, int group) {
        if (src == null) return null;
        Matcher m = Pattern.compile(re, Pattern.DOTALL | Pattern.CASE_INSENSITIVE).matcher(src);
        if (m.find()) return m.group(group);
        return null;
    }
}
