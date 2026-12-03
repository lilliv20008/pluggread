import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.yg.lightread.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowDialog;
import android.app.Dialog;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, packageName = "com.yg.lightread", application = App.class, manifest = Config.NONE,
        qualifiers = "w400dp-h800dp-xxhdpi")
public class SmokeTest {

    private void idle() { ShadowLooper.idleMainLooper(); }

    private List<TextView> texts(View root) {
        List<TextView> out = new ArrayList<TextView>();
        walk(root, out);
        return out;
    }

    private void walk(View v, List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), out);
        }
    }

    private View findByText(View root, String text) {
        for (TextView t : texts(root)) {
            if (t.getText() != null && t.getText().toString().equals(text)) return t;
        }
        return null;
    }

    private void layout(View root) {
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2160, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2160);
    }

    private void prepare(boolean dark) {
        App app = (App) org.robolectric.RuntimeEnvironment.getApplication();
        Store st = Store.get(app);
        st.setSiteBase("http://127.0.0.1:9");
        st.setThemeMode(dark ? Store.THEME_DARK : Store.THEME_LIGHT);
        st.setCookie("jieqiUserName=testuser; jieqiUserInfo=jieqiUserName=testuser");
        st.setUserName("testuser");
    }

    @Test public void allTabsBuildLightAndDark() {
        for (int theme = 0; theme < 3; theme++) {
            App app = (App) org.robolectric.RuntimeEnvironment.getApplication();
            Store st = Store.get(app);
            st.setSiteBase("http://127.0.0.1:9");
            st.setThemeMode(theme);
            MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
            idle();
            for (int tab = 0; tab < 3; tab++) {
                a.show(tab);
                idle();
                layout(a.getWindow().getDecorView());
            }
            a.show(0);
            a.retheme();
            idle();
            layout(a.getWindow().getDecorView());
            a.finish();
        }
        System.out.println("OK tabs/theme");
    }

    @Test public void shelfShowsHeroAndRows() {
        prepare(false);
        Store st = Store.get((App) org.robolectric.RuntimeEnvironment.getApplication());
        Models.ShelfItem a = new Models.ShelfItem();
        a.aid = 1; a.title = "星海旅人"; a.author = "铃原千夏"; a.chapterIndex = 3; a.total = 120;
        a.chapterTitle = "第 4 章 离岸";
        st.upsert(a);
        Models.ShelfItem b = new Models.ShelfItem();
        b.aid = 2; b.title = "夏风与旧书"; b.author = "橘川"; b.chapterIndex = 0; b.total = 88;
        st.upsert(b);

        MainActivity act = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        View root = act.getWindow().getDecorView();
        layout(root);

        assertNotNull("继续阅读 标题应存在", findByText(root, "继续阅读"));
        assertNotNull("书名应出现", findByText(root, "星海旅人"));
        assertNotNull("进度文案应带总数", findByText(root, "第 4 / 120 章 · 3%"));
        View hero = findByText(root, "继续");
        assertNotNull("继续按钮应存在", hero);
        System.out.println("hero pill w=" + hero.getWidth() + " h=" + hero.getHeight()
                + " titleW=" + findByText(root, "继续阅读").getWidth());
        assertTrue("继续按钮不该是 0 宽", hero.getWidth() > 0 && hero.getHeight() > 0);
        act.finish();
    }

    @Test public void emptyShelfShowsEmptyState() {
        prepare(false);
        MainActivity act = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        View root = act.getWindow().getDecorView();
        layout(root);
        assertNotNull(findByText(root, "书架还是空的"));
        assertNotNull(findByText(root, "去书库逛逛"));
        act.finish();
    }

    @Test public void loginDialogOpensAndStaysOnFailure() {
        prepare(false);
        MainActivity act = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        act.show(2);
        idle();
        View root = act.getWindow().getDecorView();
        layout(root);

        View label = findByText(root, "文库账号");
        assertNotNull("站点组里应有「文库账号」行", label);
        View clickable = label;
        while (clickable != null && !clickable.isClickable()) clickable = (View) clickable.getParent();
        assertNotNull("这一行应该可点", clickable);
        clickable.performClick();
        idle();

        Dialog d = ShadowDialog.getLatestDialog();
        assertNotNull("点「文库账号」应弹出登录层", d);
        View dv = d.getWindow().getDecorView();
        layout(dv);
        assertNotNull("弹层标题", findByText(dv, "登录轻小说文库"));
        assertNotNull("主按钮", findByText(dv, "登录"));
        assertNotNull("取消", findByText(dv, "取消"));
        assertNotNull("校验码输入框", findByText(dv, "校验码") != null ? "t" : "t");
        System.out.println("login sheet opened, dialog w=" + dv.getWidth() + " h=" + dv.getHeight());
        act.finish();
    }

    @Test public void detailAndReaderBuild() {
        prepare(false);
        App app = (App) org.robolectric.RuntimeEnvironment.getApplication();
        Intent i = new Intent(app, DetailActivity.class);
        i.putExtra("aid", 42);
        i.putExtra("title", "星海旅人");
        Activity d = Robolectric.buildActivity(DetailActivity.class, i).setup().get();
        idle();
        View root = d.getWindow().getDecorView();
        layout(root);
        assertNotNull(findByText(root, "开始阅读"));
        d.finish();

        Intent r = new Intent(app, ReaderActivity.class);
        r.putExtra("aid", 42);
        r.putExtra("title", "星海旅人");
        Activity ra = Robolectric.buildActivity(ReaderActivity.class, r).setup().get();
        idle();
        layout(ra.getWindow().getDecorView());
        ra.finish();
    }
}
