package com.yg.lightread;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class Models {

    public static class Book {
        public int aid;
        public String title = "";
        public String author = "";
        public String cover = "";
        public String status = "";
        public String intro = "";
        public String update = "";
        public String chars = "";
    }

    public static class Chapter {
        public String title = "";
        public String url = "";
        public boolean volume = false;
        public Chapter(String t, String u, boolean v) { title = t; url = u; volume = v; }
    }

    public static class BookDetail {
        public Book book = new Book();
        public List<Chapter> chapters = new ArrayList<Chapter>();
    }

    public static class Cat {
        public int id;
        public String name = "";
        public Cat(int i, String n) { id = i; name = n; }
    }

    public static class ShelfItem {
        public int aid;
        public String title = "";
        public String author = "";
        public String cover = "";
        public String coverFile = "";
        public String chapterTitle = "";
        public int chapterIndex = 0;
        public int page = 0;
        public int total = 0;   // 全书章节数，用来算阅读进度（0 表示未知）
        public long ts = 0;

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("aid", aid);
                o.put("title", title);
                o.put("author", author);
                o.put("cover", cover);
                o.put("coverFile", coverFile);
                o.put("chapterTitle", chapterTitle);
                o.put("chapterIndex", chapterIndex);
                o.put("page", page);
                o.put("total", total);
                o.put("ts", ts);
            } catch (Exception ignored) { }
            return o;
        }

        public static ShelfItem from(JSONObject o) {
            ShelfItem s = new ShelfItem();
            s.aid = o.optInt("aid");
            s.title = o.optString("title");
            s.author = o.optString("author");
            s.cover = o.optString("cover");
            s.coverFile = o.optString("coverFile");
            s.chapterTitle = o.optString("chapterTitle");
            s.chapterIndex = o.optInt("chapterIndex");
            s.page = o.optInt("page");
            s.total = o.optInt("total");
            s.ts = o.optLong("ts");
            return s;
        }

        public static List<ShelfItem> list(String json) {
            List<ShelfItem> out = new ArrayList<ShelfItem>();
            try {
                JSONArray a = new JSONArray(json == null ? "[]" : json);
                for (int i = 0; i < a.length(); i++) out.add(from(a.getJSONObject(i)));
            } catch (Exception ignored) { }
            return out;
        }
    }
}
