package com.yg.lightread;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * 三个 Tab 的容器。
 * 切换时不再 remove/add 视图（那会触发整棵树重新布局，画面闪一下），
 * 而是三个页面常驻、只切可见性，再做一段轻微的位移+淡入。
 */
public class MainActivity extends Activity {

    private Ui.Pal p;
    private FrameLayout content;
    private TabBar tabs;
    private final View[] views = new View[3];
    private int current = -1;
    private LinearLayout root;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = Ui.pal(this);
        Ui.applySystemBars(this, p.dark);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(p.bg);
        content = new FrameLayout(this);
        content.setBackgroundColor(p.bg);
        root.addView(content, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        tabs = new TabBar(this);
        tabs.setColors(p.accent, p.sub, p.sep, p.bar);
        tabs.setup(new String[] { "书架", "书库", "我的" }, new int[] { Icons.BOOK, Icons.COMPASS, Icons.PERSON }, 0,
                new TabBar.OnTab() {
                    public void onTab(int index) { show(index); }
                });
        root.addView(tabs, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        setContentView(root);
        show(0);
    }

    private View make(int index) {
        if (index == 0) return new LibraryTab(this, p);
        if (index == 1) return new StoreTab(this, p);
        return new MeTab(this, p);
    }

    /** 创建（如果需要）并挂到容器上，保持常驻。 */
    private View ensure(int index) {
        if (views[index] == null) {
            views[index] = make(index);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
            content.addView(views[index], lp);
            views[index].setVisibility(index == current ? View.VISIBLE : View.INVISIBLE);
        }
        return views[index];
    }

    public void show(int index) {
        int prev = current;
        current = index;
        View v = ensure(index);
        for (int i = 0; i < 3; i++) {
            if (views[i] != null && i != index) views[i].setVisibility(View.INVISIBLE);
        }
        v.setVisibility(View.VISIBLE);
        if (prev != index && prev >= 0) {
            float dx = Ui.dp(this, 14) * (index > prev ? 1 : -1);
            v.setTranslationX(dx);
            v.setAlpha(0.72f);
            v.animate().translationX(0f).alpha(1f).setDuration(170).start();
        } else {
            v.setTranslationX(0f);
            v.setAlpha(1f);
        }
        tabs.select(index);
        if (v instanceof LibraryTab) ((LibraryTab) v).refresh();
        if (v instanceof MeTab) { ((MeTab) v).refreshAccount(); ((MeTab) v).refreshDiagnostics(); }
        if (v instanceof StoreTab) ((StoreTab) v).onShown();
    }

    /** 主题/强调色变了：先在原位建好新页面盖住旧的，再移除旧的，避免中间空一帧。 */
    public void retheme() {
        runOnUiThread(new Runnable() {
            public void run() {
                p = Ui.pal(MainActivity.this);
                Ui.applySystemBars(MainActivity.this, p.dark);
                root.setBackgroundColor(p.bg);
                content.setBackgroundColor(p.bg);
                tabs.setColors(p.accent, p.sub, p.sep, p.bar);

                View old = views[current];
                View fresh = make(current);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
                content.addView(fresh, lp);
                views[current] = fresh;
                for (int i = 0; i < 3; i++) {
                    if (i != current && views[i] != null) {
                        content.removeView(views[i]);
                        views[i] = null;
                    }
                }
                if (old != null) content.removeView(old);
                tabs.select(current);
                if (fresh instanceof LibraryTab) ((LibraryTab) fresh).refresh();
            }
        });
    }

    private long seenCookie = 0;

    /** 「浏览器验证」返回后重建当前页，拿新的 Cookie 重新拉数据。 */
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 9001) {
            View old = views[current];
            views[current] = null;
            ensure(current).setVisibility(View.VISIBLE);
            if (old != null) content.removeView(old);
            if (views[current] instanceof LibraryTab) ((LibraryTab) views[current]).refresh();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (current == 0 && views[0] instanceof LibraryTab) ((LibraryTab) views[0]).refresh();
        long s = Store.cookieStamp;
        if (seenCookie == 0) { seenCookie = s; return; }
        if (s != seenCookie) {
            seenCookie = s;
            View old = views[current];
            views[current] = null;
            ensure(current).setVisibility(View.VISIBLE);
            if (old != null) content.removeView(old);
        }
    }

    public Ui.Pal pal() { return p; }
}
