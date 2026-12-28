package com.wise.browser;

import android.app.DownloadManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 纯原生二级面板：管理 / 设置 / 书签历史 / 下载 / 搜索引擎。
 *
 * 不加载任何 HTML、不碰 GeckoSession —— 之前的面板走 Loader.data(file://) 加载大段
 * HTML，在部分设备上失败后原生顶栏底栏又被隐藏，就成了「纯白且没有任何可点入口」。
 * 这里只是一个普通 Android View，首帧就有返回栏和列表，不可能白屏。
 *
 * 样式对齐脚本面板（menu.css 的 Via 风格）：白底、蓝色分组标题、细线分隔、
 * 行右侧显示当前值。所有行点击通过 Callback.onAction 交回 MainActivity 复用既有逻辑。
 */
public final class NativePanel extends FrameLayout {

    public interface Callback {
        void onBack();
        void onHome();
        void onAction(String action);
    }

    // 统一设计令牌：与内置扩展页面内浮层、菜单面板同一套色值（UiKit）
    private static final int INK = UiKit.INK;
    private static final int SUB = UiKit.SUB;
    private static final int BLUE = UiKit.BLUE;
    private static final int LINE = UiKit.LINE;
    private static final int PAGE = UiKit.PAGE;
    private static final int DARK_INK = UiKit.DARK_INK;
    private static final int DARK_SUB = UiKit.DARK_SUB;
    private static final int DARK_LINE = UiKit.DARK_LINE;
    private static final int DARK_PAGE = UiKit.DARK_PAGE;

    private static final int MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP_CONTENT = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Callback cb;
    private final LinearLayout list;
    private final TextView title;
    private final LinearLayout shell;
    private final ScrollView scroll;

    private int fg, sub, line;
    private String type = "menu";

    public NativePanel(Context c, Callback cb) {
        super(c);
        this.cb = cb;
        setLayoutParams(new ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT));

        shell = new LinearLayout(c);
        shell.setOrientation(LinearLayout.VERTICAL);
        addView(shell, new LayoutParams(MATCH_PARENT, MATCH_PARENT));

        // 顶部栏：← 标题 主页
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(18), 0, dp(18), 0);
        bar.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, dp(56)));
        TextView back = new TextView(c);
        back.setText("←");
        back.setTextSize(24);
        back.setTextColor(INK);
        back.setLayoutParams(new LinearLayout.LayoutParams(dp(44), WRAP_CONTENT));
        back.setOnClickListener(v -> cb.onBack());
        bar.addView(back);
        title = new TextView(c);
        title.setText("管理");
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(INK);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        bar.addView(title);
        TextView home = new TextView(c);
        home.setText("主页");
        home.setTextSize(15);
        home.setTextColor(INK);
        home.setPadding(dp(14), dp(8), dp(6), dp(8));
        home.setOnClickListener(v -> cb.onHome());
        bar.addView(home);
        shell.addView(bar);
        shell.addView(divider(c));

        scroll = new ScrollView(c);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        scroll.setFillViewport(true);
        list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        shell.addView(scroll);
    }

    /** 显示指定类型的面板，每次都重新构造列表，保证状态值是最新的。 */
    public void show(Context c, String panelType) { show(c, panelType, false); }

    /**
     * keepScroll=true 用于「就地刷新」（开关、扩展状态回调、装完东西后的重绘）：
     * 重建列表后恢复原来的滚动位置。之前无论什么情况都 scrollTo(0,0)，
     * 而 AddonManagerDelegate 会接连触发重绘，用户往下翻就被拉回顶部。
     * keepScroll=false 为用户主动进入新面板，回到顶部。
     */
    public void show(Context c, String panelType, boolean keepScroll) {
        String next = panelType == null ? "menu" : panelType;
        int saved = (keepScroll && next.equals(type)) ? scroll.getScrollY() : 0;
        this.type = next;
        boolean dark = HomeConfig.isDark(c);
        fg = dark ? DARK_INK : INK;
        sub = dark ? DARK_SUB : SUB;
        line = dark ? DARK_LINE : LINE;
        shell.setBackgroundColor(dark ? DARK_PAGE : PAGE);
        scroll.setBackgroundColor(dark ? DARK_PAGE : PAGE);
        title.setTextColor(fg);
        ((TextView) ((LinearLayout) shell.getChildAt(0)).getChildAt(0)).setTextColor(fg);
        ((TextView) ((LinearLayout) shell.getChildAt(0)).getChildAt(2)).setTextColor(fg);
        ((View) shell.getChildAt(1)).setBackgroundColor(line);
        title.setText(panelTitle(type));

        list.removeAllViews();
        build(c, type);
        final int y = saved;
        // 内容高度在 post 之后才测完，二次 post 确保不被 clamp 回 0
        scroll.post(() -> {
            scroll.scrollTo(0, y);
            if (y > 0) scroll.post(() -> scroll.scrollTo(0, y));
        });
    }

    public String type() { return type; }

    private static String panelTitle(String t) {
        switch (t) {
            case "bookmarks": return "书签 / 历史";
            case "history": return "历史记录";
            case "downloads": return "下载管理";
            case "settings": return "设置";
            case "engine": return "默认搜索引擎";
            default: return "管理";
        }
    }

    private void build(Context c, String t) {
        switch (t) {
            case "bookmarks": buildBookmarks(c); break;
            case "history": buildHistory(c); break;
            case "downloads": buildDownloads(c); break;
            case "settings": buildSettings(c); break;
            case "engine": buildEngine(c); break;
            default: buildMenu(c); break;
        }
    }

    /* ---------------- 管理 ---------------- */

    private void buildMenu(Context c) {
        group("主页收藏");
        JSONArray sc = HomeConfig.shortcuts(c);
        if (sc.length() == 0) row("还没有收藏", "", "", "", false, null);
        for (int i = 0; i < sc.length(); i++) {
            JSONObject o = sc.optJSONObject(i);
            if (o == null) continue;
            row(o.optString("name", "?"), o.optString("url"),
                    "menu:open?url=" + enc(o.optString("url")), "", false,
                    "menu:editshortcut?i=" + i);
        }
        row("＋ 添加收藏", "", "menu:addshortcut", "", true, null);
        row("恢复默认收藏", "放弃 App 内编辑，回到 shortcuts.json / 默认列表",
                "menu:resetshortcuts", "", false, null);

        group("书签与下载");
        row("书签 / 历史", "", "panel:page?type=bookmarks", "", false, null);
        row("历史记录", "", "panel:page?type=history", "", false, null);
        row("添加书签到当前页", "", "menu:addbookmark", "", false, null);
        row("下载管理", "", "panel:page?type=downloads", DownloadRouter.modeName(c), false, null);
        row("默认下载器", "", "menu:downloader", DownloadRouter.modeName(c), false, null);

        group("浏览器设置");
        JSONArray es = HomeConfig.engines();
        JSONObject e = es.optJSONObject(HomeConfig.engineIndex(c));
        row("默认搜索引擎", "", "panel:page?type=engine",
                e == null ? "Google" : e.optString("name"), false, null);
        row("主页样式", "", "menu:homestyle",
                HomeConfig.isNativeHome(c) ? "原生" : "HTML·CSS", false, null);
        row("自定义主页与背景", "", "menu:skin",
                HomeConfig.BG_NAMES[HomeConfig.bgIndex(c)], false, null);
        row("夜间模式", "", "menu:night",
                HomeConfig.isDark(c) ? "已开启" : "已关闭", false, null);

        group("扩展与关于");
        row("扩展管理", "安装 / 启停 / 更新 / 卸载", "menu:extensions", "", false, null);
        row("拓展诊断", "", "menu:diag", "", false, null);
        row("内核设置", "扩展权限 / about:config", "menu:kernel", "", false, null);
        row("更多设置", "", "panel:page?type=settings", "", false, null);
        row("关于 wise浏览器", "", "menu:about", "", false, null);
        row("退出", "", "menu:exit", "", false, null);
        tip("主页里长按任意收藏图标也能直接编辑。");
    }

    /* ---------------- 书签 / 历史 ---------------- */

    private void buildBookmarks(Context c) {
        group("书签");
        JSONArray bm = readArray(c, "bookmarks");
        if (bm.length() == 0) row("还没有书签", "", "", "", false, null);
        for (int i = 0; i < bm.length() && i < 60; i++) {
            JSONObject o = bm.optJSONObject(i);
            if (o != null) urlRow(o, "", "");
        }
        row("＋ 添加书签到当前页", "", "menu:addbookmark", "", true, null);
        group("历史记录");
        JSONArray h = readArray(c, "history");
        if (h.length() == 0) row("还没有历史记录", "", "", "", false, null);
        for (int i = 0; i < h.length() && i < 60; i++) {
            JSONObject o = h.optJSONObject(i);
            if (o != null) urlRow(o, "", "");
        }
        row("查看全部历史", "", "panel:page?type=history", "", true, null);
        tip("点条目即可打开对应网址。");
    }

    private void buildHistory(Context c) {
        group("最近访问");
        JSONArray h = readArray(c, "history");
        if (h.length() == 0) row("还没有历史记录", "", "", "", false, null);
        for (int i = 0; i < h.length() && i < 100; i++) {
            JSONObject o = h.optJSONObject(i);
            if (o != null) urlRow(o, "", "");
        }
        group("操作");
        row("清除历史记录", "", "panel:clearhistory", "", true, null);
        tip("点条目即可重新打开。");
    }

    private void urlRow(JSONObject o, String action, String value) {
        String url = o.optString("url");
        String a = TextUtils.isEmpty(action)
                ? "panel:open?url=" + enc(url) : action;
        row(o.optString("title", "未命名"), url, a, value, false, null);
    }

    /* ---------------- 下载 ---------------- */

    private void buildDownloads(Context c) {
        group("内置下载（可见进度）");
        JSONArray items = DownloadCenter.snapshot();
        if (items.length() == 0) {
            row("还没有下载任务", "网页下载 / AMO 扩展 / 脚本都会出现在这里", "", "", false, null);
        }
        for (int i = 0; i < items.length(); i++) {
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            final long id = o.optLong("id");
            String name = o.optString("name");
            int state = o.optInt("state");
            int prog = o.optInt("progress");
            String status = o.optString("status");
            String size = o.optString("size");
            String path = o.optString("path");
            row(name, size, "panel:dlopen?id=" + id, status, false,
                    "panel:dldel?id=" + id);
            // 原生水平进度条：运行中显示百分比，完成/失败不占位
            if (state == DownloadCenter.RUNNING) {
                android.widget.ProgressBar bar = new android.widget.ProgressBar(c, null,
                        android.R.attr.progressBarStyleHorizontal);
                bar.setMax(100);
                bar.setProgress(prog);
                android.widget.LinearLayout.LayoutParams lp =
                        new android.widget.LinearLayout.LayoutParams(MATCH_PARENT, dp(4));
                lp.leftMargin = dp(4); lp.rightMargin = dp(4);
                lp.bottomMargin = dp(10);
                bar.setLayoutParams(lp);
                list.addView(bar);
            }
            if (!path.isEmpty() && name.toLowerCase().endsWith(".xpi")) {
                row("  安装此扩展", "从 AMO 下载的 .xpi", "panel:dlinstall?id=" + id,
                        "", true, null);
            }
        }
        row("清除已完成 / 失败任务", "", "panel:dlclear", "", false, null);
        tip("默认下载器已改为内置：自己下、自己记进度，文件落在公共 Download 目录。\n"
                + "点任务可打开，点 ✎ 删除。AMO 的 .xpi 下完会自动安装，也可手动点「安装此扩展」。");

        group("系统下载器记录");
        row("打开系统下载器", "查看旧任务 / 通知栏下载", "panel:systemdownloads", "", false, null);
        row("下载当前页链接", "", "panel:downloadcurrent", "", false, null);
        tip("ADM / IDM 仍可在「默认下载器」里切换；它们不受内置进度面板管理。");
    }

    /* ---------------- 设置 / 引擎 ---------------- */

    private void buildSettings(Context c) {
        group("浏览器");
        JSONArray es = HomeConfig.engines();
        JSONObject e = es.optJSONObject(HomeConfig.engineIndex(c));
        row("默认搜索引擎", "点此选择引擎", "panel:page?type=engine",
                e == null ? "Google" : e.optString("name"), false, null);
        row("主页样式", "原生秒开 / HTML + CSS 自定义", "menu:homestyle",
                HomeConfig.isNativeHome(c) ? "原生" : "HTML·CSS", false, null);
        row("自定义主页与背景", "四张预设 / 相册选图 / 导入 CSS", "menu:skin",
                HomeConfig.BG_NAMES[HomeConfig.bgIndex(c)], false, null);
        row("夜间模式", "点此切换", "menu:night",
                HomeConfig.isDark(c) ? "已开启" : "已关闭", false, null);

        group("数据与扩展");
        row("书签 / 历史", "", "panel:page?type=bookmarks", "", false, null);
        row("下载管理", "", "panel:page?type=downloads", DownloadRouter.modeName(c), false, null);
        row("扩展管理", "安装 / 启停 / 更新 / 卸载", "menu:extensions", "", false, null);
        row("拓展诊断", "", "menu:diag", "", false, null);
        row("内核设置", "扩展权限 / about:config", "menu:kernel", "", false, null);

        group("关于");
        row("关于 wise浏览器", "", "menu:about", "", false, null);
        row("退出", "", "menu:exit", "", false, null);
        tip("与管理面板同款原生页面，不依赖 HTML，不会白屏。");
    }

    private void buildEngine(Context c) {
        group("可选引擎");
        JSONArray es = HomeConfig.engines();
        int cur = HomeConfig.engineIndex(c);
        for (int i = 0; i < es.length(); i++) {
            JSONObject o = es.optJSONObject(i);
            if (o == null) continue;
            row(o.optString("name"), o.optString("url"),
                    "panel:setengine?i=" + i, i == cur ? "当前" : "", false, null);
        }
        tip("选择后立即生效，主页搜索与地址栏关键词都会走该引擎。");
    }

    /* ---------------- 行构建 ---------------- */

    private void group(String text) {
        TextView t = new TextView(getContext());
        t.setText(text);
        t.setTextSize(14);
        t.setTextColor(BLUE);
        t.setPadding(dp(20), dp(22), dp(20), dp(10));
        list.addView(t, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    /** 便捷重载：无编辑按钮时不必显式传 null。 */
    private void row(String name, String subText, String action, String value, boolean blue) {
        row(name, subText, action, value, blue, null);
    }

    private void row(String name, String subText, String action, String value,
                     boolean blue, String editAction) {
        Context c = getContext();
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(20), dp(16), dp(20), dp(16));
        r.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        LinearLayout txt = new LinearLayout(c);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.setLayoutParams(new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        TextView n = new TextView(c);
        n.setText(name);
        n.setTextSize(16);
        n.setTextColor(blue ? BLUE : fg);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        txt.addView(n);
        if (!TextUtils.isEmpty(subText)) {
            TextView s = new TextView(c);
            s.setText(subText);
            s.setTextSize(12);
            s.setTextColor(sub);
            s.setSingleLine(true);
            s.setEllipsize(TextUtils.TruncateAt.END);
            s.setPadding(0, dp(5), 0, 0);
            txt.addView(s);
        }
        r.addView(txt);

        if (!TextUtils.isEmpty(value)) {
            TextView v = new TextView(c);
            v.setText(value);
            v.setTextSize(13);
            v.setTextColor(sub);
            v.setSingleLine(true);
            v.setPadding(dp(12), 0, 0, 0);
            r.addView(v);
        }
        if (!TextUtils.isEmpty(editAction)) {
            TextView e = new TextView(c);
            e.setText("✎");
            e.setTextSize(20);
            e.setTextColor(BLUE);
            e.setGravity(Gravity.CENTER);
            e.setPadding(dp(10), dp(6), dp(2), dp(6));
            final String a = editAction;
            e.setOnClickListener(v -> cb.onAction(a));
            r.addView(e);
        }
        if (!TextUtils.isEmpty(action)) {
            final String a = action;
            r.setOnClickListener(v -> cb.onAction(a));
            TypedValue tv = new TypedValue();
            getContext().getTheme().resolveAttribute(
                    android.R.attr.selectableItemBackground, tv, true);
            if (tv.resourceId != 0) r.setBackgroundResource(tv.resourceId);
        }
        list.addView(r);
        list.addView(divider(c));
    }

    private void tip(String text) {
        TextView t = new TextView(getContext());
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(sub);
        t.setPadding(dp(20), dp(24), dp(20), dp(40));
        t.setLineSpacing(dp(4), 1f);
        list.addView(t, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    private View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(line);
        v.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, 1));
        return v;
    }

    private static JSONArray readArray(Context c, String key) {
        try {
            return new JSONArray(c.getSharedPreferences("browser_data", Context.MODE_PRIVATE)
                    .getString(key, "[]"));
        } catch (Exception e) { return new JSONArray(); }
    }

    private static String enc(String s) {
        try { return java.net.URLEncoder.encode(s == null ? "" : s, "UTF-8"); }
        catch (Exception e) { return ""; }
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics()));
    }
}
