# Copyright 2026 WISE Browser
# SPDX-License-Identifier: GPL-3.0-only

AERIUM_CORE_DIR="$SCRIPT_DIR"
mkdir -p wise
for part in api bridge defaults; do
    [ -d "$AERIUM_CORE_DIR/$part" ] && cp -r "$AERIUM_CORE_DIR/$part" wise/
done
wise_patches=("$AERIUM_CORE_DIR"/patches/*.patch)
if [ -e "${wise_patches[0]}" ]; then
    for patch in "${wise_patches[@]}"; do
        if ! git am -3 --whitespace=nowarn "$patch"; then
            echo "[wise] FATAL: core patch $(basename "$patch") did not apply" >&2
            git am --abort || true
            exit 1
        fi
    done
    echo "[wise] core patches applied: ${#wise_patches[@]}"
else
    echo "[wise] core patches applied: 0"
fi
while IFS= read -r wise_dir; do
    wise_repo=${wise_dir#"$AERIUM_CORE_DIR/patches/"}
    wise_count=0
    for patch in "$wise_dir"/*.patch; do
        if ! git -C "$wise_repo" am -3 --whitespace=nowarn "$patch"; then
            echo "[wise] FATAL: core patch $wise_repo/$(basename "$patch") did not apply" >&2
            git -C "$wise_repo" am --abort || true
            exit 1
        fi
        wise_count=$((wise_count + 1))
    done
    echo "[wise] core patches applied in $wise_repo: $wise_count"
done < <(find "$AERIUM_CORE_DIR/patches" -mindepth 2 -name '*.patch' -printf '%h\n' | sort -u)
unset wise_patches wise_dir wise_repo wise_count part
