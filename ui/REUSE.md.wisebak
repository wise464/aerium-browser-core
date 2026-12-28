# 现有 21 个 Java 类逐类复用判定

统计口径：`grep -c org.mozilla.geckoview`。零引用 = 纯 Android View / 数据层，可整体搬进 fork 的 `api/` 应用模块；有引用 = 绑死 GeckoView，需按 `WiseEngineBridge.java` 重写。

## A. 直接复用（15 个，约 3800 行）

| 类 | 行数 | 作用 | 迁移注意 |
|---|---|---|---|
| `NativeHome.java` | 387 | 原生秒开主页、4 列收藏、长按编辑 | 搜索/导航回调改走 bridge |
| `NativePanel.java` | 598 | 全部二级面板（管理/设置/下载/广告/拓展） | `cb.onAction` 动作串改接 fork 动作分发 |
| `TabSwitcher.java` | 361 | Edge 风双列卡片标签总览 | `mCb` 的 select/create/close 改接 fork Tab 模型 |
| `EdgeSheet.java` | 325 | 贴底圆角卡片、list/choice/confirm/input | 原样可用 |
| `ExtensionMenu.java` | 344 | 图二风格已装扩展展示框 + 调试页 | 数据源换成 fork 的已装扩展列表 |
| `RuleEditor.java` | 136 | Via 式自定义规则文本编辑 | 原样可用 |
| `DownloadCenter.java` | 271 | 内置下载器、进度、节流刷新 | 接 fork 的下载回调或保留独立实现 |
| `DownloadRouter.java` | 305 | 系统/ADM/IDM/询问分发 | 原样可用（纯 Intent 逻辑） |
| `HomePage.java` | 279 | HTML 主页合成、CSS 自定义 | 文件加载改走 fork 的 tab 加载器 |
| `HomeConfig.java` | 224 | 引擎/背景/收藏/偏好 | 原样可用 |
| `AdBlockStore.java` | 562 | 规则文本、快照、导航判定、节流落盘 | 规则源保留，注入通道改接 fork |
| `DockConfig.java` | 78 | 展示框圆角/模糊/图标调试参数 | 原样可用 |
| `GlassDock.java` | 117 | iPhone 风玻璃 Dock Drawable | 原样可用 |
| `UiKit.java` | 29 | 统一色值/圆角令牌 | 原样可用 |
| `BrowserTab.java` | 39 | 标签数据模型 | **需微调**：去掉 `GeckoSession` 字段，换成 fork 的 tab 句柄 |

另：`res/drawable/*.xml`（44 个线性图标与玻璃底）、`res/values/`、`res/mipmap-*/ic_launcher.png` 全部可复用，正好满足「换掉 Aerium 商标图标」的要求。

## B. 必须重写（6 个，约 2900 行）

| 类 | 行数 | 绑死的部分 |
|---|---|---|
| `MainActivity.java` | 1735 | `GeckoRuntime`/`GeckoSession`/`NavigationDelegate`/`ProgressDelegate`/`switchTo` 会话切换 |
| `ExtensionManager.java` | 693 | `WebExtensionController.install/enable/uninstall`、AMO API、`ActionDelegate` |
| `WisePromptDelegate.java` | 179 | `GeckoSession.PromptDelegate` 的 file/alert/confirm 回调 |
| `ExtensionPopup.java` | 110 | `onOpenPopup` 返回 `GeckoResult<GeckoSession>` |
| `AdBlockBridge.java` | 86 | `WebExtension.MessageDelegate` 原生消息 |
| `GeckoPrefs.java` | 58 | Gecko 专属 prefs YAML，**整个删掉** |

## 接线方式

不要把这些类硬塞进 Chromium 的 C++ 层。Aerium 的 `api/` 是「应用层接口」、`bridge/` 是引擎侧实现，做法是：

1. 把 A 组源码放到 fork 的 `api/` 对应 Java 包下（包名从 `com.wise.browser` 保持不变即可）
2. 实现 `ui/WiseEngineBridge.java` 定义的接口，由 `bridge/` 侧提供真实实现
3. B 组逐类改写成调用 bridge，不再 import `org.mozilla.geckoview`
4. `checklist.md` 逐项验收

**注意**：本沙盒无法取得 Aerium `api/`、`bridge/` 的完整源码，所以接口是**契约骨架**，不是已编译通过的 adapter。到 fork 里先读 `api/` 现有类，再按同名方法对接，别凭猜测改 C++。
