package com.yg.lightread;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

/**
 * 设计系统：颜色、圆角、间距、字号、按压反馈。
 * 所有界面都从这里取数值，改一处全局生效。
 */
public final class Ui {

    // ---------- 间距 ----------
    public static final int GUTTER = 20;      // 页面左右留白
    public static final int CARD_PAD = 16;    // 卡片内边距
    public static final int ROW_MIN = 52;     // 列表行最小高度
    public static final int CARD_GAP = 24;    // 分组之间

    // ---------- 圆角 ----------
    public static final float R_CARD = 16f;
    public static final float R_FIELD = 12f;
    public static final float R_SHEET = 22f;
    public static final float R_THUMB = 8f;

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static float sp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.getResources().getDisplayMetrics());
    }

    public static int clamp(int v, int a, int b) { return v < a ? a : (v > b ? b : v); }
    public static float clampf(float v, float a, float b) { return v < a ? a : (v > b ? b : v); }

    public static GradientDrawable bg(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    public static GradientDrawable bg(int color, float radius, int strokeW, int strokeColor) {
        GradientDrawable d = bg(color, radius);
        if (strokeW > 0) d.setStroke(strokeW, strokeColor);
        return d;
    }

    public static GradientDrawable pill(int color) { return bg(color, 9999f); }

    public static GradientDrawable pill(int color, int strokeW, int strokeColor) {
        return bg(color, 9999f, strokeW, strokeColor);
    }

    /** 圆角矩形遮罩，用来把水波纹裁进圆角里。 */
    public static RippleDrawable ripple(int rippleColor, float radius, Drawable content) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(radius);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    /** 给可点区域加按压反馈，保留原有背景（圆角背景由调用方提供）。 */
    public static void press(View v, float radius, int rippleColor, Drawable content) {
        v.setBackground(ripple(rippleColor, radius, content));
    }

    public static void roundClip(View v, final float radius) {
        v.setClipToOutline(true);
        v.setOutlineProvider(new android.view.ViewOutlineProvider() {
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
    }

    public static Typeface typeface(int fam) {
        switch (fam) {
            case 1: return Typeface.SERIF;
            case 2: return Typeface.MONOSPACE;
            default: return Typeface.SANS_SERIF;
        }
    }

    public static Typeface medium() { return Typeface.create("sans-serif-medium", Typeface.NORMAL); }
    public static Typeface bold() { return Typeface.create("sans-serif", Typeface.BOLD); }

    public static TextView text(Context c, String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(bold());
        return t;
    }

    public static int alpha(int color, float a) {
        int al = (int) (Color.alpha(color) * a);
        return Color.argb(clamp(al, 0, 255), Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int blend(int c1, int c2, float f) {
        f = clampf(f, 0f, 1f);
        int a = (int) (Color.alpha(c1) + (Color.alpha(c2) - Color.alpha(c1)) * f);
        int r = (int) (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * f);
        int g = (int) (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * f);
        int b = (int) (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * f);
        return Color.argb(a, r, g, b);
    }

    /** 强调色上该用白字还是黑字 —— 橙色、灰色这类浅色强调色用白字会发糊。 */
    public static int onColor(int color) {
        double lum = 0.2126 * lin(Color.red(color)) + 0.7152 * lin(Color.green(color)) + 0.0722 * lin(Color.blue(color));
        return lum > 0.55 ? 0xFF101014 : 0xFFFFFFFF;
    }

    private static double lin(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    public static class Pal {
        public boolean dark;
        public int bg;
        public int card;
        public int sunken;     // 卡片内的凹槽/输入框
        public int text;
        public int sub;
        public int sep;
        public int accent;
        public int accentSoft;
        public int onAccent;
        public int chip;
        public int bar;
        public int red;
        public int green;
    }

    public static Pal pal(Context c) {
        Store s = Store.get(c);
        Pal p = new Pal();
        p.dark = s.isDark();
        p.accent = s.accent();
        p.onAccent = onColor(p.accent);
        p.accentSoft = alpha(p.accent, p.dark ? 0.22f : 0.13f);
        p.red = p.dark ? 0xFFFF453A : 0xFFE0342B;
        p.green = p.dark ? 0xFF30D158 : 0xFF1FA855;
        if (p.dark) {
            p.bg = 0xFF0C0C0E;
            p.card = 0xFF18181B;
            p.sunken = 0xFF232329;
            p.text = 0xFFF2F2F5;
            p.sub = 0xFF8E8E96;
            p.sep = 0x1AFFFFFF;
            p.chip = 0xFF26262C;
            p.bar = 0xFF131316;
        } else {
            p.bg = 0xFFF5F5F7;
            p.card = 0xFFFFFFFF;
            p.sunken = 0xFFF0F0F4;
            p.text = 0xFF121216;
            p.sub = 0xFF6E6E76;
            p.sep = 0x14000000;
            p.chip = 0xFFEDEDF2;
            p.bar = 0xFFFBFBFD;
        }
        return p;
    }

    public static class InkPal {
        public int bg, text, sub, sep, accent, header, panel, panelText, chip;
        public boolean dark;
    }

    /**
     * 阅读页配色。0 跟随主题，1 纸白，2 米黄，3 护眼，4 夜间，5 纯黑。
     * 正文颜色比界面文字更柔一点：长段落里纯黑会显得扎眼。
     */
    public static InkPal inkPal(Context c) {
        Store s = Store.get(c);
        Ui.Pal p = pal(c);
        int mode = s.readerBg();
        InkPal k = new InkPal();
        k.accent = p.accent;
        if (mode == 0) {
            if (p.dark) { k.bg = 0xFF141518; k.text = 0xFFC7CBD2; k.sub = 0xFF878D98; k.sep = 0x1AFFFFFF; k.header = 0xFF8B919C; }
            else { k.bg = 0xFFFAFAF8; k.text = 0xFF1B1B1E; k.sub = 0xFF8A8A90; k.sep = 0x14000000; k.header = 0xFF9A9AA0; }
            k.dark = p.dark;
        } else if (mode == 2) {
            k.bg = 0xFFF5EBDA; k.text = 0xFF413725; k.sub = 0xFF9C8D70; k.sep = 0x1F000000; k.header = 0xFFA3957A; k.dark = false;
        } else if (mode == 3) {
            k.bg = 0xFFE7EDE2; k.text = 0xFF2C332B; k.sub = 0xFF7B8578; k.sep = 0x1A000000; k.header = 0xFF87907F; k.dark = false;
        } else if (mode == 4) {
            k.bg = 0xFF1B1D21; k.text = 0xFFB4BAC3; k.sub = 0xFF777D88; k.sep = 0x1AFFFFFF; k.header = 0xFF7C838E; k.dark = true;
        } else if (mode == 5) {
            k.bg = 0xFF000000; k.text = 0xFF9C9C9C; k.sub = 0xFF6A6A6A; k.sep = 0x1AFFFFFF; k.header = 0xFF707070; k.dark = true;
        } else {
            k.bg = 0xFFFFFFFF; k.text = 0xFF1D1D20; k.sub = 0xFF8A8A90; k.sep = 0x14000000; k.header = 0xFF9A9AA0; k.dark = false;
        }
        // 界面 chrome（顶栏/底栏/状态栏）跟着纸色走，而不是跟着 App 主题走
        k.panel = blend(k.bg, k.dark ? 0xFFFFFFFF : 0xFFFFFFFF, k.dark ? 0.055f : 0.62f);
        k.panelText = k.text;
        k.chip = blend(k.bg, k.text, k.dark ? 0.10f : 0.07f);
        return k;
    }

    /** 进入下级页面时用淡入淡出，避免系统默认的左右滑。 */
    public static void fadeOpen(Activity a) {
        try { a.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); }
        catch (Exception ignored) { }
    }

    public static void fadeClose(Activity a) {
        try { a.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); }
        catch (Exception ignored) { }
    }

    public static void applySystemBars(Activity a, boolean dark) {
        Window w = a.getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(dark ? 0xFF0C0C0E : 0xFFF5F5F7);
        w.setNavigationBarColor(dark ? 0xFF0C0C0E : 0xFFFBFBFD);
        View d = w.getDecorView();
        int flags = d.getSystemUiVisibility();
        if (Build.VERSION.SDK_INT >= 23) {
            if (dark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            if (dark) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            else flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        d.setSystemUiVisibility(flags);
    }

    public static int statusHeight(Context c) {
        int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (id > 0) return c.getResources().getDimensionPixelSize(id);
        return dp(c, 24);
    }

    public static int navHeight(Context c) {
        int id = c.getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        if (id > 0) return c.getResources().getDimensionPixelSize(id);
        return dp(c, 24);
    }
}
