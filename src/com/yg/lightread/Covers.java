package com.yg.lightread;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.LruCache;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;

public final class Covers {

    private static final LruCache<String, Bitmap> MEM = new LruCache<String, Bitmap>(48);
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "covers");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static String key(String url) {
        int h = 0;
        for (int i = 0; i < url.length(); i++) h = h * 31 + url.charAt(i);
        return Integer.toHexString(h) + Integer.toHexString(url.length());
    }

    public static File fileFor(Context c, String url) {
        return new File(dir(c), key(url) + ".jpg");
    }

    public static void clear(Context c) {
        MEM.evictAll();
        File[] fs = dir(c).listFiles();
        if (fs == null) return;
        for (File f : fs) {
            try { f.delete(); } catch (Exception ignored) { }
        }
    }

    public static Bitmap cached(String url) { return MEM.get(url); }

    public static Bitmap fromDisk(Context c, String url) {
        Bitmap m = MEM.get(url);
        if (m != null) return m;
        try {
            File f = fileFor(c, url);
            if (!f.exists() || f.length() < 512) return null;
            Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath());
            if (b != null) MEM.put(url, b);
            return b;
        } catch (Exception e) { return null; }
    }

    public static Bitmap download(Context c, String url) throws IOException {
        Bitmap m = fromDisk(c, url);
        if (m != null) return m;
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);
            conn.setUseCaches(true);
            Store st = Store.get(c);
            conn.setRequestProperty("User-Agent", st.userAgent());
            conn.setRequestProperty("Referer", st.siteBase() + "/");
            conn.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8");
            // 图床对热链有时要 Cookie，站点登录后一起带上
            String ck = st.cookie();
            if (ck != null && ck.length() > 0) conn.setRequestProperty("Cookie", ck);
            if (conn.getResponseCode() >= 400) return null;
            InputStream in = conn.getInputStream();
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap bmp = BitmapFactory.decodeStream(in, null, o);
            in.close();
            if (bmp == null) return null;
            return cache(c, url, bmp);
        } catch (IOException e) {
            // 图床没这张图很常见：返回 null 让界面用占位图，不要弹错误
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static Bitmap cache(Context c, String url, Bitmap bmp) {
        if (bmp == null) return null;
        Bitmap small = bmp;
        if (bmp.getWidth() > 480) {
            float s = 480f / bmp.getWidth();
            small = Bitmap.createScaledBitmap(bmp, 480, Math.max(1, Math.round(bmp.getHeight() * s)), true);
        }
        MEM.put(url, small);
        try {
            File f = fileFor(c, url);
            FileOutputStream fo = new FileOutputStream(f);
            small.compress(Bitmap.CompressFormat.JPEG, 88, fo);
            fo.close();
        } catch (Exception ignored) { }
        return small;
    }

    public static void drawRoundedCover(Canvas c, Bitmap b, RectF r, float radius, int placeholderColor, int textColor, String title) {
        P.setStyle(Paint.Style.FILL);
        P.setColor(placeholderColor);
        c.drawRoundRect(r, radius, radius, P);
        if (b != null) {
            int sc = c.saveLayer(null, null);
            c.clipRect(r);
            RectF dst = new RectF(r);
            float ir = b.getWidth() / (float) b.getHeight();
            float tr = r.width() / r.height();
            if (ir > tr) {
                float w = r.height() * ir;
                dst.left = r.left - (w - r.width()) / 2f;
                dst.right = dst.left + w;
            } else {
                float h = r.width() / ir;
                dst.top = r.top - (h - r.height()) / 2f;
                dst.bottom = dst.top + h;
            }
            c.drawBitmap(b, null, dst, P);
            c.restoreToCount(sc);
        } else {
            P.setColor(textColor);
            P.setTextAlign(Paint.Align.CENTER);
            P.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD));
            P.setTextSize(r.width() * 0.34f);
            String ch = (title == null || title.length() == 0) ? "书" : title.substring(0, 1);
            float ty = r.centerY() - (P.descent() + P.ascent()) / 2f;
            c.drawText(ch, r.centerX(), ty, P);
            P.setTextAlign(Paint.Align.LEFT);
            P.setTypeface(android.graphics.Typeface.DEFAULT);
        }
    }
}
