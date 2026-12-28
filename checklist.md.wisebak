# wise 2.0 验收清单

## 阶段 0 · 值不值得换（先做，别跳）
- [ ] `bash termux/verify-apk.sh` 装上官方基线 APK
- [ ] 首次启动选 uBlock Origin Lite，广告拦截生效
- [ ] Chrome Web Store 自动切桌面布局，能装篡改猴
- [ ] 篡改猴装一个 `.user.js`，普通 https 网页注入成功
- [ ] 手动打开 Allow User Scripts（Chrome 138+ / MV3 要求）

> 任意一项失败，先解决再往下走，别在改造里找原因。

## 阶段 1 · 首次出包
- [ ] `bash termux/setup.sh` 完成 gh 登录与 fork
- [ ] `bash termux/push-overlay.sh` 把脚手架与编排 workflow 推入 fork
- [ ] fork 的 Actions 页确认 Build workflow 为 active（build.sh 会尝试自动启用）
- [ ] **`bash termux/fix-core-build.sh`**（full flavor 依赖私有 UI 仓，必切 core）
- [ ] 确认没有 `Not Found - https://docs.github.com/rest/repos/...` 的 stage 红叉
- [ ] `bash termux/build.sh` 触发编译；超时未收到包时 `bash termux/collect.sh` 收包
- [ ] 拿到 `wise-browser.apk` 并安装
- [ ] APK 架构是 arm64-v8a，版本与 `chromium.pin` 一致

## 阶段 2 · 品牌
- [ ] `bash termux/customize.sh` 审计，核对命中清单
- [ ] `bash termux/customize.sh --apply` 执行替换+UI 拷贝+push
- [ ] 包名为 `com.wise.browser`，应用名为 `wise浏览器`
- [ ] 图标换成你给的收集图标，无 Aerium logo 残留
- [ ] 自签名 keystore，未复用官方证书
- [ ] `bash apply.sh` 验证 patches/ 仍可应用
- [ ] 公开仓库 + 发布说明带 commit hash（GPLv3 义务）

## 阶段 3 · UI 复用
- [ ] `bash ui/copy-ui.sh <现有工程路径>` 拷入 15 个零依赖类
- [ ] fork 的 `bridge/` 实现 `WiseEngineBridge` 全部方法
- [ ] 主页：WISE 标题、搜索胶囊、4 列收藏、预设背景 4 张
- [ ] 底栏：玻璃 Dock 5 键，不遮挡网页底部
- [ ] 标签总览：Edge 风双列卡片
- [ ] 二级菜单：两行图标 + 原生面板，返回栈正确
- [ ] 设置项：Google 引擎、夜间模式、about:config 等价入口

## 阶段 4 · 功能回归
- [ ] 扩展管理：只列已装、启停、卸载、打开 popup
- [ ] 下载管理：内置进度条、ADM / IDM / 系统分发
- [ ] Via 式自定义规则文本能粘贴保存、生效
- [ ] 长按收藏编辑、脚本/规则面板不白屏
- [ ] 冷启动秒开主页，无双层工具栏

## 已知做不到（别当 bug 报）
- Termux 本机编译 Chromium
- 上游 Android Chromium 自带 `chrome://extensions`
- 一个「支持扩展的 Chromium AAR」直接塞进壳里
- 脚本猫这类 MV2 扩展在纯 MV3 下无改动运行
