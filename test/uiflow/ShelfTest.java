import android.app.Activity;
import android.content.Intent;
import android.view.View;

import com.yg.lightread.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.*;

/** 看书不等于收藏：只有点「加入书架」才进书架，进度单独保存。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, packageName = "com.yg.lightread", application = App.class, manifest = Config.NONE,
        qualifiers = "w400dp-h800dp-xxhdpi")
public class ShelfTest {

    private void pump(int rounds, long ms) throws Exception {
        for (int i = 0; i < rounds; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(ms);
        }
        ShadowLooper.idleMainLooper();
    }

    private void reset(String base) {
        App app = (App) org.robolectric.RuntimeEnvironment.getApplication();
        Store st = Store.get(app);
        st.setSiteBase(base);
        st.setCookie("");
        st.setUserName("");
        // 清空书架
        java.util.List<Models.ShelfItem> list = st.shelf();
        for (Models.ShelfItem it : new java.util.ArrayList<Models.ShelfItem>(list)) st.remove(it.aid);
    }

    @Test public void readingDoesNotPutBookOnShelf() throws Exception {
        String base = System.getProperty("mock.base", "http://127.0.0.1:8805");
        reset(base);
        App app = (App) org.robolectric.RuntimeEnvironment.getApplication();

        Intent i = new Intent(app, ReaderActivity.class);
        i.putExtra("aid", 1);
        i.putExtra("title", "星海旅人");
        Activity reader = Robolectric.buildActivity(ReaderActivity.class, i).setup().get();
        pump(10, 300);

        assertEquals("看书不该自动进书架", 0, Store.get(app).shelf().size());
        System.out.println("shelf size after reading = " + Store.get(app).shelf().size());
        System.out.println("progress = " + Store.get(app).progressOf(1));
        reader.finish();
    }

    @Test public void addingToShelfFromDetailWorks() throws Exception {
        String base = System.getProperty("mock.base", "http://127.0.0.1:8805");
        reset(base);
        App app = (App) org.robolectric.RuntimeEnvironment.getApplication();

        Intent i = new Intent(app, DetailActivity.class);
        i.putExtra("aid", 1);
        i.putExtra("title", "星海旅人");
        Activity d = Robolectric.buildActivity(DetailActivity.class, i).setup().get();
        pump(8, 300);

        assertEquals("打开详情页也不该进书架", 0, Store.get(app).shelf().size());

        // 点底部「加入书架」
        android.view.View root = d.getWindow().getDecorView();
        android.view.View btn = byText(root, "加入书架");
        assertNotNull("详情页应能点到「加入书架」", btn);
        btn.performClick();
        pump(2, 100);
        assertEquals("点了才进书架", 1, Store.get(app).shelf().size());
        System.out.println("shelf after click = " + Store.get(app).shelf().get(0).title
                + " total=" + Store.get(app).shelf().get(0).total);
        d.finish();
    }

    @Test public void resumeFromLocalProgressWithoutShelf() throws Exception {
        String base = System.getProperty("mock.base", "http://127.0.0.1:8807");
        reset(base);
        App app = (App) org.robolectric.RuntimeEnvironment.getApplication();
        Store.get(app).putProgress(1, 2, 1);   // 上次读到第 3 章

        Intent i = new Intent(app, ReaderActivity.class);
        i.putExtra("aid", 1);
        i.putExtra("title", "星海旅人");
        Activity reader = Robolectric.buildActivity(ReaderActivity.class, i).setup().get();
        pump(10, 300);

        assertEquals("仍然不进书架", 0, Store.get(app).shelf().size());
        org.json.JSONObject pr = Store.get(app).progressOf(1);
        assertNotNull(pr);
        assertEquals("没加书架也要能接着上次读", 2, pr.optInt("ci", -1));
        System.out.println("resumed at chapter " + pr.optInt("ci", -1));
        reader.finish();
    }

    private android.view.View byText(android.view.View root, String text) {
        if (root instanceof android.widget.TextView) {
            android.widget.TextView t = (android.widget.TextView) root;
            if (t.getText() != null && t.getText().toString().equals(text)) return t;
        }
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                android.view.View v = byText(g.getChildAt(i), text);
                if (v != null) return v;
            }
        }
        return null;
    }
}
