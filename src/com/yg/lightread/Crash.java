package com.yg.lightread;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 崩溃落盘：把未捕获异常的完整堆栈写进应用私有目录，下次启动时可以在「我的 → 崩溃日志」里看。
 * 只在调试与自测阶段提供，正式包同样保留（不联网、不上报，仅本地文件）。
 */
public final class Crash {

    private static final String TAG = "LRCRASH";
    private static final String FILE = "last_crash.txt";

    private Crash() { }

    public static void install() {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    Log.e(TAG, "uncaught in " + t.getName(), e);
                    save(App.ctx(), e);
                } catch (Throwable ignored) { }
                if (prev != null) prev.uncaughtException(t, e);
            }
        });
    }

    private static File file(Context c) {
        File dir = null;
        try { dir = c.getExternalFilesDir(null); } catch (Throwable ignored) { }
        if (dir == null) dir = c.getFilesDir();
        return new File(dir, FILE);
    }

    public static void save(Context c, Throwable e) {
        StringWriter sw = new StringWriter();
        sw.write(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(new Date()));
        sw.write("  " + ver(c) + "\n\n");
        e.printStackTrace(new PrintWriter(sw));
        try {
            FileOutputStream fo = new FileOutputStream(file(c), false);
            fo.write(sw.toString().getBytes("UTF-8"));
            fo.close();
        } catch (Throwable ignored) { }
    }

    private static String ver(Context c) {
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return "v" + pi.versionName + " (" + pi.versionCode + ")";
        } catch (Throwable t) {
            return "v?";
        }
    }

    public static String last(Context c) {
        try {
            File f = file(c);
            if (!f.exists()) return null;
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = in.read(buf);
            in.close();
            if (n <= 0) return null;
            return new String(buf, 0, n, "UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    public static String path(Context c) {
        return file(c).getAbsolutePath();
    }

    public static void clear(Context c) {
        try { file(c).delete(); } catch (Throwable ignored) { }
    }
}
