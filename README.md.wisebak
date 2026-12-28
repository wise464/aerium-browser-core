# wise浏览器 2.0 · 路线 A 改造脚手架（Aerium 基座）

把现有 GeckoView 版 wise浏览器 迁到 **Aerium**（`aerium-browser/aerium-browser-core`，GPLv3，Chromium 160.0.8195.84），保留 wise 的原生 UI 与功能，换来 **Chrome Web Store 扩展可用**（篡改猴、uBlock Origin Lite 等）。

## 先看清两件事

**1. 这个包里没有 APK，也不可能有。**
Chromium Android 官方要求 x86_64 Linux 主机、≥8GB RAM、≥100GB 磁盘；Aerium 官方 release 的 arm64 APK 是 **177MB**。Termux 手机编不了，本沙盒也不具备条件。出包必须在 **GitHub Actions**（Aerium 自带可续跑的 Build workflow）或 x86_64 云主机上完成。

**2. Termux 的角色变了**：从「编译机」变成「遥控器」——编辑代码 → 触发 workflow → 拉 artifact → 安装 → 抓日志。本包 `termux/` 就是这条链。

## 最短路径（今天就能验证值不值得换）

别急着改代码，先确认扩展在你网络下真能用：

```bash
cd ~
cp ~/storage/downloads/wise2-aerium-overlay.zip ~/wise2.zip
unzip -o wise2.zip
cd wise2-aerium-overlay/termux
bash setup.sh              # 装 gh、登录 GitHub、fork 仓库
bash verify-apk.sh         # 下官方 arm64 APK 装上，验证篡改猴
```

`verify-apk.sh` 会下载 Aerium 官方 `aerium-160.0.8195.84-arm64-v8a.apk` 并用 `termux-open` 安装。装上后：首次启动选 uBlock Origin Lite → 打开 Chrome Web Store（Aerium 会自动切成桌面布局）→ 装篡改猴 → 装一个 `.user.js` → 开网页看是否注入。

**这一步若篡改猴能正常装脚本，路线 A 成立**；若 CWS 在你网络下连不上，先解决网络再谈改造。

## ⚠ 必做修正：fork 里的 Build 默认是 full flavor

读了 Aerium 的 `.github/workflows/build.yml` 后发现一个先前调研没覆盖的坑：**默认 `AERIUM_FLAVOR: full`**，每个 stage 都会执行

```yaml
- name: Check out the Aerium layer
  uses: actions/checkout@v5
  with:
    repository: aerium-browser/aerium-browser-ui
    ssh-key: ${{ secrets.AERIUM_UI_KEY }}
```

`aerium-browser/aerium-browser-ui` 是**私有仓（公开访问 404）**，fork 也没有 `AERIUM_UI_KEY`。于是每个 `build-N` job 都在这一步报 `Not Found - https://docs.github.com/rest/repos/...`，而 job 带 `continue-on-error: true`，整条 24 段链会一路空转，**编译根本没启动**。此外 `lib.sh` 的 `set_keys()` 还要 `LOCAL_TEST_JKS` / `STORE_TEST_JKS` 才能签名。

修复脚本一键切到 **core flavor**（只用开源仓自带的 `patches/`、`api/`、`bridge/`、`defaults/`）：

```bash
cd ~/wise2-aerium-overlay/termux
bash fix-core-build.sh
```

它做四件事：把 `AERIUM_FLAVOR` 改成 `core`、清空 `AERIUM_UI_DIR`（私有 UI 检出步骤自然跳过）、`AERIUM_APK_BASE` 改成 `wise`、用 `keytool` 生成自签名 keystore 并写入那两个 secret；最后提交推送、取消旧的失败 run。core 成功时产物在 artifact **`aerium-android-arm64`**，文件名 `wise-<版本>-arm64.apk`。

**代价要说清**：core 没有 Aerium 那套私有 Java UI 层（工具栏、扩展管理界面等），出来的是带引擎补丁的 Chromium APK；`api/`、`bridge/`、`defaults/` 和扩展补丁仍在。扩展能否直接装、UI 是否要接 wise 自己的壳，以第一包实测为准。GPLv3 义务不变。

## 正式出包流程

```bash
cd ~/wise2-aerium-overlay/termux
bash push-overlay.sh       # 把脚手架推进 fork（含编排 workflow）
bash fix-core-build.sh     # 必做：切 core flavor + 自签名 secret
bash build.sh              # 触发 Build → 轮询 → 下载 → 安装
```

`push-overlay.sh` 浅克隆 fork 到 `~/wise2-fork`，只**新增** wise 自己的目录与 `wise-build.yml`，不覆盖上游任何文件。
`build.sh` 用 workflow **ID** 触发与查询，自动 `gh workflow enable` 被禁用的 workflow（fork 继承的 workflow 常处于 disabled），长轮询后 `gh run download` 找 arm64 APK → 改名 `wise-browser.apk` → `termux-open` 安装。首次全量编译可能很久且会**自动续跑**，中途 Ctrl+C 不会取消云端任务。

若 `build.sh` 提示「没找到 Build workflow」或自动启用失败，去 fork 的 **Actions** 页点「启用工作流」，再重跑。

首次全量 Chromium 编译往往超过轮询上限（GitHub 托管 runner 单 job 最多 6 小时，Aerium 会自动续跑）。**编译不会因手机端轮询结束而取消**，等云端跑完后：

```bash
bash collect.sh            # 只收包，不重新触发编译
```

网页进度：`https://github.com/<你的用户名>/aerium-browser-core/actions`，左侧选 **Build** 看真实编译日志；`gh run view <run-id> --log` 也可看日志。

## 品牌与 UI 改造（一键，带审计）

```bash
cd ~/wise2-aerium-overlay/termux
bash customize.sh          # 只审计，列出会被改的文件
bash customize.sh --apply  # 确认后执行替换 + UI 拷贝 + push
```

`customize.sh` 在 `~/wise2-fork` 里跑 `brand/apply-brand.sh`、`ui/copy-ui.sh`、图标替换、补丁可用性验证，最后提交推送。审计模式不改任何文件。

## 品牌与 UI 改造（fork 里做）

把本包 `brand/`、`config/`、`ui/` 三个目录推到 fork 仓库根目录，然后：

```bash
# 在 fork 的 checkout 里
bash brand/apply-brand.sh            # 先 dry-run 列出所有替换命中
bash brand/apply-brand.sh --apply    # 确认无误后真正改
bash ui/copy-ui.sh                   # 拷入零依赖 UI 类与 drawable
```

`apply-brand.sh` 默认**只审计不修改**，因为 Aerium 的 `NOTICE` 明确写了：

> package `com.aeriumbrowser.android`；Aerium 名称与 logo 是商标。

所以换包名、换应用名、换图标是**必须做的**，不是可选美化。脚本按 `wise.env` 里的变量替换，并输出命中文件清单供核对。

## 目录说明

| 路径 | 作用 |
|---|---|
| `brand/wise.env` | 包名 / 应用名 / 版本 / 签名别名等品牌变量 |
| `brand/apply-brand.sh` | 在 Aerium checkout 里审计并执行品牌替换 |
| `config/args.gn.wise` | GN 参数追加片段（保守，不整份覆盖） |
| `config/defaults-wise.json` | 期望覆盖的默认项（Google 引擎、主页等） |
| `patches/README.md` | 自定义补丁命名与放置规范 |
| `ui/REUSE.md` | 21 个现有 Java 类的逐类复用判定 |
| `ui/WiseEngineBridge.java` | 需要 fork 侧实现的引擎适配接口骨架 |
| `ui/copy-ui.sh` | 拷贝零依赖 UI 类与 res |
| `.github/workflows/wise-build.yml` | Actions 侧「触发 Build + 收包」编排 |
| `termux/push-overlay.sh` | 浅克隆 fork 并推入脚手架 |
| `termux/fix-core-build.sh` | 切 core flavor、自备签名、写 secrets |
| `termux/customize.sh` | 品牌/UI 一键改造（带 --apply 确认） |
| `termux/collect.sh` | 编译跑完后只收包，不重新触发 |
| `termux/*` | 手机侧一键脚本 |
| `LICENSE-NOTICE.md` | GPLv3 义务与商标改名要求 |
| `checklist.md` | 逐项验收清单 |

## 改造的真实工作量

现有工程 21 个 Java 类里 **15 个完全不依赖 `org.mozilla.geckoview`**（约 3800 行）：主页、标签总览、玻璃 Dock、Edge 卡片、面板、规则编辑器、下载中心、配置、UI 令牌等，可作为 UI 模块大体复用。

必须重写的是「会话与内核」这一层：`MainActivity`(1735 行)、`ExtensionManager`(693 行)、`ExtensionPopup`、`WisePromptDelegate`、`AdBlockBridge`、`BrowserTab`、`GeckoPrefs` —— 它们全绑在 `GeckoRuntime`/`GeckoSession`/`WebExtensionController` 上，Chromium 侧没有等价 AAR 接口。详见 `ui/REUSE.md` 与 `ui/WiseEngineBridge.java`。

**坦白边界**：本沙盒无法读取 Aerium `api/`、`bridge/` 的完整源码内容，因此 `WiseEngineBridge.java` 给的是**接口契约与接线规范**，具体 adapter 实现要在 fork 里对照其 `api/` 完成；`args.gn.wise` 不臆造构建 flag，只给官方已确定的项与追加方式。这不是"已经改好的 2.0"，是一套能直接开工、且不会把 fork 改坏的脚手架。

## 已知代价

- GPLv3 衍生义务：分发 APK 必须提供对应源码；Chromium 部分仍为 BSD
- 名称与 logo 不能用 Aerium，商标限制见 `NOTICE`
- 篡改猴在 Chromium 侧是 MV3 + `userScripts`，Chrome 138+ 需手动打开「Allow User Scripts」；脚本猫这类 MV2 扩展不保证能用
- Chromium 升级节奏绑定 Aerium 的 `chromium.pin`
- 现有 Via 式广告拦截规则可作为规则源保留，但拦截通道要改接 fork 的扩展/内置过滤器
