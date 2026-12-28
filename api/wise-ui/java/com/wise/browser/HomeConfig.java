package com.wise.browser;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** 主页配置与页面生成：搜索引擎、6 列网址捷径、资讯卡片、夜间模式。 */
public final class HomeConfig {
    private static final String PREF = "home_config";

    private HomeConfig() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static JSONArray engines() {
        JSONArray a = new JSONArray();
        a.put(engine("Google", "https://www.google.com/search?q=%s"));   // 默认
        a.put(engine("百度", "https://www.baidu.com/s?wd=%s"));
        a.put(engine("Bing", "https://www.bing.com/search?q=%s"));
        a.put(engine("DuckDuckGo", "https://duckduckgo.com/?q=%s"));
        return a;
    }

    private static JSONObject engine(String name, String url) {
        try {
            return new JSONObject().put("name", name).put("url", url);
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    private static JSONArray defaultShortcuts() {
        // 与主页 HTML 的「收藏」栏一致；可用 wise/shortcuts.json 完全覆盖
        JSONArray a = new JSONArray();
        a.put(shortcut("百度", "https://www.baidu.com", "#4b8bff", null));
        a.put(shortcut("哔哩哔哩", "https://www.bilibili.com", "#ff96ba", null));
        a.put(shortcut("知乎", "https://www.zhihu.com", "#5b93ff", null));
        a.put(shortcut("GitHub", "https://github.com", "#4a505c", null));
        a.put(shortcut("微博", "https://weibo.com", "#ff9a6b", null));
        a.put(shortcut("淘宝", "https://www.taobao.com", "#ffb05c", null));
        a.put(shortcut("网易云", "https://music.163.com", "#ff7a7a", null));
        return a;
    }

    private static JSONObject shortcut(String name, String url, String color, String icon) {
        try {
            JSONObject o = new JSONObject().put("name", name).put("url", url).put("color", color);
            if (icon != null) o.put("icon", icon);
            return o;
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    public static JSONArray shortcuts(Context c) {
        // App 内编辑/添加/删除写进 prefs，优先级最高，保证长按编辑一定生效
        String s = prefs(c).getString("shortcuts", null);
        if (s != null) {
            try { return new JSONArray(s); } catch (JSONException ignored) {}
        }
        // 用户可在 下载/wise/shortcuts.json 自己定义捷径（首次模板）
        JSONArray custom = HomePage.shortcutsJson(c);
        if (custom != null) return custom;
        return defaultShortcuts();
    }

    /** 长按编辑：改名称 / 网址 / 颜色，写回本地列表后立即刷新主页。 */
    public static void updateShortcut(Context c, int index, String name, String url, String color) {
        JSONArray a = shortcuts(c);
        if (index < 0 || index >= a.length()) return;
        try {
            JSONObject o = a.optJSONObject(index);
            if (o == null) o = new JSONObject();
            if (name != null && !name.trim().isEmpty()) o.put("name", name.trim());
            if (url != null && !url.trim().isEmpty()) {
                String u = url.trim();
                if (!u.contains("://")) u = "https://" + u;
                o.put("url", u);
            }
            if (color != null && !color.trim().isEmpty()) o.put("color", color.trim());
            a.put(index, o);
            setShortcuts(c, a);
        } catch (JSONException ignored) {}
    }

    /** 放弃 App 内编辑，恢复 wise/shortcuts.json 或默认收藏。 */
    public static void resetShortcuts(Context c) {
        prefs(c).edit().remove("shortcuts").apply();
    }

    public static void setShortcuts(Context c, JSONArray a) {
        prefs(c).edit().putString("shortcuts", a.toString()).apply();
    }

    public static void addShortcut(Context c, String name, String url) {
        if (name == null || name.trim().isEmpty() || url == null || url.trim().isEmpty()) return;
        String u = url.trim();
        if (!u.contains("://")) u = "https://" + u;
        JSONArray a = shortcuts(c);
        String[] palette = {"#ff6900", "#4a90e2", "#7b8cff", "#e66000", "#2b963d", "#d0407a"};
        try {
            a.put(new JSONObject().put("name", name.trim())
                    .put("url", u).put("color", palette[a.length() % palette.length]));
            setShortcuts(c, a);
        } catch (JSONException ignored) {}
    }

    public static void removeShortcut(Context c, int index) {
        JSONArray a = shortcuts(c);
        if (index < 0 || index >= a.length()) return;
        JSONArray out = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            if (i != index) out.put(a.opt(i));
        }
        setShortcuts(c, out);
    }

    public static JSONObject card(Context c) {
        String s = prefs(c).getString("card", null);
        if (s != null) {
            try { return new JSONObject(s); } catch (JSONException ignored) {}
        }
        try {
            return new JSONObject().put("title", "资讯网址")
                    .put("subtitle", "输入网息，探索更多")
                    .put("url", "https://www.baidu.com");
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    public static int engineIndex(Context c) {
        return prefs(c).getInt("engine", 0);
    }

    public static void setEngineIndex(Context c, int i) {
        prefs(c).edit().putInt("engine", Math.max(0, Math.min(i, engines().length() - 1))).apply();
    }

    /** 四张预设背景：0=云海日出（默认）、1=水彩、2=深蓝星点、3=紫粉山水 */
    public static final String[] BG_NAMES = {"云海日出", "水彩晕染", "深蓝星点", "紫粉山水"};

    /** 主页实现方式：native=原生 View（秒开、不依赖 CSS）；html=可自定义 HTML+CSS */
    public static boolean isNativeHome(Context c) {
        return prefs(c).getBoolean("native_home", true);
    }

    public static void setNativeHome(Context c, boolean v) {
        prefs(c).edit().putBoolean("native_home", v).apply();
    }

    public static int bgIndex(Context c) {
        int i = prefs(c).getInt("bg_index", 0);
        return Math.max(0, Math.min(i, BG_NAMES.length - 1));
    }

    public static void setBgIndex(Context c, int i) {
        prefs(c).edit().putInt("bg_index", Math.max(0, Math.min(i, BG_NAMES.length - 1))).apply();
    }

    public static boolean isDark(Context c) {
        return prefs(c).getBoolean("dark", false);
    }

    public static void setDark(Context c, boolean dark) {
        prefs(c).edit().putBoolean("dark", dark).apply();
    }

    public static String configJson(Context c) {
        try {
            return new JSONObject()
                    .put("engines", engines())
                    .put("engineIndex", engineIndex(c))
                    .put("shortcuts", shortcuts(c))
                    .put("card", card(c))
                    .put("appIcon", appIconData(c))
                    .put("dark", isDark(c))
                    .toString();
        } catch (JSONException e) {
            return "{}";
        }
    }

    private static String sAppIcon;

    /** 主页由 data: URI 加载，图标必须内嵌，不能依赖相对路径；结果常驻内存避免重复 base64 编码。 */
    private static String appIconData(Context c) {
        if (sAppIcon != null) return sAppIcon;
        try (InputStream in = c.getAssets().open("home/icon_app.png")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            sAppIcon = "data:image/png;base64," +
                    android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP);
            return sAppIcon;
        } catch (Exception e) {
            return "";
        }
    }

    /** 读取 assets 里的主页模板并注入配置，返回可直接交给 GeckoSession.Loader 的 HTML。 */
    public static String homeHtml(Context c) {
        String cfg = configJson(c).replace("<", "\\u003c").replace("&", "\\u0026");
        try (InputStream in = c.getAssets().open("home/home.html")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8).replace("__CFG__", cfg);
        } catch (Exception e) {
            return "<html><body style='padding:40px;font-family:sans-serif'>主页模板读取失败：" + e + "</body></html>";
        }
    }
}
