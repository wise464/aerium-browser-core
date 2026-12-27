# wise 自定义补丁规范

Aerium 的 `patches/` 是「**一功能一补丁**」，打到 `chromium.pin` 指定的上游 Chromium 源码上，由 `apply.sh` / `build.sh` 应用。wise 的改动必须遵守同样约定，否则升级 `chromium.pin` 时会全线冲突。

## 命名

```
patches/wise-<序号>-<功能>.patch
例：patches/wise-001-brand.patch
    patches/wise-002-home-entry.patch
    patches/wise-003-toolbar-dock.patch
```

序号递增、功能单一、一个补丁只改一类文件（Java 层 / 资源 / GN / defaults）。

## 放置边界

| 想改什么 | 放哪 |
|---|---|
| 应用名 / 包名 / 图标 | `brand/apply-brand.sh` 改 fork 自身文件 + 一个 `wise-001-brand.patch` 覆盖 Chromium 侧引用 |
| 默认搜索引擎、主页等默认值 | `defaults/` 表 + 对应补丁，**不要**直接改 `args.gn` |
| UI（主页、Dock、标签、面板） | `api/` 应用层接口 + `bridge/` 引擎侧钩子，见 `ui/REUSE.md` |
| 扩展安装入口 / 权限 | 复用 Aerium 自带 CWS 通道，别另起一套 |
| 广告拦截 | 规则源走 `AdBlockStore` 文本，注入走 fork 的扩展/过滤器 |

## 每次改完必做

```bash
bash apply.sh       # 验证全部补丁仍能打到上游源码
git diff --stat     # 确认没有误改补丁正文里的历史字符串
```

`brand/apply-brand.sh` 会在替换前备份 `*.wisebak`；若 `apply.sh` 报 hunk 失败，十有八九是替换动了补丁正文里的上游路径，用备份还原那几个文件。

## 升级 Chromium

1. 更新 `chromium.pin` 到新版本
2. `bash apply.sh` 看哪些补丁失效
3. 只重做失效补丁，wise 补丁保持最小
4. 走 Build workflow 出包，再跑 `checklist.md`

不要把 wise 的改动堆进 Aerium 原有补丁里，那样每次 rebase 都得重读别人的补丁。
