package com.wise.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.text.TextUtils;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 下载管理：可路由到系统下载器、ADM、IDM，或每次询问。 */
public final class DownloadRouter {
    public static final String SYSTEM = "system";
    public static final String ADM = "adm";
    public static final String IDM = "idm";
    public static final String ASK = "ask";

    private static final String KEY = "downloader";
    // ADM / IDM 常见包名（免费版、付费版、旧版）
    private static final String[] ADM_PKGS = {"com.dv.adm", "com.dv.adm.pay", "com.dv.adm.old"};
    private static final String[] IDM_PKGS = {
            "idm.internet.download.manager", "idm.internet.download.manager.plus",
            "com.internet.download.manager"};

    private DownloadRouter() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("browser_data", Context.MODE_PRIVATE);
    }

    public static String mode(Context c) { return prefs(c).getString(KEY, SYSTEM); }

    public static void setMode(Context c, String m) { prefs(c).edit().putString(KEY, m).apply(); }

    public static String modeName(Context c) {
        switch (mode(c)) {
            case ADM: return "ADM";
            case IDM: return "IDM";
            case ASK: return "每次询问";
            default: return "内置下载器";
        }
    }

    public static String installedPackage(String[] pkgs, Context c) {
        for (String p : pkgs) {
            try {
                if (c.getPackageManager().getApplicationInfo(p, 0) != null) return p;
            } catch (Exception ignored) {}
        }
        return null;
    }

    /** 二级菜单：下载管理（Edge 风格卡片） */
    public static void showMenu(final Activity a, final String currentUrl) {
        final String url = TextUtils.isEmpty(currentUrl) ? "" : currentUrl;
        CharSequence[] items = {
                "查看下载任务",
                "默认下载器（当前：" + modeName(a) + "）",
                TextUtils.isEmpty(url) ? "下载链接…" : "下载当前页链接",
                TextUtils.isEmpty(url) ? "复制链接…" : "复制当前页链接",
                "用 ADM 打开当前链接",
                "用 IDM 打开当前链接"
        };
        EdgeSheet.list(a, "下载管理", items, w -> {
            switch (w) {
                case 0: showTasks(a); break;
                case 1: chooseMode(a, null); break;
                case 2:
                    if (url.isEmpty()) promptUrl(a); else route(a, url, null);
                    break;
                case 3:
                    if (url.isEmpty()) promptUrl(a); else copy(a, url);
                    break;
                case 4:
                    if (url.isEmpty()) promptUrl(a); else sendTo(a, url, ADM);
                    break;
                case 5:
                    if (url.isEmpty()) promptUrl(a); else sendTo(a, url, IDM);
                    break;
                default: break;
            }
        });
    }

    private static void promptUrl(final Activity a) {
        EdgeSheet.input(a, "输入下载链接", "https://example.com/file.zip", null,
                v -> route(a, v.trim(), null));
    }

    /** 供管理二级菜单直接打开「默认下载器」选择。 */
    public static void showDownloaderDialog(final Activity a, final Runnable onChanged) {
        chooseMode(a, onChanged);
    }

    private static void chooseMode(final Activity a, final Runnable onChanged) {
        String[] names = {"系统下载器", "ADM（Advanced Download Manager）",
                "IDM（Internet Download Manager）", "每次询问"};
        final String[] vals = {SYSTEM, ADM, IDM, ASK};
        int cur = 0;
        String m = mode(a);
        for (int i = 0; i < vals.length; i++) if (vals[i].equals(m)) cur = i;
        EdgeSheet.choice(a, "默认下载器", names, cur, w -> {
            setMode(a, vals[w]);
            Toast.makeText(a, "已设为 " + names[w], Toast.LENGTH_SHORT).show();
            if (onChanged != null) onChanged.run();
        });
    }

    /** 按当前设置分发下载；ASK 时弹选择框。data: 由脚本/扩展生成，直接解码落盘。 */
    public static void route(final Activity a, String url, String name) {
        if (TextUtils.isEmpty(url)) return;
        String low = url.toLowerCase();
        if (low.startsWith("data:")) { saveDataUri(a, url, name); return; }
        if (!low.startsWith("http://") && !low.startsWith("https://") && !low.startsWith("ftp://")) {
            Toast.makeText(a, "该链接类型暂不支持下载（" + low.split(":")[0] + "），请改用直链",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        final String m = mode(a);
        if (ASK.equals(m)) {
            String[] names = {"内置下载器（可见进度）", "ADM", "IDM", "仅复制链接"};
            EdgeSheet.list(a, "选择下载方式", names, w -> {
                switch (w) {
                    case 0: systemDownload(a, url, name); break;
                    case 1: sendTo(a, url, ADM); break;
                    case 2: sendTo(a, url, IDM); break;
                    case 3: copy(a, url); break;
                    default: break;
                }
            });
            return;
        }
        if (ADM.equals(m) || IDM.equals(m)) {
            if (!sendTo(a, url, m)) {
                Toast.makeText(a, (ADM.equals(m) ? "ADM" : "IDM")
                        + " 未安装，已改用内置下载器", Toast.LENGTH_SHORT).show();
                systemDownload(a, url, name);
            }
            return;
        }
        systemDownload(a, url, name);
    }

    /** 系统 DownloadManager */
    /** 默认下载器改为内置：自己下、自己记进度，App 内「下载管理」能看见文件和百分比。 */
    public static void systemDownload(Context c, String url, String name) {
        DownloadCenter.start(c, url, name);
        Toast.makeText(c, "已加入内置下载队列，可在「下载管理」查看进度", Toast.LENGTH_SHORT).show();
    }

    /**
     * 扩展 / GM_download 常见的 data: URI 下载：
     * data:[<mime>][;base64],<内容>。base64 与百分号编码都支持，落到公共 Download 目录。
     * DownloadManager 不接受 data:，所以这里自己解码写文件（上限 20MB，防内存炸）。
     */
    private static void saveDataUri(Context c, String url, String name) {
        try {
            int comma = url.indexOf(',');
            if (comma < 0) throw new IllegalArgumentException("data URI 缺少逗号");
            String head = url.substring(5, comma).toLowerCase();
            String body = url.substring(comma + 1);
            byte[] bytes;
            if (head.contains(";base64")) {
                bytes = android.util.Base64.decode(body, android.util.Base64.DEFAULT);
            } else {
                bytes = java.net.URLDecoder.decode(body, "UTF-8").getBytes("UTF-8");
            }
            if (bytes.length > 20 * 1024 * 1024) throw new IllegalArgumentException("文件超过 20MB");
            String mime = head.split(";")[0];
            String ext = "";
            if (mime.contains("pdf")) ext = ".pdf";
            else if (mime.contains("json")) ext = ".json";
            else if (mime.contains("png")) ext = ".png";
            else if (mime.contains("jpeg") || mime.contains("jpg")) ext = ".jpg";
            else if (mime.contains("text")) ext = ".txt";
            String out = TextUtils.isEmpty(name) ? "wise-" + System.currentTimeMillis() + ext : name;
            out = out.replace('/', '_').replace('\\', '_');
            File f = new File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), out);
            try (java.io.FileOutputStream fo = new java.io.FileOutputStream(f)) { fo.write(bytes); }
            Toast.makeText(c, "已保存 " + out + " 到下载目录", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(c, "data 下载失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private static String guessName(String url) {
        String s = url.substring(url.lastIndexOf('/') + 1);
        int q = s.indexOf('?');
        if (q > 0) s = s.substring(0, q);
        return TextUtils.isEmpty(s) ? "wise-download" : s;
    }

    /** 把链接交给 ADM / IDM；返回 false 表示没装或启动失败。 */
    public static boolean sendTo(Context c, String url, String which) {
        String[] pkgs = ADM.equals(which) ? ADM_PKGS : IDM_PKGS;
        String pkg = installedPackage(pkgs, c);
        if (pkg == null) return false;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.setPackage(pkg);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            List<ResolveInfo> rs = c.getPackageManager().queryIntentActivities(i, 0);
            if (rs != null && !rs.isEmpty()) { c.startActivity(i); return true; }
            // 部分版本只接受分享文本
            Intent s = new Intent(Intent.ACTION_SEND);
            s.setType("text/plain");
            s.setPackage(pkg);
            s.putExtra(Intent.EXTRA_TEXT, url);
            s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (c.getPackageManager().queryIntentActivities(s, 0).isEmpty()) {
                Intent launch = c.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(launch);
                    copy(c, url);
                    Toast.makeText(c, "链接已复制，请在 " + (ADM.equals(which) ? "ADM" : "IDM")
                            + " 中粘贴", Toast.LENGTH_SHORT).show();
                    return true;
                }
                return false;
            }
            c.startActivity(s);
            return true;
        } catch (Exception e) { return false; }
    }

    /** 打开下载任务列表：系统下载记录，或已设置的 ADM/IDM 主界面。 */
    public static void showTasks(final Activity a) {
        String m = mode(a);
        if (ADM.equals(m) || IDM.equals(m)) {
            String[] pkgs = ADM.equals(m) ? ADM_PKGS : IDM_PKGS;
            String pkg = installedPackage(pkgs, a);
            if (pkg != null) {
                Intent launch = a.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) { a.startActivity(launch); return; }
            }
        }
        try {
            DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
            DownloadManager.Query q = new DownloadManager.Query();
            q.setFilterByStatus(DownloadManager.STATUS_RUNNING
                    | DownloadManager.STATUS_PAUSED | DownloadManager.STATUS_PENDING
                    | DownloadManager.STATUS_SUCCESSFUL | DownloadManager.STATUS_FAILED);
            Cursor cur = dm.query(q);
            if (cur == null) { openSystemDownloads(a); return; }
            final List<String> labels = new ArrayList<>();
            final List<Long> ids = new ArrayList<>();
            try {
                while (cur.moveToNext() && labels.size() < 40) {
                    long id = cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
                    String title = cur.getString(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));
                    int st = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    String status;
                    switch (st) {
                        case DownloadManager.STATUS_SUCCESSFUL: status = "已完成"; break;
                        case DownloadManager.STATUS_FAILED: status = "失败"; break;
                        case DownloadManager.STATUS_PAUSED: status = "已暂停"; break;
                        case DownloadManager.STATUS_PENDING: status = "等待中"; break;
                        default: status = "下载中"; break;
                    }
                    labels.add((TextUtils.isEmpty(title) ? "任务 " + id : title) + " · " + status);
                    ids.add(id);
                }
            } finally { cur.close(); }
            if (labels.isEmpty()) { openSystemDownloads(a); return; }
            EdgeSheet.list(a, "系统下载任务", labels.toArray(new String[0]), w -> {
                try {
                    Intent i = new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);
                    i.putExtra(DownloadManager.EXTRA_DOWNLOAD_ID, ids.get(w));
                    a.startActivity(i);
                } catch (Exception e) { openSystemDownloads(a); }
            }, "打开系统下载器", () -> openSystemDownloads(a));
        } catch (Exception e) { openSystemDownloads(a); }
    }

    public static void openSystemDownloads(Context c) {
        try {
            Intent i = new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(c, "打不开系统下载列表", Toast.LENGTH_SHORT).show();
        }
    }

    private static void copy(Context c, String url) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("wise-link", url));
            Toast.makeText(c, "链接已复制", Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {}
    }
}
