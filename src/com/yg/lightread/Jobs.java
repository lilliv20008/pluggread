package com.yg.lightread;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Jobs {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    private static final Handler H = new Handler(Looper.getMainLooper());

    public interface Task<T> { T run() throws Exception; }
    public interface Done<T> { void ok(T v); }
    public interface Fail { void err(Exception e); }

    public static <T> void run(final Task<T> t, final Done<T> ok, final Fail fail) {
        POOL.execute(new Runnable() {
            public void run() {
                try {
                    final T v = t.run();
                    H.post(new Runnable() { public void run() { ok.ok(v); } });
                } catch (final Throwable e) {
                    // 兜底连 Error 一起收：后台线程抛 Error 会直接带崩进程，比异常更该被看见
                    final Exception ex = e instanceof Exception ? (Exception) e : new RuntimeException(e);
                    H.post(new Runnable() { public void run() { fail.err(ex); } });
                }
            }
        });
    }

    public static <T> void run(final Task<T> t, final Done<T> ok) {
        run(t, ok, new Fail() { public void err(Exception e) { } });
    }

    public static void main(Runnable r) { H.post(r); }
    public static void later(Runnable r, long ms) { H.postDelayed(r, ms); }
}
