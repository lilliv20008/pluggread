package com.yg.lightread;

import java.util.ArrayList;
import java.util.List;

/** JVM 测试用最小 Models（与 Android 版字段一致）。 */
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
}
