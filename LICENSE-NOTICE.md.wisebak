# 许可证与商标注意（必读）

## GPLv3 义务

`aerium-browser-core` 采用 **GPLv3**（Chromium 部分仍为 BSD）。以它为基座做 wise 2.0 属于衍生作品：

- 分发 APK 时必须同时提供**对应版本的完整源码**（含你加的 `patches/`、`api/`、`bridge/` 改动）
- 保留原 LICENSE 与 NOTICE 归属信息
- 不得用更严格的条款限制下游

最省事的做法：fork 仓库保持公开，每次出包把 commit hash 写进发布说明。

## 商标：必须改名换图标

Aerium 仓库的 `NOTICE` 明确写有包名 `com.aeriumbrowser.android`，且 **Aerium 名称与 logo 是商标**。因此：

- 应用名不能用 Aerium / Aerium Browser
- 桌面图标、启动图、商店截图不能沿用其 logo
- 包名建议改为 `com.wise.browser`（`brand/wise.env` 已配好）
- 不要复用其官方签名证书，自己生成 keystore
- 发布渠道说明里写清「基于 aerium-browser-core 的独立衍生版本，非官方」

`brand/apply-brand.sh` 处理文本替换；图标用现有工程 `res/mipmap-*/ic_launcher.png`（你之前给的收集图标）覆盖即可，正好一举两得。

core flavor 的 APK 目前仍沿用 `com.aeriumbrowser.android` 包名与 Aerium 标签（这是 `build.sh` 在 `AERIUM_UI_DIR` 非空时的校验项，core 下该校验跳过）。正式发布前需在 `args.gn` / manifest 层一并改掉，并保留自己的签名证书。

## 与现有工程的关系

现有 GeckoView 版 wise浏览器 是你自己的代码，不受 GPLv3 约束；但把它拷进 aerium fork 的 `api/` 后，整体分发按 GPLv3 走。若希望 UI 层保持独立许可，可拆成单独仓库 + 构建时拉取，代价是 CI 多一步。
