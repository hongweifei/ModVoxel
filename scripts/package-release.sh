#!/bin/sh
# 将带版本的 ModVoxel 发布产物暂存到 build/release/ 下。
# 用法：scripts/package-release.sh [发布标签]
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
ROOT_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
cd "$ROOT_DIR"

OUT_DIR="$ROOT_DIR/build/release"

fail() {
    echo "error: $*" >&2
    exit 1
}

VERSION=$(grep '^modvoxel\.version=' "$ROOT_DIR/gradle.properties" | head -n 1 | cut -d= -f2 | tr -d '\r' | tr -d '[:space:]')
if [ -z "$VERSION" ]; then
    fail "modvoxel.version is missing from gradle.properties"
fi

TAG=${1:-${GITHUB_REF_NAME:-v$VERSION}}
if [ "$TAG" != "v$VERSION" ]; then
    fail "release tag '$TAG' does not match canonical version '$VERSION' (expected v$VERSION)"
fi

# 找到所需的发布输入，并在暂存任何内容之前快速失败。
DEBUG_APK=""
for candidate in "$ROOT_DIR"/modules/android/build/outputs/apk/debug/*.apk; do
    if [ -f "$candidate" ]; then
        DEBUG_APK=$candidate
        break
    fi
done
if [ -z "$DEBUG_APK" ]; then
    fail "Android debug APK not found under modules/android/build/outputs/apk/debug/*.apk"
fi

RELEASE_APK=""
for candidate in "$ROOT_DIR"/modules/android/build/outputs/apk/release/*.apk; do
    if [ -f "$candidate" ]; then
        case ${candidate##*/} in
            *unsigned*)
                RELEASE_APK=$candidate
                break
                ;;
        esac
    fi
done

DESKTOP_ZIP=""
for candidate in "$ROOT_DIR"/modules/desktop/build/distributions/*.zip; do
    if [ -f "$candidate" ]; then
        case ${candidate##*/} in
            *"$VERSION"*)
                DESKTOP_ZIP=$candidate
                break
                ;;
        esac
        if [ -z "$DESKTOP_ZIP" ]; then
            DESKTOP_ZIP=$candidate
        fi
    fi
done
if [ -z "$DESKTOP_ZIP" ]; then
    fail "desktop distribution zip not found under modules/desktop/build/distributions/*.zip"
fi

if command -v sha256sum >/dev/null 2>&1; then
    checksum() {
        sha256sum "$@"
    }
elif command -v shasum >/dev/null 2>&1; then
    checksum() {
        shasum -a 256 "$@"
    }
else
    fail "sha256sum (or shasum) is required to generate SHA256SUMS"
fi

rm -rf -- "$OUT_DIR"
mkdir -p "$OUT_DIR"

DEBUG_ASSET="ModVoxel-${VERSION}-android-debug.apk"
cp "$DEBUG_APK" "$OUT_DIR/$DEBUG_ASSET"
CHECKSUM_FILES="VERSION $DEBUG_ASSET"

RELEASE_ASSET=""
if [ -n "$RELEASE_APK" ]; then
    RELEASE_ASSET="ModVoxel-${VERSION}-android-release-unsigned.apk"
    cp "$RELEASE_APK" "$OUT_DIR/$RELEASE_ASSET"
fi

DESKTOP_ASSET="ModVoxel-${VERSION}-desktop.zip"
cp "$DESKTOP_ZIP" "$OUT_DIR/$DESKTOP_ASSET"
CHECKSUM_FILES="$CHECKSUM_FILES $DESKTOP_ASSET"

if [ -n "$RELEASE_ASSET" ]; then
    CHECKSUM_FILES="$CHECKSUM_FILES $RELEASE_ASSET"
fi

SOURCE_ASSET=""
if command -v git >/dev/null 2>&1 && git -C "$ROOT_DIR" rev-parse --is-inside-work-tree >/dev/null 2>&1; then
    SOURCE_ASSET="ModVoxel-${VERSION}-source.tar.gz"
    git -C "$ROOT_DIR" archive --format=tar.gz --prefix="ModVoxel-${VERSION}/" -o "$OUT_DIR/$SOURCE_ASSET" HEAD
    CHECKSUM_FILES="$CHECKSUM_FILES $SOURCE_ASSET"
fi

printf '%s\n' "$VERSION" > "$OUT_DIR/VERSION"

# 如果存在，提取此标签对应的变更日志部分；否则回退到默认说明。
CHANGELOG_FILE=""
for candidate in "$ROOT_DIR/CHANGELOG.md" "$ROOT_DIR/docs/CHANGELOG.md"; do
    if [ -f "$candidate" ]; then
        CHANGELOG_FILE=$candidate
        break
    fi
done

NOTES_WRITTEN=0
if [ -n "$CHANGELOG_FILE" ]; then
    if awk -v tag="$TAG" -v ver="$VERSION" '
        function escape_regex(s,    r, i, c) {
            r = ""
            for (i = 1; i <= length(s); i++) {
                c = substr(s, i, 1)
                if (index("\\^$.[]()*+?{}|", c) > 0) {
                    r = r "\\"
                }
                r = r c
            }
            return r
        }
        function matches(line, token,    t) {
            t = escape_regex(token)
            return line ~ ("^##[[:space:]]+\\[?" t "\\]?([[:space:]]|$)")
        }
        BEGIN { found = 0 }
        /^##[[:space:]]/ {
            if (found) {
                exit
            }
            if (matches($0, tag) || matches($0, ver)) {
                found = 1
                next
            }
        }
        found { print }
    ' "$CHANGELOG_FILE" > "$OUT_DIR/release-notes.md.tmp"; then
        if [ -s "$OUT_DIR/release-notes.md.tmp" ] && grep -q '[^[:space:]]' "$OUT_DIR/release-notes.md.tmp"; then
            {
                printf '# ModVoxel %s\n\n' "$TAG"
                cat "$OUT_DIR/release-notes.md.tmp"
            } > "$OUT_DIR/release-notes.md"
            NOTES_WRITTEN=1
        fi
        rm -f "$OUT_DIR/release-notes.md.tmp"
    else
        rm -f "$OUT_DIR/release-notes.md.tmp"
    fi
fi

if [ "$NOTES_WRITTEN" -eq 0 ]; then
    {
        printf '# ModVoxel %s\n\n' "$TAG"
        printf 'Release artifacts for ModVoxel %s.\n\n' "$VERSION"
        printf 'This release was built from tag `%s`.\n' "$TAG"
    } > "$OUT_DIR/release-notes.md"
fi

CHECKSUM_FILES="$CHECKSUM_FILES release-notes.md"

(
    cd "$OUT_DIR"
    # 此处有意按空白拆分参数：CHECKSUM_FILES 仅包含已暂存的资产名称。
    # shellcheck disable=SC2086
    checksum $CHECKSUM_FILES > SHA256SUMS
)

echo "Staged release artifacts in $OUT_DIR:"
for file in "$OUT_DIR"/*; do
    [ -f "$file" ] || continue
    printf '  %s\n' "${file##*/}"
done
