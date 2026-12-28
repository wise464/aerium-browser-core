package com.wise.browser;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 玻璃 Dock 与 Edge 风格展示框的可调参数。
 * 用户可在「展示框调试」里逐项改、即时预览；所有值落 ext_dock 偏好，重启保留。
 * 只影响外观，不碰 GeckoView 与扩展逻辑，因此调试不会引入卡顿。
 */
public final class DockConfig {
    private DockConfig() {}
    private static final String PREF = "ext_dock";

    public static final int DEF_RADIUS = 26;   // 圆角 dp
    public static final int DEF_BLUR = 60;     // 窗口背景模糊半径 px（Android 12+）
    public static final int DEF_ICON = 30;     // 展示框图标 dp
    public static final int DEF_DIM = 18;      // 遮罩浓度 %
    public static final int DEF_DOCK_RADIUS = 30;

    // 性能：展示框滚动 / 每次进菜单都会读一堆参数，SharedPreferences 走磁盘太频繁，
    // 这里做一层进程内缓存，set/reset 时同步失效。
    private static final java.util.Map<String, Object> sCache = new java.util.HashMap<>();
    private static SharedPreferences sp;

    private static SharedPreferences p(Context c) {
        if (sp == null) sp = c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
        return sp;
    }

    private static int gi(Context c, String k, int def) {
        String key = "i_" + k;
        Object v = sCache.get(key);
        if (v instanceof Integer) return (Integer) v;
        int n = p(c).getInt(k, def);   // 各 getter 自己 clamp，缓存不做范围限制
        sCache.put(key, n);
        return n;
    }

    private static boolean gb(Context c, String k, boolean def) {
        String key = "b_" + k;
        Object v = sCache.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        boolean b = p(c).getBoolean(k, def);
        sCache.put(key, b);
        return b;
    }

    public static int radius(Context c) { return clamp(gi(c, "radius", DEF_RADIUS), 8, 40); }
    public static int blur(Context c) { return clamp(gi(c, "blur", DEF_BLUR), 0, 120); }
    public static int icon(Context c) { return clamp(gi(c, "icon", DEF_ICON), 20, 48); }
    public static int dim(Context c) { return clamp(gi(c, "dim", DEF_DIM), 0, 45); }
    public static int dockRadius(Context c) { return radius(c) + 4; }
    public static boolean showAlias(Context c) { return gb(c, "alias", true); }
    public static boolean showBadge(Context c) { return gb(c, "badge", true); }

    public static void set(Context c, String key, int v) {
        p(c).edit().putInt(key, v).apply();
        synchronized (sCache) { sCache.put("i_" + key, v); }
    }
    public static void set(Context c, String key, boolean v) {
        p(c).edit().putBoolean(key, v).apply();
        synchronized (sCache) { sCache.put("b_" + key, v); }
    }
    public static void reset(Context c) {
        p(c).edit().clear().apply();
        synchronized (sCache) { sCache.clear(); }
    }

    public static String summary(Context c) {
        return "圆角 " + radius(c) + "dp · 模糊 " + blur(c) + "px\n"
                + "图标 " + icon(c) + "dp · 遮罩 " + dim(c) + "%\n"
                + "别名 " + (showAlias(c) ? "开" : "关")
                + " · 徽章 " + (showBadge(c) ? "开" : "关");
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
