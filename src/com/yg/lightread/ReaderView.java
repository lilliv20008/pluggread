package com.yg.lightread;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.graphics.drawable.ColorDrawable;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 排版与翻页。
 *
 * 分页以「段落」为单位重建：每段一个 StaticLayout，段与段之间留白由 paraGap 控制，
 * 行距只作用于行内 —— 这样段落之间才是真正的留白，而不是把每行都拉开。
 * 分页按每条行的真实高度累加，绘制时按同一条行的矩形裁剪，任何一页都不会有半行被切断。
 * 章节首页带一个标题开篇（书名 + 章名），其余页只有很淡的书眉和页脚。
 */
public class ReaderView extends View {

    public interface L {
        void onPrevChapter();
        void onNextChapter();
        void onCenterTap();
        void onPageChanged(int page, int total);
    }

    /** 翻页动画 */
    public static final int ANIM_NONE = 0;
    public static final int ANIM_FADE = 1;
    public static final int ANIM_SLIDE = 2;

    private L lis;
    private Ui.InkPal k;
    private final Store st;
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint hp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float fontSp = 19f, lineMul = 1.7f, paraGap = 0.9f;
    private int fam = 0;
    private int animMode = ANIM_SLIDE;

    private String bookTitle = "";
    private String chapterTitle = "";
    private String shown = "";
    private List<Para> paras = new ArrayList<Para>();
    private int[] itemPara = new int[0];
    private int[] itemLine = new int[0];
    private float[] itemH = new float[0];
    private float[] itemGap = new float[0];
    private int[] pageStart = new int[] { 0 };
    private int total = 1, page = 0;

    private StaticLayout openHead;     // 章节名（首页大字）
    private float openH = 0f;          // 首页标题块占的高度

    private float offset = 0f;
    private float fade = 0f;
    private Bitmap fadeBmp;
    private LinearGradient shadow, paper;
    private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator anim;
    private int topInset = 0, bottomInset = 0;

    private float downX, downY;
    private boolean moving;
    private boolean animating;

    private static final class Para {
        StaticLayout lay;
        int lines;
        String text = "";
    }

    public ReaderView(Context c) {
        super(c);
        st = Store.get(c);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    public void setListener(L l) { lis = l; }

    public void setInsets(int top, int bottom) {
        topInset = top;
        bottomInset = bottom;
        reflow();
    }

    /** 书名：首页开篇的小字书眉用。 */
    public void setBook(String title) {
        String t = title == null ? "" : title;
        if (!t.equals(bookTitle)) {
            bookTitle = t;
            invalidate();
        }
    }

    public void applyStyle() {
        k = Ui.inkPal(getContext());
        fontSp = st.fontSp();
        lineMul = st.lineMul();
        paraGap = st.paraGap();
        fam = st.fontFamily();
        animMode = st.pageAnim();
        shadow = null;
        paper = null;
        setBackgroundColor(k.bg);
        reflow();
    }

    public int page() { return page; }
    public int total() { return total; }

    private int dp(float v) { return Ui.dp(getContext(), v); }
    private float fx(float v) { return Ui.sp(getContext(), v); }

    // ---------------- 版面几何 ----------------

    private float textTop() { return topInset + dp(30); }
    private float textBottom() { return getHeight() - bottomInset - dp(34); }
    private float textWidth() { return getWidth() - dp(52); }
    private float padH() { return dp(26); }
    private float gapPx() { return fx(fontSp) * paraGap; }

    private float bodyTop(int idx) { return textTop() + (idx == 0 ? openH : 0f); }
    private float bodyBudget(int idx) { return textBottom() - bodyTop(idx); }

    // ---------------- 排版 ----------------

    public void render(String title, String body, int startPage) {
        chapterTitle = title == null ? "" : title;
        buildText(body);
        build();
        page = startPage < 0 ? total - 1 : clampPage(startPage);
        cancelAnim();
        offset = 0f;
        fade = 0f;
        recycleFade();
        invalidate();
        if (lis != null) lis.onPageChanged(page, total);
    }

    private int clampPage(int p) { return Ui.clamp(p, 0, total - 1); }

    /** 段落化：去掉站点的空行，段首缩进两格。 */
    private void buildText(String body) {
        StringBuilder sb = new StringBuilder();
        if (body != null) {
            String[] parts = body.split("\n");
            for (int i = 0; i < parts.length; i++) {
                String line = parts[i].trim();
                if (line.length() == 0) continue;
                if (sb.length() > 0) sb.append('\u0000');   // 段落分隔标记
                sb.append("\u3000\u3000").append(line);
            }
        }
        shown = sb.toString();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (k == null) applyStyle(); else reflow();
    }

    private void cancelAnim() {
        if (anim != null) { anim.cancel(); anim = null; }
        animating = false;
    }

    @Override protected void onDetachedFromWindow() {
        lpHandler.removeCallbacks(lpTask);
        clearSelection();
        cancelAnim();
        recycleFade();
        super.onDetachedFromWindow();
    }

    private void reflow() {
        if (getWidth() == 0 || getHeight() == 0) return;
        int keep = pageStart.length > 0 ? pageStart[Ui.clamp(page, 0, pageStart.length - 1)] : 0;
        build();
        if (itemLine.length > 0) {
            int p = 0;
            for (int i = 0; i < pageStart.length; i++) if (pageStart[i] <= keep) p = i;
            page = p;
        }
        page = clampPage(page);
        invalidate();
    }

    private void build() {
        int w = (int) textWidth();
        int h = (int) (textBottom() - textTop());
        paras.clear();
        if (w <= 0 || h <= 0 || shown.length() == 0) {
            itemPara = new int[0];
            itemLine = new int[0];
            itemH = new float[0];
            itemGap = new float[0];
            pageStart = new int[] { 0 };
            total = 1;
            page = 0;
            openHead = null;
            openH = 0f;
            return;
        }

        tp.setTextSize(fx(fontSp));
        tp.setColor(k == null ? 0xFF000000 : k.text);
        tp.setAlpha(255);
        tp.setTypeface(Ui.typeface(fam));
        tp.setSubpixelText(true);
        tp.setAntiAlias(true);

        buildOpener(w);

        String[] ps = shown.split("\u0000");
        List<Integer> pI = new ArrayList<Integer>();
        List<Integer> lI = new ArrayList<Integer>();
        List<Float> hI = new ArrayList<Float>();
        List<Float> gI = new ArrayList<Float>();
        for (int pi = 0; pi < ps.length; pi++) {
            StaticLayout lay = layout(ps[pi], w);
            Para para = new Para();
            para.lay = lay;
            para.text = ps[pi];
            para.lines = lay.getLineCount();
            paras.add(para);
            for (int li = 0; li < para.lines; li++) {
                float top = li == 0 ? lay.getLineTop(0) : lay.getLineBottom(li - 1);
                float hh = lay.getLineBottom(li) - top;
                pI.add(pi);
                lI.add(li);
                hI.add(hh);
                gI.add(li == 0 ? 1f : 0f);
            }
        }
        int n = pI.size();
        itemPara = new int[n];
        itemLine = new int[n];
        itemH = new float[n];
        itemGap = new float[n];
        for (int i = 0; i < n; i++) {
            itemPara[i] = pI.get(i);
            itemLine[i] = lI.get(i);
            itemH[i] = hI.get(i);
            itemGap[i] = gI.get(i);
        }
        paginate();
    }

    private StaticLayout layout(String text, int w) {
        // StaticLayout 会持有传进去的 TextPaint，绘制时按它取字号；多个段落共用一个 paint
        // 时，后设置的尺寸会把已经建好的段落一起改小。所以每个 layout 拿一份 paint 副本。
        TextPaint p = new TextPaint(tp);
        StaticLayout.Builder b = StaticLayout.Builder.obtain(text, 0, text.length(), p, w);
        b.setAlignment(Layout.Alignment.ALIGN_NORMAL);
        b.setLineSpacing(0f, lineMul);
        b.setIncludePad(false);
        b.setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY);
        b.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                b.setLineBreakConfig(new android.graphics.text.LineBreakConfig.Builder()
                        .setLineBreakWordStyle(android.graphics.text.LineBreakConfig.LINE_BREAK_WORD_STYLE_PHRASE)
                        .build());
            } catch (Throwable ignored) { }
        }
        return b.build();
    }

    /** 首页的章名开篇：书名（小、居中留白上方）+ 章名（大字）。 */
    private void buildOpener(int w) {
        openHead = null;
        openH = 0f;
        if (chapterTitle.length() == 0) return;
        TextPaint op = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
        op.setTextSize(fx(23f));
        op.setTypeface(fam == 0 ? Ui.medium() : Ui.typeface(fam));
        op.setColor(k.text);
        op.setSubpixelText(true);

        StaticLayout.Builder b = StaticLayout.Builder.obtain(chapterTitle, 0, chapterTitle.length(), op, w);
        b.setLineSpacing(0f, 1.28f);
        b.setIncludePad(false);
        b.setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY);
        openHead = b.build();
        openH = dp(46) + openHead.getHeight() + dp(26);
    }

    private void paginate() {
        int n = itemLine.length;
        if (n == 0) {
            pageStart = new int[] { 0 };
            total = 1;
            return;
        }
        float gap = gapPx();
        int[] tmp = new int[Math.max(4, n / 4 + 2)];
        int pages = 0;
        int i = 0;
        while (i < n) {
            if (pages >= tmp.length) {
                int[] bigger = new int[tmp.length * 2];
                System.arraycopy(tmp, 0, bigger, 0, tmp.length);
                tmp = bigger;
            }
            tmp[pages++] = i;
            float budget = bodyBudget(pages - 1);
            float used = 0f;
            int end = i;
            boolean first = true;
            while (end < n) {
                float g = (itemGap[end] > 0f && !first) ? gap : 0f;
                float hh = itemH[end] + g;
                if (!first && used + hh > budget) break;
                used += hh;
                end++;
                first = false;
            }
            // 孤行处理：段落首行落在页尾、下面还有正文时，把这一行推到下一页
            if (end - 1 > i && itemLine[end - 1] == 0 && end < n && itemLine[end] == 1) end--;
            if (end <= i) end = i + 1;
            i = end;
        }
        pageStart = new int[Math.max(1, pages)];
        System.arraycopy(tmp, 0, pageStart, 0, pageStart.length);
        total = pageStart.length;
    }

    // ---------------- 绘制 ----------------

    @Override protected void onDraw(Canvas c) {
        if (k == null) {
            applyStyle();
            return;
        }
        drawPaper(c);
        if (itemLine.length == 0) {
            drawEmpty(c);
            return;
        }
        if (animMode == ANIM_FADE && fadeBmp != null && fade < 1f) {
            drawPage(c, page, 0f);
            fp.setAlpha((int) (255 * (1f - fade)));
            c.drawBitmap(fadeBmp, 0, 0, fp);
            fp.setAlpha(255);
            return;
        }
        drawPage(c, page, offset);
        if (animMode == ANIM_SLIDE && offset != 0f) {
            int nb = offset < 0 ? page + 1 : page - 1;
            if (nb >= 0 && nb < total) drawPage(c, nb, offset + (offset < 0 ? getWidth() : -getWidth()));
            drawEdgeShadow(c);
        }
    }

    private void drawPaper(Canvas c) {
        c.drawColor(k.bg);
        if (paper == null && getHeight() > 0) {
            int top = Ui.blend(k.bg, 0xFFFFFFFF, k.dark ? 0.02f : 0.5f);
            int bot = Ui.blend(k.bg, 0xFF000000, 0.035f);
            paper = new LinearGradient(0, 0, 0, getHeight(), top, bot, Shader.TileMode.CLAMP);
        }
        if (paper != null) {
            shade.setShader(paper);
            c.drawRect(0, 0, getWidth(), getHeight(), shade);
            shade.setShader(null);
        }
    }

    private void drawEmpty(Canvas c) {
        fp.setTypeface(Ui.typeface(fam));
        fp.setTextSize(fx(13f));
        fp.setColor(k.sub);
        String s = "正在载入正文…";
        c.drawText(s, (getWidth() - fp.measureText(s)) / 2f, getHeight() / 2f, fp);
    }

    private void drawPage(Canvas c, int idx, float dx) {
        if (idx < 0 || idx >= pageStart.length) return;
        c.save();
        c.clipRect(dx, 0, dx + getWidth(), getHeight());
        if (idx == 0) drawOpener(c, dx);
        else drawHeader(c, idx, dx);
        drawFolio(c, idx, dx);
        drawBody(c, idx, dx);
        if (dx == 0f) drawHandles(c);
        c.restore();
    }

    private void drawBody(Canvas c, int idx, float dx) {
        int start = pageStart[idx];
        int end = idx + 1 < pageStart.length ? pageStart[idx + 1] : itemLine.length;
        float y = bodyTop(idx);
        float gap = gapPx();
        boolean first = true;
        for (int i = start; i < end; i++) {
            Para p = paras.get(itemPara[i]);
            int li = itemLine[i];
            float g = (itemGap[i] > 0f && !first) ? gap : 0f;
            float top = li == 0 ? p.lay.getLineTop(0) : p.lay.getLineBottom(li - 1);
            c.save();
            c.clipRect(padH() + dx, y + g, getWidth() - padH() + dx, y + g + itemH[i]);
            c.translate(padH() + dx, y + g - top);
            if (selPara == itemPara[i] && selB > selA) {
                int ls = p.lay.getLineStart(li), le = p.lay.getLineEnd(li);
                int s0 = Math.max(selA, ls), e0 = Math.min(selB, le);
                if (s0 < e0) {
                    float sx1 = p.lay.getPrimaryHorizontal(s0);
                    float sx2 = p.lay.getPrimaryHorizontal(e0);
                    selPaint.setColor(Ui.alpha(k.accent, 0.22f));
                    c.drawRect(sx1, p.lay.getLineTop(li), sx2, p.lay.getLineBottom(li), selPaint);
                }
            }
            p.lay.draw(c);
            if (selPara == itemPara[i] && dx == 0f) markHandles(p.lay, li, y + g, itemH[i]);
            c.restore();
            y += g + itemH[i];
            first = false;
        }
    }

    private void drawHeader(Canvas c, int idx, float dx) {
        hp.setTextSize(fx(10.5f));
        hp.setTypeface(Ui.typeface(fam));
        hp.setColor(k.header);
        hp.setAntiAlias(true);
        hp.setLetterSpacing(0.04f);
        String t = chapterTitle;
        float maxW = getWidth() - padH() * 2 - dp(46);
        while (hp.measureText(t) > maxW && t.length() > 4) t = t.substring(0, t.length() - 1);
        c.drawText(t, padH() + dx, topInset + dp(20), hp);

        int end = idx + 1 < pageStart.length ? pageStart[idx + 1] : itemLine.length;
        int done = Math.min(end, itemLine.length);
        int pct = itemLine.length == 0 ? 100 : Math.round(100f * done / itemLine.length);
        String right = pct + "%";
        c.drawText(right, getWidth() - padH() - hp.measureText(right) + dx, topInset + dp(20), hp);
    }

    private void drawOpener(Canvas c, float dx) {
        if (openHead == null) return;
        hp.setTextSize(fx(10.5f));
        hp.setTypeface(fam == 0 ? Ui.medium() : Ui.typeface(fam));
        hp.setLetterSpacing(0.16f);
        hp.setColor(Ui.alpha(k.header, 1f));
        String eyebrow = bookTitle.length() > 0 ? bookTitle : "轻小说";
        float maxW = getWidth() - padH() * 2;
        while (hp.measureText(eyebrow) > maxW && eyebrow.length() > 4) eyebrow = eyebrow.substring(0, eyebrow.length() - 1);
        c.drawText(eyebrow, padH() + dx, textTop() + dp(14), hp);

        c.save();
        c.translate(padH() + dx, textTop() + dp(46));
        openHead.draw(c);
        c.restore();
    }

    private void drawFolio(Canvas c, int idx, float dx) {
        if (total <= 1) return;   // 只有一页时页码是噪音
        hp.setTextSize(fx(10.5f));
        hp.setTypeface(Ui.typeface(fam));
        hp.setLetterSpacing(0.08f);
        hp.setColor(Ui.alpha(k.sub, 0.9f));
        String s = (idx + 1) + " / " + total;
        c.drawText(s, (getWidth() - hp.measureText(s)) / 2f + dx, getHeight() - bottomInset - dp(12), hp);
    }

    // ---------------- 划词 ----------------

    private int selPara = -1, selA = -1, selB = -1;
    private int dragHandle;
    private boolean justSelected;
    private PopupWindow selMenu;
    private final Paint selPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float hAx, hAy, hBx, hBy;
    private final Handler lpHandler = new Handler(Looper.getMainLooper());
    private final Runnable lpTask = new Runnable() {
        public void run() {
            if (moving || animating || itemLine.length == 0) return;
            if (startSelection(downX, downY)) {
                justSelected = true;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            }
        }
    };

    boolean hasSelection() { return selPara >= 0 && selB > selA; }

    void clearSelection() {
        hideMenuQuiet();
        if (selPara < 0) return;
        selPara = -1;
        selA = selB = -1;
        dragHandle = 0;
        invalidate();
    }

    String selectedText() {
        if (!hasSelection()) return "";
        String t = paras.get(selPara).text == null ? "" : paras.get(selPara).text;
        int a = Ui.clamp(selA, 0, t.length()), b = Ui.clamp(selB, 0, t.length());
        if (b < a) { int tmp = a; a = b; b = tmp; }
        return t.substring(a, b).trim();
    }

    /** 触点落在哪一段、哪一行上；选中整段里的一个词。 */
    private boolean startSelection(float x, float y) {
        int idx = clampPage(page);
        int start = pageStart[idx];
        int end = idx + 1 < pageStart.length ? pageStart[idx + 1] : itemLine.length;
        float yy = bodyTop(idx);
        float gap = gapPx();
        boolean first = true;
        int best = -1;
        float bestD = Float.MAX_VALUE;
        for (int i = start; i < end; i++) {
            float g = (itemGap[i] > 0f && !first) ? gap : 0f;
            float top = yy + g;
            float h = itemH[i];
            float d = y < top ? top - y : (y > top + h ? y - top - h : 0f);
            if (d < bestD) { bestD = d; best = i; }
            yy = top + h;
            first = false;
        }
        if (best < 0) return false;
        Para p = paras.get(itemPara[best]);
        int li = itemLine[best];
        int off = p.lay.getOffsetForHorizontal(li, Math.max(0f, x - padH()));
        off = Ui.clamp(off, p.lay.getLineStart(li), p.lay.getLineEnd(li));
        selPara = itemPara[best];
        selA = off;
        selB = off;
        wordAt(selPara, off);
        dragHandle = 0;
        invalidate();
        post(new Runnable() { public void run() { showSelMenu(); } });
        return true;
    }

    private void wordAt(int pi, int off) {
        Para p = paras.get(pi);
        String t = p.text == null ? "" : p.text;
        int n = t.length();
        if (n == 0) { selA = 0; selB = 0; return; }
        off = Ui.clamp(off, 0, n);
        int a = off, b = Math.min(n, off + 1);
        try {
            android.icu.text.BreakIterator it = android.icu.text.BreakIterator.getWordInstance(Locale.CHINA);
            it.setText(t);
            int s = it.preceding(Math.min(off + 1, n - 1));
            if (s < 0 || s > off) s = off;
            int e = it.following(s);
            if (e <= s) e = Math.min(n, s + 1);
            a = s; b = e;
        } catch (Throwable ignored) { }
        while (a < b && Character.isWhitespace(t.charAt(a))) a++;
        if (a >= b) { a = off; b = Math.min(n, off + 1); }
        selA = a;
        selB = b;
    }

    /** 拖动时把触点换算回该段的字符偏移。 */
    private int offsetAt(int pi, float x, float y) {
        int idx = clampPage(page);
        int start = pageStart[idx];
        int end = idx + 1 < pageStart.length ? pageStart[idx + 1] : itemLine.length;
        float yy = bodyTop(idx);
        float gap = gapPx();
        boolean first = true;
        int best = -1;
        float bestD = Float.MAX_VALUE;
        for (int i = start; i < end; i++) {
            float g = (itemGap[i] > 0f && !first) ? gap : 0f;
            float top = yy + g;
            float h = itemH[i];
            if (itemPara[i] == pi) {
                float d = y < top ? top - y : (y > top + h ? y - top - h : 0f);
                if (d < bestD) { bestD = d; best = i; }
            }
            yy = top + h;
            first = false;
        }
        if (best < 0) return selA;
        Para p = paras.get(pi);
        int li = itemLine[best];
        int off = p.lay.getOffsetForHorizontal(li, Math.max(0f, x - padH()));
        return Ui.clamp(off, p.lay.getLineStart(li), p.lay.getLineEnd(li));
    }

    private int handleHit(float x, float y) {
        if (!hasSelection()) return 0;
        float r = dp(22);
        if (Math.hypot(x - hAx, y - hAy) < r) return 1;
        if (Math.hypot(x - hBx, y - hBy) < r) return 2;
        return 0;
    }

    private void dragTo(float x, float y) {
        int pi = selPara;
        if (pi < 0) return;
        int n = paras.get(pi).text.length();
        int off = Math.max(0, Math.min(n, offsetAt(pi, x, y)));
        if (dragHandle == 1) selA = Math.min(off, Math.max(0, selB - 1));
        else selB = Math.max(off, Math.min(n, selA + 1));
        if (selB <= selA) selB = Math.min(n, selA + 1);
        hideMenuQuiet();
        invalidate();
    }

    private void markHandles(Layout lay, int li, float topY, float h) {
        int ls = lay.getLineStart(li), le = lay.getLineEnd(li);
        if (selA >= ls && selA <= le) {
            hAx = padH() + lay.getPrimaryHorizontal(selA);
            hAy = topY;
        }
        if (selB >= ls && selB <= le) {
            hBx = padH() + lay.getPrimaryHorizontal(selB);
            hBy = topY + h;
        }
    }

    private void drawHandles(Canvas c) {
        if (!hasSelection()) return;
        fp.setShader(null);
        fp.setStyle(Paint.Style.FILL);
        fp.setColor(k.accent);
        fp.setAlpha(255);
        float r = dp(6f);
        c.drawRect(hAx - dp(0.9f), hAy - dp(13), hAx + dp(0.9f), hAy, fp);
        c.drawCircle(hAx, hAy - dp(13) - r * 0.6f, r, fp);
        c.drawRect(hBx - dp(0.9f), hBy, hBx + dp(0.9f), hBy + dp(13), fp);
        c.drawCircle(hBx, hBy + dp(13) + r * 0.6f, r, fp);
    }

    private void hideMenuQuiet() {
        if (selMenu != null) {
            try { selMenu.dismiss(); } catch (Throwable ignored) { }
            selMenu = null;
        }
    }

    private TextView selItem(String label, View.OnClickListener li) {
        TextView t = new TextView(getContext());
        t.setText(label);
        t.setTextSize(13.5f);
        t.setTypeface(Ui.medium());
        t.setTextColor(k.text);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setPadding((int) dp(15), (int) dp(10), (int) dp(15), (int) dp(10));
        t.setOnClickListener(li);
        return t;
    }

    private void showSelMenu() {
        if (!hasSelection() || k == null || getWindowToken() == null) return;
        hideMenuQuiet();
        LinearLayout bar = new LinearLayout(getContext());
        bar.setOrientation(LinearLayout.HORIZONTAL);
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setColor(Ui.blend(k.panel, k.dark ? 0xFF000000 : 0xFFFFFFFF, k.dark ? 0.10f : 0.55f));
        gd.setCornerRadius(dp(14));
        gd.setStroke(Math.max(1, (int) dp(0.6f)), Ui.alpha(k.dark ? 0xFFFFFFFF : 0xFF000000, 0.10f));
        bar.setBackground(gd);

        bar.addView(selItem("复制", new View.OnClickListener() {
            public void onClick(View v) { copySel(); }
        }));
        bar.addView(selItem("全选", new View.OnClickListener() {
            public void onClick(View v) {
                String t = paras.get(selPara).text == null ? "" : paras.get(selPara).text;
                selA = 0;
                selB = t.length();
                invalidate();
                hideMenuQuiet();
                post(new Runnable() { public void run() { showSelMenu(); } });
            }
        }));
        bar.addView(selItem("取消", new View.OnClickListener() {
            public void onClick(View v) { clearSelection(); }
        }));

        selMenu = new PopupWindow(bar, LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, true);
        selMenu.setOutsideTouchable(true);
        selMenu.setBackgroundDrawable(new ColorDrawable(0x00000000));
        if (Build.VERSION.SDK_INT >= 21) selMenu.setElevation(dp(10));

        int[] loc = new int[2];
        getLocationInWindow(loc);
        float anchorX = Math.min(hAx, hBx);
        int px = (int) Math.max(dp(10), anchorX - dp(34));
        int py = (int) (Math.min(hAy, hBy) - dp(52));
        if (py < dp(8)) py = (int) (hBy + dp(14));
        try {
            selMenu.showAtLocation(this, Gravity.NO_GRAVITY, loc[0] + px, loc[1] + py);
        } catch (Throwable ignored) { selMenu = null; }
    }

    private void copySel() {
        final String txt = selectedText();
        if (txt.length() == 0) return;
        try {
            ClipboardManager cm = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("正文", txt));
            Toast.makeText(getContext(), "已复制 " + txt.length() + " 字", Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { }
        clearSelection();
    }


    // ---------------- 翻页 ----------------

    public void nextPage() { turn(1); }
    public void prevPage() { turn(-1); }

    private void turn(final int dir) {
        if (animating) return;
        clearSelection();
        if (dir > 0 && page >= total - 1) {
            if (lis != null) lis.onNextChapter();
            return;
        }
        if (dir < 0 && page <= 0) {
            if (lis != null) lis.onPrevChapter();
            return;
        }
        final int to = clampPage(page + dir);

        if (animMode == ANIM_NONE) {
            page = to;
            invalidate();
            if (lis != null) lis.onPageChanged(page, total);
            return;
        }

        animating = true;
        if (animMode == ANIM_FADE) {
            snapshot(page);
            page = to;
            fade = 0f;
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(220);
            anim.setInterpolator(new DecelerateInterpolator(1.4f));
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator a) { fade = (Float) a.getAnimatedValue(); invalidate(); }
            });
            anim.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator a) { finishFade(); }
                @Override public void onAnimationCancel(Animator a) { finishFade(); }
            });
            anim.start();
            return;
        }

        final float w = getWidth();
        final float fromOff = offset;
        final float toOff = -dir * w;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(290);
        anim.setInterpolator(new AccelerateDecelerateInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                float f = (Float) a.getAnimatedValue();
                offset = fromOff + (toOff - fromOff) * f;
                invalidate();
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                page = to;
                offset = 0f;
                animating = false;
                invalidate();
                if (lis != null) lis.onPageChanged(page, total);
            }
        });
        anim.start();
    }

    private void snapshot(int idx) {
        recycleFade();
        if (getWidth() <= 0 || getHeight() <= 0) return;
        try {
            fadeBmp = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
            Canvas bc = new Canvas(fadeBmp);
            drawPaper(bc);
            drawPage(bc, idx, 0f);
        } catch (Throwable t) {
            fadeBmp = null;
        }
    }

    private void recycleFade() {
        if (fadeBmp != null && !fadeBmp.isRecycled()) {
            try { fadeBmp.recycle(); } catch (Throwable ignored) { }
        }
        fadeBmp = null;
    }

    private void finishFade() {
        fade = 0f;
        recycleFade();
        animating = false;
        invalidate();
        if (lis != null) lis.onPageChanged(page, total);
    }

    private void drawEdgeShadow(Canvas c) {
        float edge = offset < 0 ? offset + getWidth() : offset;
        float d = dp(18);
        if (shadow == null) {
            shadow = new LinearGradient(0, 0, d, 0,
                    new int[] { 0x22000000, 0x00000000 }, new float[] { 0f, 1f }, Shader.TileMode.CLAMP);
        }
        shade.setShader(shadow);
        c.save();
        if (offset < 0) c.drawRect(edge - d, 0, edge, getHeight(), shade);
        else c.drawRect(edge, 0, edge + d, getHeight(), shade);
        c.restore();
        shade.setShader(null);
    }

    private void settle(float dx) {
        if (animating) return;
        if (animMode != ANIM_SLIDE) {
            boolean far = Math.abs(dx) > getWidth() * 0.18f;
            offset = 0f;
            invalidate();
            if (far) turn(dx < 0 ? 1 : -1);
            return;
        }
        if (Math.abs(dx) > getWidth() * 0.24f) {
            turn(dx < 0 ? 1 : -1);
        } else {
            final float from = offset;
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(180);
            anim.setInterpolator(new DecelerateInterpolator(1.6f));
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator a) {
                    offset = from * (1f - (Float) a.getAnimatedValue());
                    invalidate();
                }
            });
            anim.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator a) { offset = 0f; invalidate(); }
            });
            anim.start();
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (animating) return true;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                moving = false;
                justSelected = false;
                dragHandle = handleHit(downX, downY);
                if (dragHandle != 0) {
                    hideMenuQuiet();
                    return true;
                }
                lpHandler.postDelayed(lpTask, 420);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                if (dragHandle != 0) {
                    dragTo(e.getX(), e.getY());
                    return true;
                }
                if (hasSelection() && (Math.abs(dx) > dp(5) || Math.abs(dy) > dp(5))) {
                    boolean nearEnd = Math.hypot(e.getX() - hBx, e.getY() - hBy)
                            <= Math.hypot(e.getX() - hAx, e.getY() - hAy);
                    dragHandle = nearEnd ? 2 : 1;
                    dragTo(e.getX(), e.getY());
                    return true;
                }
                if (!moving && Math.abs(dx) > dp(10) && Math.abs(dx) > Math.abs(dy)) {
                    moving = true;
                    lpHandler.removeCallbacks(lpTask);
                }
                if (moving) hideMenuQuiet();
                if (moving && animMode == ANIM_SLIDE) {
                    boolean blocked = (dx < 0 && page >= total - 1) || (dx > 0 && page <= 0);
                    offset = blocked ? dx * 0.32f : dx;
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                lpHandler.removeCallbacks(lpTask);
                if (dragHandle != 0) {
                    dragHandle = 0;
                    showSelMenu();
                    moving = false;
                    return true;
                }
                if (justSelected) {
                    moving = false;
                    return true;
                }
                if (hasSelection()) {
                    clearSelection();
                    moving = false;
                    return true;
                }
                if (moving) {
                    settle(e.getX() - downX);
                } else {
                    float x = e.getX();
                    float w = getWidth();
                    if (x < w * 0.32f) turn(-1);
                    else if (x > w * 0.68f) turn(1);
                    else if (lis != null) lis.onCenterTap();
                }
                moving = false;
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                lpHandler.removeCallbacks(lpTask);
                dragHandle = 0;
                if (moving) settle(0);
                moving = false;
                return true;
        }
        return super.onTouchEvent(e);
    }

    // ---- 供测试/调试用（同包内可见） ----
    int[] pageStarts() { return pageStart; }
    Layout layout() { return paras.isEmpty() ? null : paras.get(0).lay; }
    int perPageHeight() { return (int) (textBottom() - textTop()); }
}
