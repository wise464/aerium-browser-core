package com.wise.browser;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/**
 * 轻量卡片容器（类名沿用 GlassDock，避免改动 XML 与调用方）。
 *
 * 旧实现叠了渐变玻璃 + 高光描边 + 顶部反光 + elevation + 反射调用系统窗口模糊，
 * 是掉帧、夜间发白、圆角裁切异常的来源。现在只保留：一张纯色圆角 + 1px 细边。
 */
public class GlassDock extends LinearLayout {

    private float radiusDp = WiseTheme.RADIUS_CARD;
    private boolean dark;

    public GlassDock(Context c) { this(c, null); }

    public GlassDock(Context c, AttributeSet a) {
        super(c, a);
        if (a == null) setOrientation(HORIZONTAL);
        dark = HomeConfig.isDark(c);
        applyGlass(this, c, dark, radiusDp);
    }

    public void setDark(boolean d) {
        dark = d;
        applyGlass(this, getContext(), dark, radiusDp);
    }

    public void setRadius(float dp) {
        radiusDp = dp;
        applyGlass(this, getContext(), dark, radiusDp);
    }

    /** 给任意 View 套同一张卡片（菜单卡 / 弹窗卡复用）。 */
    public static void applyGlass(android.view.View v, Context c, boolean isDark, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(isDark ? WiseTheme.DARK_SURFACE : WiseTheme.LIGHT_SURFACE);
        g.setCornerRadius(WiseTheme.dp(c, (int) radiusDp));
        g.setStroke(Math.max(1, WiseTheme.dp(c, 1)),
                isDark ? WiseTheme.DARK_LINE : WiseTheme.LIGHT_LINE);
        v.setBackground(g);
        v.setElevation(0);
    }

    /** 保留签名但不再做窗口级模糊：bare 风格不使用模糊，避免夜间发白与掉帧。 */
    public static void enableWindowBlur(Dialog d, int radiusPx) { /* no-op */ }

    public static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }
}
