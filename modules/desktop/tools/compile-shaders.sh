#!/usr/bin/env bash
# 从 modules/desktop/shaders/vulkan 重新生成已提交的 SPIR-V 着色器资源。
# 需要 glslc（来自 Vulkan SDK 或 PATH）。使用 shaderc 2026.4 / glslang 11.1.0 进行测试。
# 用法：modules/desktop/tools/compile-shaders.sh [输出目录]
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source_dir="$root/shaders/vulkan"
output_dir="${1:-$root/src/main/resources/modvoxel/shaders/vulkan}"
glslc_bin="${GLSLC:-}"
if [[ -z "$glslc_bin" ]]; then
    if [[ -n "${VULKAN_SDK:-}" && -x "$VULKAN_SDK/Bin/glslc.exe" ]]; then
        glslc_bin="$VULKAN_SDK/Bin/glslc.exe"
    elif [[ -n "${VULKAN_SDK:-}" && -x "$VULKAN_SDK/bin/glslc" ]]; then
        glslc_bin="$VULKAN_SDK/bin/glslc"
    else
        glslc_bin="$(command -v glslc)"
    fi
fi

mkdir -p "$output_dir"
for stage in vert frag; do
    for name in terrain hud overlay text; do
        "$glslc_bin" --target-env=vulkan1.1 -O -o "$output_dir/$name.$stage.spv" "$source_dir/$name.$stage"
    done
done
echo "SPIR-V shaders written to $output_dir"
