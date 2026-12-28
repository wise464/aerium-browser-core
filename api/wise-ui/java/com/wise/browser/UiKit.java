package com.wise.browser;

/**
 * 兼容层：旧组件（NativePanel / EdgeSheet / TabSwitcher / ExtensionPopup）仍读这些常量，
 * 现在统一由 WiseTheme 提供，避免「页面一套紫、App 一套蓝」的割裂。
 */
public final class UiKit {
    private UiKit() {}

    public static final int BLUE      = WiseTheme.LIGHT_ACCENT;
    public static final int INK       = WiseTheme.LIGHT_INK;
    public static final int SUB       = WiseTheme.LIGHT_SUB;
    public static final int LINE      = WiseTheme.LIGHT_LINE;
    public static final int PAGE      = WiseTheme.LIGHT_SURFACE;
    public static final int DARK_INK  = WiseTheme.DARK_INK;
    public static final int DARK_SUB  = WiseTheme.DARK_SUB;
    public static final int DARK_LINE = WiseTheme.DARK_LINE;
    public static final int DARK_PAGE = WiseTheme.DARK_PAGE;

    public static final int RADIUS_DP  = WiseTheme.RADIUS_CARD;
    public static final int TEXT_TITLE = 19;
    public static final int TEXT_GROUP = 14;
    public static final int TEXT_ROW   = 16;
    public static final int TEXT_SUB   = 12;

    /** 给 JS 浮层用的十六进制串（不带 alpha）。 */
    public static String css(String hex) { return hex; }
}
