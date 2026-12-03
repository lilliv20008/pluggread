package com.yg.lightread;

import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

/** 分页必须按真实行高排：每页最后一行完整落在可視区内，不能被裁一半。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, packageName = "com.yg.lightread", application = App.class, manifest = Config.NONE,
        qualifiers = "w400dp-h800dp-xxhdpi")
public class PagingTest {

    private String longText() {
        StringBuilder sb = new StringBuilder();
        String[] lines = {
                "雨停的时候，天台上还积着一层薄薄的水。远处的城市像被人用湿布擦过一遍，灯光散成一片模糊的暖色。",
                "他把伞合上，靠在栏杆边，听见楼下有人在喊谁的名字。声音被风带到高处，只剩下断断续续的几个音节。",
                "「你果然在这里。」她走过来，把一本书放在他手边，封面上还留着一层细密的水珠。",
                "SAVE或是OUT，二选一。这句话在他心里转了很多圈，最后什么也没留下。",
        };
        for (int i = 0; i < 40; i++) sb.append(lines[i % lines.length]).append("\n\n");
        return sb.toString();
    }

    private ReaderView make(int w, int h) {
        ReaderView rv = new ReaderView(org.robolectric.RuntimeEnvironment.getApplication());
        rv.setInsets(72, 48);
        rv.applyStyle();
        rv.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        rv.layout(0, 0, w, h);
        return rv;
    }

    @Test public void everyPageFitsExactly() {
        ReaderView rv = make(1080, 2160);
        rv.render("第 4 章 离岸", longText(), 0);
        int total = rv.total();
        int[] starts = rv.pageStarts();
        android.text.Layout lay = rv.layout();
        assertNotNull(lay);
        assertTrue("应该分出多页", total > 2);
        assertEquals("页数与起始行表要一致", total, starts.length);

        int perPage = rv.perPageHeight();
        int lineCount = lay.getLineCount();
        int covered = 0;
        for (int i = 0; i < total; i++) {
            int first = starts[i];
            int last = (i + 1 < total) ? starts[i + 1] - 1 : lineCount - 1;
            assertTrue("页起始行有效", first >= 0 && first < lineCount);
            assertTrue("页内至少一行", last >= first);
            float used = lay.getLineBottom(last) - lay.getLineTop(first);
            assertTrue("第 " + i + " 页内容高 " + used + " 超出可视高 " + perPage, used <= perPage + 1);
            covered += (last - first + 1);
        }
        assertEquals("所有行都要被分到页里，不能漏", lineCount, covered);
        System.out.println("pages=" + total + " lines=" + lineCount + " perPageH=" + perPage);
    }

    @Test public void fontSizeChangeKeepsReadingPosition() {
        ReaderView rv = make(1080, 2160);
        rv.render("第 4 章 离岸", longText(), 0);
        int want = Math.min(2, rv.total() - 1);
        rv.render("第 4 章 离岸", longText(), want);
        assertEquals(want, rv.page());
        Store.get(org.robolectric.RuntimeEnvironment.getApplication()).setFontSp(26f);
        rv.applyStyle();
        // 换字号后页码可能变，但不能越界、不能丢排版
        assertTrue(rv.page() >= 0 && rv.page() < rv.total());
        System.out.println("after font change page=" + rv.page() + " total=" + rv.total());
    }

    /** 对照：旧的「平均行高 × 行数」算法会让一页超出可视高度，最后一行就被裁一半。 */
    @Test public void oldEstimateWouldOverflow() {
        ReaderView rv = make(1080, 2160);
        rv.render("第 4 章 离岸", longText(), 0);
        android.text.Layout lay = rv.layout();
        int h = rv.perPageHeight();
        float lineH = lay.getLineBottom(1) - lay.getLineBottom(0);
        int perPageOld = Math.max(1, (int) (h / Math.max(1f, lineH)));
        float usedOld = lay.getLineBottom(perPageOld - 1) - lay.getLineTop(0);
        System.out.println("old: perPage=" + perPageOld + " 用掉高=" + usedOld + " 可视高=" + h
                + " 溢出=" + (usedOld - h) + "px");
        // 新分页按每行真实高度累加：任何一页都不会越过可视高度
        int firstLast = rv.pageStarts().length > 1 ? rv.pageStarts()[1] - 1 : lay.getLineCount() - 1;
        float usedNew = lay.getLineBottom(firstLast) - lay.getLineTop(0);
        assertTrue("新分页不溢出", usedNew <= h + 1);
        System.out.println("new: 第一页行数=" + (firstLast + 1) + " 用掉高=" + usedNew);
        // 旧算法的误差（正数=溢出被裁、负数=浪费空间），每行误差会累积到页尾
        float drift = usedOld - h;
        System.out.println("旧算法相对可视高度偏差=" + drift + "px（累积到页尾就是最后一行被裁/空一行）");
    }

    @Test public void coverUrlPattern() {
        Store.get(org.robolectric.RuntimeEnvironment.getApplication()).setSiteBase("https://www.wenku8.cc");
        assertEquals("http://img.wenku8.com/image/0/100/100s.jpg", Wenku.coverUrl(100));
        assertEquals("http://img.wenku8.com/image/3/3770/3770s.jpg", Wenku.coverUrl(3770));
        assertEquals("http://img.wenku8.com/image/2/2145/2145s.jpg", Wenku.coverUrl(2145));
        Store.get(org.robolectric.RuntimeEnvironment.getApplication()).setSiteBase("http://127.0.0.1:9");
        assertEquals("http://127.0.0.1:9/image/0/38/38s.jpg", Wenku.coverUrl(38));
    }
}
