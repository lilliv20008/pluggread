import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import com.yg.lightread.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** 界面级登录回归：点开登录弹层、填账号密码校验码、点登录，直到成功。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, packageName = "com.yg.lightread", application = App.class, manifest = Config.NONE,
        qualifiers = "w400dp-h800dp-xxhdpi")
public class LoginUiTest {

    private void pump(int rounds, long ms) throws Exception {
        for (int i = 0; i < rounds; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(ms);
        }
        ShadowLooper.idleMainLooper();
    }

    private <T> List<T> find(View v, Class<T> type, List<T> out) {
        if (type.isInstance(v)) out.add(type.cast(v));
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) find(g.getChildAt(i), type, out);
        }
        return out;
    }

    private View byText(View root, String text) {
        for (TextView t : find(root, TextView.class, new ArrayList<TextView>())) {
            if (t.getText() != null && t.getText().toString().equals(text)) return t;
        }
        return null;
    }

    private String readCode() throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream("code.txt"), "UTF-8"));
        String c = r.readLine().trim();
        r.close();
        return c;
    }

    @Test public void wrongCodeKeepsSheetAndRetries() throws Exception {
        String base = System.getProperty("mock.base", "http://127.0.0.1:8805");
        App app = (App) org.robolectric.RuntimeEnvironment.getApplication();
        Store st = Store.get(app);
        st.setSiteBase(base);
        st.setCookie("");
        st.setUserName("");

        MainActivity act = Robolectric.buildActivity(MainActivity.class).setup().get();
        pump(2, 100);
        act.show(2);
        pump(2, 100);
        View root = act.getWindow().getDecorView();
        View label = byText(root, "文库账号");
        View clickable = label;
        while (clickable != null && !clickable.isClickable()) clickable = (View) clickable.getParent();
        clickable.performClick();
        pump(6, 300);

        Dialog d = ShadowDialog.getLatestDialog();
        assertNotNull(d);
        View dv = d.getWindow().getDecorView();
        List<EditText> edits = find(dv, EditText.class, new ArrayList<EditText>());
        edits.get(0).setText("testuser");
        edits.get(1).setText("testpass");
        edits.get(2).setText("zzzz");   // 故意输错

        byText(dv, "登录").performClick();
        pump(10, 300);

        assertTrue("失败后弹层不能自动关掉", d.isShowing());
        boolean hasErr = false;
        for (TextView t : find(dv, TextView.class, new ArrayList<TextView>())) {
            CharSequence cs = t.getText();
            if (cs != null && cs.toString().contains("校验码")) { hasErr = true; System.out.println("错误提示=" + cs); }
        }
        assertTrue("弹层里应显示校验码相关提示", hasErr);

        // 弹层已经自动换了新图：按新码重试
        String code = readCode();
        System.out.println("换图后的码=" + code);
        assertEquals("校验码输入应被清空后重填", 3, find(dv, EditText.class, new ArrayList<EditText>()).size());
        edits.get(2).setText(code);
        byText(dv, "登录").performClick();
        pump(12, 300);
        System.out.println("cookie=" + Store.get(app).cookie());
        assertTrue(Store.get(app).cookie().contains("jieqiUserInfo"));
        act.finish();
    }

    @Test public void loginThroughUi() throws Exception {
        String base = System.getProperty("mock.base", "http://127.0.0.1:8805");
        App app = (App) org.robolectric.RuntimeEnvironment.getApplication();
        Store st = Store.get(app);
        st.setSiteBase(base);
        st.setThemeMode(Store.THEME_LIGHT);
        st.setCookie("");
        st.setUserName("");

        MainActivity act = Robolectric.buildActivity(MainActivity.class).setup().get();
        pump(2, 100);
        act.show(2);
        pump(2, 100);

        View root = act.getWindow().getDecorView();
        View label = byText(root, "文库账号");
        assertNotNull(label);
        View clickable = label;
        while (clickable != null && !clickable.isClickable()) clickable = (View) clickable.getParent();
        clickable.performClick();
        pump(6, 300);

        Dialog d = ShadowDialog.getLatestDialog();
        assertNotNull(d);
        View dv = d.getWindow().getDecorView();
        List<EditText> edits = find(dv, EditText.class, new ArrayList<EditText>());
        System.out.println("dialog EditText count=" + edits.size());
        assertEquals("用户名/密码/校验码 三个输入框", 3, edits.size());

        String code = readCode();
        System.out.println("校验码图片上的码=" + code);
        edits.get(0).setText("testuser");
        edits.get(1).setText("testpass");
        edits.get(2).setText(code);

        View ok = byText(dv, "登录");
        assertNotNull(ok);
        ok.performClick();
        pump(10, 300);

        System.out.println("cookie=" + Store.get(app).cookie());
        System.out.println("userName=" + Store.get(app).userName());
        assertTrue("登录后应拿到 jieqiUserInfo", Store.get(app).cookie().contains("jieqiUserInfo"));
        assertEquals("testuser", Store.get(app).userName());
        act.finish();
    }
}
