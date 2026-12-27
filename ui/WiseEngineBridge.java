package com.wise.browser;

import java.util.List;

/**
 * wise 2.0 引擎适配契约（骨架，非可直接编译的 adapter）。
 *
 * 用途：把现有 UI 层从 GeckoView 的 GeckoSession / WebExtensionController 上解绑。
 * fork 侧在 bridge/ 里提供实现，api/ 里的 wise UI 只依赖本接口。
 *
 * 实现须知：
 *  - 对照 Aerium 的 api/ 现有类，优先复用其方法名与参数形态，别另起一套 tab 模型
 *  - 所有回调切回主线程再刷 UI（现有 postUpdateUi 假设主线程）
 *  - 扩展相关方法走 Aerium 自带的 CWS / uBO Lite 通道，不要重新实现 WebExtension 引擎
 *  - 本文件不含 org.mozilla.geckoview 引用，也不含 Chromium 内部符号，避免编译期耦合
 */
public interface WiseEngineBridge {

    /* ---------- 标签与导航（替代 GeckoSession 直接调用） ---------- */

    /** 当前标签数，供 TabSwitcher / 胶囊角标显示。 */
    int tabCount();

    /** 选中第 index 个标签并激活。 */
    void selectTab(int index);

    /** 新建标签；home=true 时显示 wise 主页。 */
    void createTab(boolean incognito, boolean home);

    void closeTab(int index);

    void loadUrl(String url);

    void goBack();

    void goForward();

    void reload();

    boolean canGoBack();

    boolean canGoForward();

    /** 当前页标题 / 地址 / 加载进度 0-100。 */
    String currentTitle();

    String currentUrl();

    int currentProgress();

    /** 标签摘要，用于 Edge 风卡片网格（不抓真实像素，保持现有渐变占位）。 */
    List<TabInfo> tabs();

    final class TabInfo {
        public final String id, title, host;
        public final boolean incognito, selected;
        public TabInfo(String id, String title, String host, boolean incognito, boolean selected) {
            this.id = id; this.title = title; this.host = host;
            this.incognito = incognito; this.selected = selected;
        }
    }

    /** 注册 UI 刷新回调；现有 postUpdateUi / 80ms 节流逻辑保留。 */
    void setUiListener(Runnable onChanged);

    /* ---------- 扩展（替代 WebExtensionController） ---------- */

    /** 打开 Chrome Web Store（Aerium 会自动切桌面布局）。 */
    void openExtensionStore();

    /** 已安装扩展摘要；ExtensionMenu 展示框的数据源。 */
    List<ExtInfo> installedExtensions();

    void enableExtension(String id, boolean enabled);

    void uninstallExtension(String id);

    /** 打开扩展自身的 popup / 选项页，由 fork 的扩展 UI 负责呈现。 */
    void openExtensionPopup(String id);

    void openExtensionOptions(String id);

    final class ExtInfo {
        public final String id, name, version;
        public final boolean enabled, builtin;
        public ExtInfo(String id, String name, String version, boolean enabled, boolean builtin) {
            this.id = id; this.name = name; this.version = version;
            this.enabled = enabled; this.builtin = builtin;
        }
    }

    /* ---------- 下载 / 规则 ---------- */

    /** 交给 fork 下载通道；返回 false 时由 wise DownloadCenter 自己下。 */
    boolean requestDownload(String url, String filename, String mime);

    /** 把 Via 式规则文本交给 fork 的过滤器；返回是否接管成功。 */
    boolean applyFilterRules(String rulesText);

    /* ---------- 偏好 ---------- */

    void setDesktopMode(boolean on);

    void setNightMode(boolean on);
}
