import android.view.View;

import com.yg.lightread.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;

import static org.junit.Assert.*;

/** 三种翻页动画都要能翻、都要能跑完（不崩、不卡在动画中途）。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, packageName = "com.yg.lightread", application = App.class, manifest = Config.NONE,
        qualifiers = "w400dp-h800dp-xxhdpi")
public class AnimTest {

    private String text() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 20; i++) sb.append("雨停的时候，天台上还积着一层薄薄的水。远处的城市像被人用湿布擦过一遍，灯光散成一片模糊的暖色。\n\n");
        return sb.toString();
    }

    private ReaderView make() {
        ReaderView rv = new ReaderView(org.robolectric.RuntimeEnvironment.getApplication());
        rv.setInsets(72, 48);
        rv.applyStyle();
        rv.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2160, View.MeasureSpec.EXACTLY));
        rv.layout(0, 0, 1080, 2160);
        return rv;
    }

    private void runAll() {
        ShadowLooper.idleMainLooper();
        ShadowLooper.getShadowMainLooper().idleFor(Duration.ofMillis(600));
    }

    @Test public void allModesTurnPage() {
        Store st = Store.get(org.robolectric.RuntimeEnvironment.getApplication());
        for (int mode = 0; mode <= 2; mode++) {
            st.setPageAnim(mode);
            ReaderView rv = make();
            rv.render("第 1 章 初遇", text(), 0);
            assertTrue("需要多于一页", rv.total() > 1);
            int before = rv.page();
            rv.nextPage();
            runAll();
            assertEquals("mode " + mode + " 应该翻到下一页", before + 1, rv.page());
            rv.prevPage();
            runAll();
            assertEquals("mode " + mode + " 应该翻回上一页", before, rv.page());
            System.out.println("mode " + mode + " ok, page=" + rv.page() + " total=" + rv.total());
        }
    }

    @Test public void rapidTapsDoNotGetStuck() {
        Store st = Store.get(org.robolectric.RuntimeEnvironment.getApplication());
        st.setPageAnim(1);
        ReaderView rv = make();
        rv.render("第 1 章 初遇", text(), 0);
        for (int i = 0; i < 5; i++) {
            rv.nextPage();
            runAll();
        }
        assertTrue(rv.page() >= 1);
        System.out.println("after rapid taps page=" + rv.page() + "/" + rv.total());
    }
}
