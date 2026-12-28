#!/data/data/com.termux/files/usr/bin/bash
# 在 Aerium fork checkout 里审计 / 执行品牌替换。
# 默认 dry-run：只列出命中，不改任何文件。确认清单后加 --apply 才写盘。
#
# 用法（在 fork 仓库根目录执行）：
#   bash brand/apply-brand.sh            # 审计
#   bash brand/apply-brand.sh --apply    # 执行
set -u

HERE="$(cd "$(dirname "$0")" && pwd)"
. "$HERE/wise.env"
APPLY=0
ROOT=.
for arg in "$@"; do
  case "$arg" in
    --apply) APPLY=1 ;;
    --*) ;;
    *) ROOT="$arg" ;;
  esac
done

cd "$ROOT" || { echo "目录不存在: $ROOT"; exit 1; }
[ -f chromium.pin ] || { echo "✗ 当前目录不像 Aerium fork（缺 chromium.pin）"; exit 1; }

echo "基座: $(cat chromium.pin)"
echo "包名: $SRC_PACKAGE -> $DST_PACKAGE"
echo "名称: $SRC_NAME -> $DST_NAME / $DST_NAME_EN"
echo "模式: $([ "$APPLY" = 1 ] && echo 执行替换 || echo 仅审计)"
echo

# 只扫文本型源码/配置，跳过 .git、二进制与图标
FILES=$(find . -path ./.git -prune -o -type f \( \
  -name '*.gn' -o -name '*.gni' -o -name '*.java' -o -name '*.kt' \
  -o -name '*.xml' -o -name '*.json' -o -name '*.sh' -o -name '*.py' \
  -o -name '*.md' -o -name '*.yaml' -o -name '*.yml' -o -name '*.gradle' \
  -o -name '*.properties' -o -name '*.txt' -o -name '*.pin' \) -print \
  | grep -v '^\./\.github/workflows/wise-build\.yml$' \
  | sort)

HITS=0
for f in $FILES; do
  n=$(grep -c -i "$SRC_NAME\|$SRC_PACKAGE" "$f" 2>/dev/null || true)
  [ -z "$n" ] && n=0
  [ "$n" = 0 ] && continue
  HITS=$((HITS+1))
  echo "  $f  ($n 行)"
done
echo
echo "命中文件数: $HITS"

if [ "$APPLY" = 0 ]; then
  echo "→ 仅审计，未修改。确认上面清单后：bash $0 --apply"
  echo "  注意：patches/ 里的补丁正文含上游路径与历史字符串，"
  echo "  替换后必须跑 bash apply.sh 验证补丁仍可应用。"
  exit 0
fi

echo "→ 开始替换…"
for f in $FILES; do
  grep -q -i "$SRC_NAME\|$SRC_PACKAGE" "$f" 2>/dev/null || continue
  cp "$f" "$f.wisebak"
  sed -i \
    -e "s|$SRC_PACKAGE|$DST_PACKAGE|g" \
    -e "s|$SRC_DIR_NAME|$DST_DIR_NAME|g" \
    -e "s|$SRC_NAME_LOWER|$DST_NAME_LOWER|g" \
    -e "s|$SRC_NAME|$DST_NAME_EN|g" \
    "$f"
done

echo "✓ 完成，原文件备份为 *.wisebak"
echo
echo "接下来必做："
echo "  1) 替换 res/mipmap-* 与 res/drawable 里的 Aerium 图标（商标限制）"
echo "  2) 核对 NOTICE / LICENSE，写自己的品牌声明"
echo "  3) bash apply.sh 验证 patches/ 仍能打到 Chromium 源码上"
echo "  4) 生成自签名 keystore，勿复用 Aerium 官方证书"
