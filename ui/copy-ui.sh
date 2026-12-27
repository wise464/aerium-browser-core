#!/data/data/com.termux/files/usr/bin/bash
# 把现有 GeckoView 版工程里「零 GeckoView 依赖」的 UI 类与资源，
# 拷进 Aerium fork 的建议位置。只拷贝，不改动任何源码。
#
# 用法（在 fork 仓库根目录）：
#   bash ui/copy-ui.sh /data/data/com.termux/files/home/GeckoBrowser
set -u
SRC="${1:-$HOME/GeckoBrowser}"
DST_API="${2:-api/wise-ui/java/com/wise/browser}"
DST_RES="${3:-api/wise-ui/res}"

if [ ! -d "$SRC/app/src/main/java/com/wise/browser" ]; then
  echo "✗ 找不到现有工程: $SRC"; echo "  用法: bash $0 <现有GeckoBrowser工程路径>"; exit 1
fi

# 与 REUSE.md A 组一致（不含 BrowserTab：它需先去掉 GeckoSession 字段）
CLASSES="NativeHome NativePanel TabSwitcher EdgeSheet ExtensionMenu
         RuleEditor DownloadCenter DownloadRouter HomePage HomeConfig
         AdBlockStore DockConfig GlassDock UiKit WiseEngineBridge"

mkdir -p "$DST_API" "$DST_RES"
n=0
for c in $CLASSES; do
  f="$SRC/app/src/main/java/com/wise/browser/$c.java"
  [ -f "$f" ] || { echo "  跳过（缺）: $c"; continue; }
  cp "$f" "$DST_API/$c.java"
  n=$((n+1))
done
cp -r "$SRC/app/src/main/res/." "$DST_RES/" 2>/dev/null || true

echo "✓ 拷贝 $n 个 Java 类到 $DST_API"
echo "✓ 拷贝 res 到 $DST_RES"
echo
echo "注意："
echo "  · BrowserTab.java 未拷（含 GeckoSession 字段），按 REUSE.md 微调后自行加入"
echo "  · 这些类里的 cb.onAction / mCb 回调需改接 bridge 实现，见 WiseEngineBridge.java"
echo "  · 图标同时满足「换掉 Aerium 商标图标」要求，仍需核对 NOTICE"
