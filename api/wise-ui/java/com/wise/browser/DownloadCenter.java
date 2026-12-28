package com.wise.browser;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 内置下载管理器：自己起线程下载到公共 Download 目录，记录文件、字节数、进度、状态。
 *
 * 之前只调系统 DownloadManager.enqueue()，App 里看不到进度也列不全文件；
 * 这个类是纯 Java + 原生 View 列表，不依赖 GeckoSession，也不会白屏。
 * 下载在后台线程跑，进度回调合并到主线程（80ms 节流），面板按需读取快照。
 */
public final class DownloadCenter {
    private DownloadCenter() {}

    public static final int RUNNING = 0, DONE = 1, FAILED = 2;

    public static final class Entry {
        public final long id;
        public String name, url, path;
        public long total, loaded;
        public int state;
        public String error = "";
        Entry(long id, String name, String url) {
            this.id = id; this.name = name; this.url = url; this.state = RUNNING;
        }
        public int progress() {
            if (state == DONE) return 100;
            if (total <= 0) return 0;
            return (int) Math.min(99, loaded * 100 / total);
        }
        public String sizeText() {
            if (total > 0) return fmt(loaded) + " / " + fmt(total);
            return fmt(loaded);
        }
        public String stateText() {
            switch (state) {
                case DONE: return "已完成";
                case FAILED: return "失败：" + error;
                default: return "下载中 " + progress() + "%";
            }
        }
    }

    private static final List<Entry> sEntries = Collections.synchronizedList(new ArrayList<Entry>());
    private static final AtomicLong sSeq = new AtomicLong(1);
    private static final Handler sUi = new Handler(Looper.getMainLooper());
    private static final java.util.Map<Long, Runnable> sWatchers =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile Runnable sOnChange;

    /** 面板注册一个轻量回调：状态变化时就地刷新列表（不重建 Activity）。 */
    public static void setOnChange(Runnable r) { sOnChange = r; }

    public static List<Entry> all() {
        synchronized (sEntries) { return new ArrayList<>(sEntries); }
    }

    public static File dir() {
        return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
    }

    public static Entry find(long id) {
        synchronized (sEntries) { for (Entry e : sEntries) if (e.id == id) return e; }
        return null;
    }

    /** 从 Content-Disposition 或 URL 推断一个带正确后缀的文件名。 */
    public static String guessName(String url, String disposition) {
        String name = null;
        if (!TextUtils.isEmpty(disposition)) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("filename\\*?=\\s*(?:UTF-8''|\")?([^\";]+)\"?",
                            java.util.regex.Pattern.CASE_INSENSITIVE).matcher(disposition);
            if (m.find()) {
                try { name = URLDecoder.decode(m.group(1).trim(), "UTF-8"); }
                catch (Exception ignored) { name = m.group(1).trim(); }
            }
        }
        if (TextUtils.isEmpty(name) && !TextUtils.isEmpty(url)) {
            String tail = url;
            int q = tail.indexOf('?');
            if (q > 0) tail = tail.substring(0, q);
            int s = tail.lastIndexOf('/');
            if (s >= 0) tail = tail.substring(s + 1);
            try { name = URLDecoder.decode(tail, "UTF-8"); } catch (Exception ignored) { name = tail; }
        }
        if (TextUtils.isEmpty(name)) name = "wise-download-" + System.currentTimeMillis();
        name = name.replace('/', '_').replace('\\', '_').replace(':', '_');
        // AMO 的 xpi 常带 -fx+an 之类标记，后缀必须保留，否则扩展装不了
        String low = name.toLowerCase(Locale.ROOT);
        if (!low.endsWith(".xpi") && !low.endsWith(".zip") && !low.endsWith(".js")
                && !low.endsWith(".json") && !low.endsWith(".apk") && !low.endsWith(".txt")
                && !low.endsWith(".png") && !low.endsWith(".jpg") && !low.endsWith(".mp4")) {
            if (!TextUtils.isEmpty(url) && url.toLowerCase(Locale.ROOT).contains(".xpi")) name += ".xpi";
        }
        return name;
    }

    /** 启动一个 http(s) 下载；返回条目 id。 */
    public static long start(Context c, String url, String name) {
        if (TextUtils.isEmpty(url)) return -1;
        final Entry e = new Entry(sSeq.getAndIncrement(),
                guessName(url, null), url);
        if (!TextUtils.isEmpty(name)) e.name = name.replace('/', '_').replace('\\', '_');
        sEntries.add(0, e);
        notifyChange();
        new Thread(() -> run(c.getApplicationContext(), e), "wise-dl-" + e.id).start();
        return e.id;
    }

    /** 把已经读到的字节流登记为一条已完成任务（网页 <a download> / blob 导出走这条）。 */
    public static long registerBytes(String url, String name, File f, long size, boolean ok, String err) {
        Entry e = new Entry(sSeq.getAndIncrement(), guessName(url, null), url);
        if (!TextUtils.isEmpty(name)) e.name = name.replace('/', '_').replace('\\', '_');
        e.path = f == null ? "" : f.getAbsolutePath();
        e.loaded = size; e.total = size;
        e.state = ok ? DONE : FAILED;
        e.error = err == null ? "" : err;
        sEntries.add(0, e);
        notifyChange();
        return e.id;
    }

    private static void run(Context c, Entry e) {
        File dir = dir();
        if (!dir.exists()) dir.mkdirs();
        File f = new File(dir, e.name);
        e.path = f.getAbsolutePath();
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(e.url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "wise-browser/1.0 (Android)");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code);
            e.total = conn.getContentLengthLong();
            String disp = conn.getHeaderField("Content-Disposition");
            if (!TextUtils.isEmpty(disp)) {
                String n = guessName(e.url, disp);
                if (n.endsWith(".xpi") || n.endsWith(".zip")) {
                    e.name = n;
                    f = new File(dir, e.name);
                    e.path = f.getAbsolutePath();
                }
            }
            try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(f)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    e.loaded += n;
                    scheduleProgress(e.id);
                }
            }
            e.state = DONE;
        } catch (Exception ex) {
            e.state = FAILED;
            e.error = ex.getMessage() == null ? "下载失败" : ex.getMessage();
        } finally {
            if (conn != null) conn.disconnect();
            Runnable pendingWatcher = sWatchers.remove(e.id);
            if (pendingWatcher != null) sUi.removeCallbacks(pendingWatcher);
            notifyChange();
            // AMO 的 .xpi 下载完立即交给扩展安装，不再留下一个「奇怪的没后缀文件」
            if (e.state == DONE && e.name.toLowerCase(Locale.ROOT).endsWith(".xpi")) {
                final File installedFile = f;   // f 可能被 Content-Disposition 重新赋值，lambda 只认 effectively-final
                sUi.post(() -> {
                    if (sInstallXpi != null) sInstallXpi.onXpi(installedFile);
                });
            }
        }
    }

    private static void scheduleProgress(long id) {
        Runnable r = sWatchers.get(id);
        if (r != null) return;
        r = () -> { sWatchers.remove(id); notifyChange(); };
        sWatchers.put(id, r);
        sUi.postDelayed(r, 80);
    }

    private static void notifyChange() {
        sUi.post(() -> { if (sOnChange != null) sOnChange.run(); });
    }

    public interface XpiSink { void onXpi(File f); }
    private static volatile XpiSink sInstallXpi;
    public static void setXpiSink(XpiSink s) { sInstallXpi = s; }

    /** 面板里点条目：已完成的用系统查看器打开。 */
    public static void open(Activity a, Entry e) {
        if (e == null || TextUtils.isEmpty(e.path)) return;
        File f = new File(e.path);
        if (!f.exists()) { android.widget.Toast.makeText(a, "文件已不存在",
                android.widget.Toast.LENGTH_SHORT).show(); return; }
        try {
            String ext = e.name.toLowerCase(Locale.ROOT);
            String mime = ext.endsWith(".xpi") || ext.endsWith(".zip") ? "application/zip"
                    : ext.endsWith(".js") || ext.endsWith(".json") ? "text/plain" : "*/*";
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.fromFile(f), mime);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(i);
        } catch (Exception ex) {
            android.widget.Toast.makeText(a, "没有能打开此文件的应用",
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    public static void remove(long id) {
        synchronized (sEntries) {
            for (int i = 0; i < sEntries.size(); i++) if (sEntries.get(i).id == id) {
                sEntries.remove(i); break;
            }
        }
        notifyChange();
    }

    public static void clearDone() {
        synchronized (sEntries) {
            for (int i = sEntries.size() - 1; i >= 0; i--)
                if (sEntries.get(i).state != RUNNING) sEntries.remove(i);
        }
        notifyChange();
    }

    public static JSONArray snapshot() {
        JSONArray a = new JSONArray();
        for (Entry e : all()) {
            try {
                JSONObject o = new JSONObject();
                o.put("id", e.id); o.put("name", e.name); o.put("url", e.url);
                o.put("path", e.path); o.put("loaded", e.loaded); o.put("total", e.total);
                o.put("state", e.state); o.put("progress", e.progress());
                o.put("size", e.sizeText()); o.put("status", e.stateText());
                a.put(o);
            } catch (Exception ignored) {}
        }
        return a;
    }

    private static String fmt(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KB", b / 1024f);
        return String.format(Locale.ROOT, "%.1f MB", b / 1024f / 1024f);
    }
}
