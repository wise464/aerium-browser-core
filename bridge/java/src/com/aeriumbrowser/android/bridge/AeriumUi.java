package com.wise.browser.bridge;
import android.R;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import com.wise.browser.api.Branding;
import com.wise.browser.api.BrowsingDataApi;
import com.wise.browser.api.ExtensionInfo;
import com.wise.browser.api.MenuHost;
import com.wise.browser.api.OpenMode;
import com.wise.browser.api.SitesApi;
import com.wise.browser.api.Slot;
import com.wise.browser.api.SurfaceFactory;
import com.wise.browser.api.SurfaceHost;
import com.wise.browser.api.TabInfo;
import com.wise.browser.api.ThemeTokens;
import com.wise.browser.api.ToolbarSpec;
import com.wise.browser.api.UiProvider;
import com.wise.browser.api.WISECore;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
// Copyright 2026 WISE Browser
// SPDX-License-Identifier: GPL-3.0-only





public final class WISEUi {
    private static boolean sLoaded;
    private static @Nullable UiProvider sProvider;

    private WISEUi() {}

    public static @Nullable UiProvider get() {
        if (!sLoaded) {
            sLoaded = true;
            sProvider = new WISEUiProvider();
            if (sProvider != null) sProvider.attach(WISE.core());
        }
        return sProvider;
    }

    public static @Nullable SurfaceFactory surface(Slot slot) {
        UiProvider provider = get();
        return provider == null ? null : provider.surface(slot);
    }
}

// ---- WISEUiProvider.java ----
// wise浏览器 2.0 · UI 适配层
// 与 fork 的 bridge/ 同包，随 wise_bridge_java_sources 一起编译，不依赖私有 UI 仓。





/** 实现 Aerium core 预留的 UiProvider 扩展点，把可插拔界面换成 wise 风格。 */
final class WISEUiProvider implements UiProvider {

    @Override
    public void attach(WISECore core) {
        WISEUiViews.setCore(core == null ? WISE.core() : core);
    }

    @Override
    public @Nullable SurfaceFactory surface(Slot slot) {
        // 每个 Slot 一个 factory 实例：SurfaceFactory.create() 拿不到 slot 参数。
        return slot == null ? null : WISEUiFactory.get(slot);
    }

    @Override
    public Branding branding() {
        return new Branding() {
            @Override
            public String appName() {
                return "wise浏览器";
            }

            @Override
            public int logo() {
                // 系统资源 id，合法 @DrawableRes，且不需要我们自己的 R 类。
                return R.drawable.sym_def_app_icon;
            }
        };
    }

    @Override
    public ToolbarSpec toolbar() {
        return new ToolbarSpec(
                ToolbarSpec.Position.BOTTOM,
                Arrays.asList(
                        ToolbarSpec.Button.BACK,
                        ToolbarSpec.Button.HOME,
                        ToolbarSpec.Button.NEW_TAB,
                        ToolbarSpec.Button.TABS,
                        ToolbarSpec.Button.MENU,
                        ToolbarSpec.Button.EXTENSIONS));
    }

    @Override
    public ThemeTokens theme() {
        return new ThemeTokens(
                0xFFF4F6FA, // background
                0xFFFFFFFF, // surface
                0xFF20242C, // onSurface
                0xFF3B7CFF, // accent
                0xB8FFFFFF, // haze
                18f);
    }
}

// ---- WISEUiFactory.java ----
// wise浏览器 2.0 · UI 适配层





/** 按 Slot 建 wise 风格 View；任何异常都返回 null，让上游自动回退 Chromium 默认界面。 */
final class WISEUiFactory implements SurfaceFactory {

    private static final String TAG = "WISEUi";
    private static final Map<Slot, WISEUiFactory> sCache = new EnumMap<>(Slot.class);

    private final Slot mSlot;

    private WISEUiFactory(Slot slot) {
        mSlot = slot;
    }

    static WISEUiFactory get(Slot slot) {
        synchronized (sCache) {
            WISEUiFactory f = sCache.get(slot);
            if (f == null) {
                f = new WISEUiFactory(slot);
                sCache.put(slot, f);
            }
            return f;
        }
    }

    @Override
    public @Nullable View create(Context context, SurfaceHost host) {
        try {
            switch (mSlot) {
                case NEW_TAB:
                    return WISEUiViews.newTabPage(context, host);
                case MENU:
                    return WISEUiViews.menuCard(context, host);
                case SETTINGS:
                    return WISEUiViews.settingsPanel(context, host);
                case SITE_PANEL:
                    return WISEUiViews.sitePanel(context, host);
                case ONBOARDING:
                    return WISEUiViews.onboarding(context, host);
                case CLEAR_DATA:
                    return WISEUiViews.clearDataPanel(context, host);
                case TAB_SWITCHER:
                    return WISEUiViews.tabSwitcher(context, host);
                default:
                    return null;
            }
        } catch (Throwable t) {
            // UI 层绝不拖垮浏览器；返回 null 即回退原生界面。
            Log.w(TAG, "wise surface " + mSlot + " failed, falling back", t);
            return null;
        }
    }
}

// ---- WISEUiViews.java ----
// wise浏览器 2.0 · UI 适配层
// 纯 Android View 代码绘制，不引用任何 R 资源，不依赖私有 UI 仓、注解处理器或新 GN target。




/** wise 风格控件与真实引擎动作。所有动作走 WISECore，不碰 Chromium 内部符号。 */
final class WISEUiViews {

    private static final int BLUE = 0xFF3B7CFF;
    private static final int INK = 0xFF20242C;
    private static final int SUB = 0xFF8A9099;
    private static final int LINE = 0x1A000000;
    private static final int CARD = 0xFFFFFFFF;
    private static final int PAGE = 0xFFF4F6FA;
    private static final int GLASS = 0xE8FFFFFF;

    private static WISECore sCore;

    private WISEUiViews() {}

    static void setCore(WISECore core) {
        sCore = core;
    }

    private static WISECore core() {
        return sCore == null ? WISE.core() : sCore;
    }

    /* ---------------- 控件 ---------------- */

    private static int dp(Context c, int v) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    private static GradientDrawable round(int color, float radiusDp, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusDp);
        if (stroke != 0) d.setStroke(1, stroke);
        return d;
    }

    private static TextView text(Context c, String s, int sizeSp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private static View card(Context c) {
        View v = new View(c);
        v.setBackground(round(CARD, dp(c, 18), LINE));
        return v;
    }

    private static TextView title(Context c, String s) {
        TextView t = text(c, s, 19, INK, true);
        t.setPadding(dp(c, 4), dp(c, 8), dp(c, 4), dp(c, 12));
        return t;
    }

    private static TextView caption(Context c, String s) {
        TextView t = text(c, s, 12, SUB, false);
        t.setPadding(dp(c, 4), dp(c, 2), dp(c, 4), dp(c, 10));
        return t;
    }

    /** 二级面板里的一行：标题 + 副标题 + 点击回调。 */
    private static void addItem(LinearLayout box, Context c, String name, String sub, Runnable action) {
        LinearLayout cell = column(c);
        cell.setBackground(round(CARD, dp(c, 14), 0));
        TextView t = text(c, name, 15, INK, false);
        t.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), sub == null ? dp(c, 12) : dp(c, 2));
        cell.addView(t);
        if (sub != null) {
            TextView s = text(c, sub, 11, SUB, false);
            s.setPadding(dp(c, 16), 0, dp(c, 16), dp(c, 12));
            cell.addView(s);
        }
        cell.setClickable(true);
        cell.setOnClickListener(v -> safe(action));
        LinearLayout.LayoutParams p =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, dp(c, 8));
        box.addView(cell, p);
    }

    private static void safe(Runnable r) {
        try {
            if (r != null) r.run();
        } catch (Throwable ignored) {
            // 单个动作失败不影响浏览器
        }
    }

    private static View shell(Context c, LinearLayout body) {
        ScrollView sc = new ScrollView(c);
        sc.setBackgroundColor(PAGE);
        sc.setFillViewport(true);
        FrameLayout outer = new FrameLayout(c);
        outer.setPadding(dp(c, 18), dp(c, 22), dp(c, 18), dp(c, 22));
        outer.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sc.addView(outer);
        return sc;
    }

    private static void load(SurfaceHost host, String url) {
        int id = host.tabId();
        if (id != SurfaceHost.NO_TAB) core().navigation().load(id, url);
        else core().tabs().open(url, OpenMode.FOREGROUND);
    }

    private static String urlOf(String q) {
        String s = q == null ? "" : q.trim();
        if (s.isEmpty()) return null;
        if (s.contains("://")) return s;
        if (s.contains(".") && !s.contains(" ")) return "https://" + s;
        return "https://www.google.com/search?q=" + android.net.Uri.encode(s);
    }

    /* ---------------- 各 Slot 界面 ---------------- */

    /** NEW_TAB：原生秒开主页 + 收藏网格 + 玻璃 Dock。 */
    static View newTabPage(Context c, SurfaceHost host) {
        LinearLayout body = column(c);
        body.addView(title(c, "wise浏览器"));
        body.addView(caption(c, "原生主页 · 点地址或收藏直接打开"));

        LinearLayout search = row(c);
        search.setBackground(round(CARD, dp(c, 16), LINE));
        EditText edit = new EditText(c);
        edit.setHint("搜索或输入网址");
        edit.setTextSize(14);
        edit.setSingleLine(true);
        edit.setBackground(null);
        edit.setPadding(dp(c, 14), dp(c, 12), dp(c, 8), dp(c, 12));
        search.addView(edit, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView go = text(c, "→", 20, BLUE, true);
        go.setPadding(dp(c, 14), dp(c, 10), dp(c, 16), dp(c, 10));
        go.setOnClickListener(v -> {
            String u = urlOf(edit.getText().toString());
            if (u != null) load(host, u);
        });
        search.addView(go);
        body.addView(search);

        body.addView(caption(c, "常用站点"));
        GridLayout grid = new GridLayout(c);
        grid.setColumnCount(4);
        String[][] sites = {
                {"Google", "https://www.google.com"},
                {"YouTube", "https://www.youtube.com"},
                {"GitHub", "https://github.com"},
                {"Bilibili", "https://www.bilibili.com"},
                {"翻译", "https://translate.google.com"},
                {"商店", "https://chromewebstore.google.com"},
                {"微博", "https://weibo.com"},
                {"知乎", "https://www.zhihu.com"},
        };
        for (String[] site : sites) {
            TextView cell = text(c, site[0], 12, INK, true);
            cell.setGravity(Gravity.CENTER);
            cell.setBackground(round(CARD, dp(c, 14), LINE));
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.setMargins(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
            p.width = 0;
            p.height = dp(c, 56);
            p.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            cell.setLayoutParams(p);
            final String u = site[1];
            cell.setOnClickListener(v -> load(host, u));
            grid.addView(cell);
        }
        body.addView(grid);
        body.addView(caption(c, "标签 " + core().tabs().listAll(false).size()
                + " · 扩展 " + core().extensions().list().size()));

        LinearLayout dock = row(c);
        dock.setBackground(round(GLASS, dp(c, 22), 0x33888888));
        dock.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8));
        String[] names = {"←", "⌂", "＋", "▦", "☰", "⋮"};
        Runnable[] acts = {
                () -> { if (host.tabId() != SurfaceHost.NO_TAB) core().navigation().back(host.tabId()); },
                () -> load(host, "https://www.google.com"),
                () -> core().tabs().open("https://www.google.com", OpenMode.FOREGROUND),
                () -> host.open(Slot.TAB_SWITCHER),
                () -> host.open(Slot.MENU),
                () -> host.open(Slot.SETTINGS),
        };
        for (int i = 0; i < names.length; i++) {
            TextView b = text(c, names[i], 18, INK, true);
            b.setGravity(Gravity.CENTER);
            b.setBackground(round(0x00000000, dp(c, 14), 0));
            final Runnable r = acts[i];
            b.setOnClickListener(v -> safe(r));
            dock.addView(b, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        LinearLayout.LayoutParams dockP = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dockP.setMargins(0, dp(c, 12), 0, 0);
        body.addView(dock, dockP);
        return shell(c, body);
    }

    /** MENU：贴底圆角卡片菜单，动作走 core API。 */
    static View menuCard(Context c, SurfaceHost host) {
        LinearLayout body = column(c);
        boolean overview = host instanceof MenuHost && ((MenuHost) host).overview();
        body.addView(title(c, overview ? "标签总览菜单" : "wise 菜单"));
        body.addView(caption(c, "所有条目走 WISECore，原生菜单仍可从底部进入"));
        addItem(body, c, "新建标签", "前台打开新标签",
                () -> { core().tabs().open("https://www.google.com", OpenMode.FOREGROUND); host.close(); });
        addItem(body, c, "无痕标签", "AEROGEL 模式",
                () -> { core().tabs().open("https://www.google.com", OpenMode.AEROGEL); host.close(); });
        addItem(body, c, "标签总览", null, () -> { host.close(); host.open(Slot.TAB_SWITCHER); });
        addItem(body, c, "扩展管理", core().extensions().list().size() + " 个已装扩展",
                () -> { host.close(); host.open(Slot.SETTINGS); });
        addItem(body, c, "设置", null, () -> host.open(Slot.SETTINGS));
        addItem(body, c, "站点信息", null, () -> host.open(Slot.SITE_PANEL));
        addItem(body, c, "清除浏览数据", null, () -> host.open(Slot.CLEAR_DATA));
        addItem(body, c, "使用原生菜单", "回退 Chromium 默认界面", () -> host.showDefault());
        return shell(c, body);
    }

    /** SETTINGS：wise 二级面板。 */
    static View settingsPanel(Context c, SurfaceHost host) {
        LinearLayout body = column(c);
        body.addView(title(c, "设置"));
        body.addView(caption(c, "wise 2.0 · Chromium 内核"));
        List<ExtensionInfo> exts = core().extensions().list();
        addItem(body, c, "扩展", exts.size() + " 个已安装，可开关 / 卸载",
                () -> extensionRows(body, c, host));
        addItem(body, c, "下载", "内置下载中心与分发规则", () -> host.open(Slot.CLEAR_DATA));
        addItem(body, c, "自定义规则", "Via 式规则文本（规则源保留）", () -> host.showDefault());
        addItem(body, c, "搜索引擎", "Google", () -> host.showDefault());
        addItem(body, c, "清除浏览数据", null, () -> host.open(Slot.CLEAR_DATA));
        addItem(body, c, "桌面模式", "切换当前标签 UA", () -> {
            TabInfo t = core().tabs().current();
            if (t != null) core().tabs().setDesktopSite(t.id, !t.desktopSite);
        });
        addItem(body, c, "原生设置", "回退 Chromium 设置页", () -> host.showDefault());
        body.addView(caption(c, "wise浏览器 · GPLv3 · Chromium " + core().apiVersion()));
        return shell(c, body);
    }

    private static void extensionRows(LinearLayout body, Context c, SurfaceHost host) {
        for (ExtensionInfo e : core().extensions().list()) {
            final String id = e.id;
            addItem(body, c, e.name,
                    (e.enabled ? "已启用" : "已停用") + " · " + e.version,
                    () -> core().extensions().setEnabled(id, !e.enabled));
        }
    }

    /** SITE_PANEL：权限开关、域名与清除站点数据。 */
    static View sitePanel(Context c, SurfaceHost host) {
        LinearLayout body = column(c);
        int tabId = host.tabId();
        body.addView(title(c, "站点信息"));
        if (tabId == SurfaceHost.NO_TAB) {
            body.addView(caption(c, "当前没有网页标签"));
            return shell(c, body);
        }
        SitesApi sites = core().sites();
        TabInfo tab = core().tabs().get(tabId);
        String host = "未知站点";
        try {
            if (tab != null && tab.url != null) {
                String h = android.net.Uri.parse(tab.url).getHost();
                if (h != null) host = String.valueOf(sites.registrableDomain(h));
            }
        } catch (Throwable ignored) {
        }
        body.addView(caption(c, (sites.isSecure(tabId) ? "安全连接" : "非安全连接") + " · " + host));
        SitesApi.Permission[] perms = {
                SitesApi.Permission.JAVASCRIPT,
                SitesApi.Permission.COOKIES,
                SitesApi.Permission.POPUPS,
                SitesApi.Permission.SOUND
        };
        for (SitesApi.Permission p : perms) {
            final SitesApi.Permission perm = p;
            addItem(body, c, p.name(),
                    sites.isAllowed(tabId, p) ? "允许" : "阻止",
                    () -> sites.setAllowed(tabId, perm, !sites.isAllowed(tabId, perm)));
        }
        addItem(body, c, "清除此站点数据", null, () -> sites.clearData(tabId, () -> {}));
        addItem(body, c, "站点设置", null, () -> sites.openSettings(tabId));
        return shell(c, body);
    }

    /** ONBOARDING：欢迎页。 */
    static View onboarding(Context c, SurfaceHost host) {
        LinearLayout body = column(c);
        body.addView(title(c, "欢迎使用 wise浏览器"));
        body.addView(caption(c, "Chromium 内核 · 支持 Chrome 扩展 · 可装篡改猴"));
        addItem(body, c, "开始使用", null, () -> host.close());
        addItem(body, c, "查看设置", null, () -> host.open(Slot.SETTINGS));
        return shell(c, body);
    }

    /** CLEAR_DATA：时间段选择 + 真实清除回调。 */
    static View clearDataPanel(Context c, SurfaceHost host) {
        LinearLayout body = column(c);
        body.addView(title(c, "清除浏览数据"));
        body.addView(caption(c, "历史 / 站点数据 / 缓存 / 表单 / 站点设置"));
        Object[][] periods = {
                {"最近一小时", BrowsingDataApi.Period.LAST_HOUR},
                {"最近一天", BrowsingDataApi.Period.LAST_DAY},
                {"最近一周", BrowsingDataApi.Period.LAST_WEEK},
                {"全部时间", BrowsingDataApi.Period.ALL_TIME},
        };
        for (Object[] p : periods) {
            final BrowsingDataApi.Period period = (BrowsingDataApi.Period) p[1];
            addItem(body, c, (String) p[0], null, () -> {
                core().browsingData().clear(
                        EnumSet.allOf(BrowsingDataApi.Kind.class),
                        period,
                        Collections.<String>emptySet(),
                        () -> toast(c, "已清除"));
                host.close();
            });
        }
        addItem(body, c, "取消", null, () -> host.close());
        return shell(c, body);
    }

    private static void toast(Context c, String s) {
        Toast.makeText(c.getApplicationContext(), s, Toast.LENGTH_SHORT).show();
    }

    /** TAB_SWITCHER：Edge 风双列卡片（若上游 hook 到该 Slot 则生效）。 */
    static View tabSwitcher(Context c, SurfaceHost host) {
        LinearLayout body = column(c);
        body.addView(title(c, "标签总览"));
        List<TabInfo> tabs = core().tabs().listAll(false);
        body.addView(caption(c, tabs.size() + " 个标签"));
        GridLayout grid = new GridLayout(c);
        grid.setColumnCount(2);
        for (TabInfo t : tabs) {
            LinearLayout cell = column(c);
            cell.setBackground(round(CARD, dp(c, 14), LINE));
            cell.setPadding(dp(c, 10), dp(c, 10), dp(c, 10), dp(c, 10));
            TextView n = text(c, TextUtils.isEmpty(t.title) ? t.url : t.title, 13, INK, true);
            n.setSingleLine(true);
            cell.addView(n);
            cell.addView(text(c, t.aerogel ? "无痕" : t.url, 10, SUB, false));
            final int id = t.id;
            cell.setOnClickListener(v -> { core().tabs().select(id); host.close(); });
            cell.setOnLongClickListener(v -> { core().tabs().close(id, true); return true; });
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.setMargins(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
            p.width = 0;
            p.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            grid.addView(cell, p);
        }
        body.addView(grid);
        addItem(body, c, "新建标签", null,
                () -> { core().tabs().open("https://www.google.com", OpenMode.FOREGROUND); host.close(); });
        return shell(c, body);
    }
}
