package com.wise.browser;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Environment;
import android.util.Base64;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 可自定义页面资源管理。
 *
 * 用户编辑源目录（优先 Download/wise，可读时覆盖专属目录同名文件）：
 *   home.css / home.html / shortcuts.json / background.jpg
 *
 * 关键：CSS 与背景图必须【内联】进 HTML 的 <style> 与 --gb-bg 变量，然后写成
 * getExternalFilesDir(null)/wise_view/ 下的独立文件，以 file:// 加载。
 * Gecko 对 file:// 文档启用 security.fileuri.strict_origin_policy，会拒绝外部 CSS/图片
 * 子资源，也会拦掉 yb:// 自定义协议跳转 —— 所以页面动作改走 document.title 的
 * YBACTION: 前缀通道（ContentDelegate.onTitleChange），不依赖 scheme 导航。
 */
public final class HomePage {
    private static final String TAG = "HomePage";
    private static final String SRC = "wise";
    private static final String VIEW = "wise_view";

    // 背景 base64 结果按「预设索引 + 自定义图修改时间」缓存，切页不重复编码
    private static String sBgData, sBgKey;

    private HomePage() {}

    public static File dir(Context c) {
        File base = c.getExternalFilesDir(null);
        if (base == null) base = c.getFilesDir();
        File d = new File(base, SRC);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File viewDir(Context c) {
        File base = c.getExternalFilesDir(null);
        if (base == null) base = c.getFilesDir();
        File d = new File(base, VIEW);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File publicDir() {
        try {
            return new File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), SRC);
        } catch (Exception e) { return null; }
    }

    public static String editablePath(Context c) {
        File pub = publicDir();
        return (pub != null && pub.isDirectory() && pub.canRead())
                ? pub.getAbsolutePath() : dir(c).getAbsolutePath();
    }

    private static File find(Context c, String... names) {
        File pub = publicDir(), own = dir(c);
        for (String n : names) {
            if (pub != null) {
                File f = new File(pub, n);
                if (f.isFile() && f.canRead()) return f;
            }
            File f2 = new File(own, n);
            if (f2.isFile() && f2.canRead()) return f2;
        }
        return null;
    }

    public static void ensureTemplates(Context c) {
        String[] files = {"home.css", "home.html"};
        for (String n : files) {
            File dst = new File(dir(c), n);
            if (dst.exists()) continue;
            copy(c.getAssets(), "home/" + n, dst);
        }
    }

    private static boolean copy(android.content.res.AssetManager am, String asset, File dst) {
        try (InputStream in = am.open(asset); FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return true;
        } catch (Exception e) { Log.w(TAG, "复制失败 " + asset, e); return false; }
    }

    private static void writeText(File f, String s) {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(s.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { Log.w(TAG, "写入失败 " + f.getName(), e); }
    }

    private static String readText(File f) {
        try (InputStream in = new java.io.FileInputStream(f)) { return readAll(in); }
        catch (Exception e) { return ""; }
    }

    private static String asset(Context c, String name) {
        try (InputStream in = c.getAssets().open("home/" + name)) { return readAll(in); }
        catch (Exception e) { return ""; }
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static byte[] readAllBytes(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static int statusBarHeight(Context c) {
        int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? c.getResources().getDimensionPixelSize(id) : 24;
    }

    private static String fileKey(File f) {
        return f == null ? "-" : (f.getAbsolutePath() + ":" + f.lastModified() + ":" + f.length());
    }

    /** 当前背景：自定义图或四张预设之一，压缩后内联成 data URI（只此一张）。 */
    private static String backgroundCss(Context c) {
        File custom = find(c, "background.jpg", "background.png", "background.webp");
        int index = HomeConfig.bgIndex(c);
        String key = fileKey(custom) + "|" + index;
        if (key.equals(sBgKey) && sBgData != null) return sBgData;
        String result = "none";
        try {
            byte[] bytes;
            if (custom != null) {
                // 自定义图先降采样再压，避免超大图撑爆页面
                BitmapFactory.Options opt = new BitmapFactory.Options();
                opt.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(custom.getAbsolutePath(), opt);
                int w = opt.outWidth, h = opt.outHeight;
                if (w > 0 && h > 0) {
                    int sample = 1;
                    while (w / sample > 720 || h / sample > 720) sample *= 2;
                    BitmapFactory.Options opt2 = new BitmapFactory.Options();
                    opt2.inSampleSize = sample;
                    Bitmap bmp = BitmapFactory.decodeFile(custom.getAbsolutePath(), opt2);
                    if (bmp != null) {
                        ByteArrayOutputStream bo = new ByteArrayOutputStream();
                        bmp.compress(Bitmap.CompressFormat.JPEG, 72, bo);
                        bmp.recycle();
                        bytes = bo.toByteArray();
                    } else bytes = null;
                } else bytes = null;
            } else {
                try (InputStream in = c.getAssets().open("home/bg" + (index + 1) + ".jpg")) {
                    bytes = readAllBytes(in);
                }
            }
            if (bytes != null && bytes.length > 0) {
                result = "url(\"data:image/jpeg;base64,"
                        + Base64.encodeToString(bytes, Base64.NO_WRAP) + "\")";
            }
        } catch (Exception e) { Log.w(TAG, "背景处理失败", e); }
        sBgKey = key; sBgData = result;
        return result;
    }

    public static boolean saveBackground(Context c, InputStream src) {
        try {
            byte[] bytes = readAllBytes(src);
            BitmapFactory.Options opt = new BitmapFactory.Options();
            opt.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opt);
            int w = opt.outWidth, h = opt.outHeight;
            if (w <= 0 || h <= 0) return false;
            int sample = 1;
            while (w / sample > 1600 || h / sample > 1600) sample *= 2;
            BitmapFactory.Options opt2 = new BitmapFactory.Options();
            opt2.inSampleSize = sample;
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opt2);
            if (bmp == null) return false;
            try (FileOutputStream out = new FileOutputStream(new File(dir(c), "background.jpg"))) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, out);
            }
            bmp.recycle();
            sBgKey = null;
            return true;
        } catch (Exception e) { Log.w(TAG, "保存背景失败", e); return false; }
    }

    public static boolean clearBackground(Context c) {
        String[] ns = {"background.jpg", "background.png", "background.webp"};
        File pub = publicDir();
        if (pub != null) for (String n : ns) { File f = new File(pub, n); if (f.exists()) f.delete(); }
        for (String n : ns) { File f = new File(dir(c), n); if (f.exists()) f.delete(); }
        sBgKey = null;
        return true;
    }

    public static JSONArray shortcutsJson(Context c) {
        File f = find(c, "shortcuts.json");
        if (f == null) return null;
        try { return new JSONArray(readText(f)); }
        catch (Exception e) { Log.w(TAG, "shortcuts.json 解析失败", e); return null; }
    }

    private static JSONObject config(Context c, int tabCount) {
        JSONObject o;
        try {
            o = new JSONObject(HomeConfig.configJson(c));
            o.put("appName", "wise浏览器");
            o.put("tabCount", tabCount);
            o.put("bgIndex", HomeConfig.bgIndex(c));
            o.put("bgNames", new JSONArray(java.util.Arrays.asList(HomeConfig.BG_NAMES)));
            o.put("homeStyle", HomeConfig.isNativeHome(c) ? "原生" : "HTML·CSS");
            o.put("downloader", DownloadRouter.modeName(c));
            JSONArray es = HomeConfig.engines();
            JSONObject e = es.optJSONObject(HomeConfig.engineIndex(c));
            o.put("engineName", e == null ? "Google" : e.optString("name"));
        } catch (Exception e) { o = new JSONObject(); }
        return o;
    }

    private static String safeCfg(JSONObject o) {
        return o.toString().replace("<", "\\u003c").replace("&", "\\u0026");
    }

    /** 主页：CSS 内联进 <style>，返回 file:// 地址。 */
    public static String renderHome(Context c, int tabCount) {
        File htmlSrc = find(c, "home.html");
        String tpl = htmlSrc != null ? readText(htmlSrc) : asset(c, "home.html");
        if (tpl.isEmpty()) tpl = asset(c, "home.html");
        File cssSrc = find(c, "home.css");
        String css = cssSrc != null ? readText(cssSrc) : asset(c, "home.css");
        // 沉浸式状态栏：内容整体下移 statusBarHeight，且强制隐藏 HTML 里画的假状态栏
        String style = ":root{--gb-bg:" + backgroundCss(c)
                + ";--gb-status:" + statusBarHeight(c) + "px;}\n" + css
                + "\n.phone{padding-top:var(--gb-status,0px) !important;}"
                + "\n.statusbar{display:none !important;}\n";
        String out = tpl.replace("/*__CUSTOM_CSS__*/", style)
                .replace("__CFG__", safeCfg(config(c, tabCount)));
        File index = new File(viewDir(c), "index.html");
        writeText(index, out);
        return android.net.Uri.fromFile(index).toString();
    }

    /** 极小兜底页：file:// 万一被系统拒绝时用，保证绝不纯白。 */
    public static String fallbackHtml(Context c, int tabCount) {
        return "<!doctype html><html lang='zh-CN'><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<title>WISE</title><style>"
                + "body{margin:0;padding:40px 20px;font-family:sans-serif;background:#f7f8fa;color:#111}"
                + "h1{font-size:30px;letter-spacing:.2em;text-align:center}"
                + "form{display:flex;margin:30px 0;padding:0 14px;height:50px;background:#fff;"
                + "border:1px solid #ddd;border-radius:25px;align-items:center}"
                + "input{flex:1;border:0;outline:0;font-size:16px;background:transparent}"
                + "button{border:0;background:#5b7cfa;color:#fff;border-radius:20px;padding:8px 16px}"
                + "p{text-align:center;color:#888;font-size:13px;line-height:1.8}"
                + "</style></head><body>"
                + "<h1>WISE</h1>"
                + "<form onsubmit=\"location.href='yb://search?url='+encodeURIComponent(document.getElementById('q').value);return false\">"
                + "<input id='q' placeholder='搜索或输入网址'><button>前往</button></form>"
                + "<p>已启用简化主页（完整主页加载失败）<br>用底部菜单 → 设置 → 自定义主页与背景 → 重新载入主页 可重试<br>"
                + "默认搜索：Google</p></body></html>";
    }
}
