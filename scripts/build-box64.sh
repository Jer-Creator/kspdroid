#!/bin/sh
# ─────────────────────────────────────────────────────────────
#  build-box64.sh — cross-compile Box64 untuk Android arm64
#
#  Prerequisites:
#    - Android NDK r26+ (set $ANDROID_NDK_HOME)
#    - cmake >= 3.22, git, make
#
#  Hasil: app/src/main/jniLibs/arm64-v8a/libbox64.so
# ─────────────────────────────────────────────────────────────
set -e

if [ -z "$ANDROID_NDK_HOME" ]; then
  echo "ERROR: set ANDROID_NDK_HOME to your NDK directory"
  echo "  contoh: export ANDROID_NDK_HOME=\$HOME/Android/Sdk/ndk/26.1.10909125"
  exit 1
fi

NDK="$ANDROID_NDK_HOME"
TOOLCHAIN="$NDK/build/cmake/android.toolchain.cmake"
SRC=".deps-cache/box64"
BUILD=".deps-cache/box64-build"
OUT="app/src/main/jniLibs/arm64-v8a"

if [ ! -d "$SRC" ]; then
  echo "==> Clone Box64…"
  git clone --depth 1 --branch v0.2.8 https://github.com/ptitSeb/box64.git "$SRC"
fi

echo "==> Configuring CMake for Android arm64…"
cmake -S "$SRC" -B "$BUILD" \
  -DCMAKE_TOOLCHAIN_FILE="$TOOLCHAIN" \
  -DANDROID_ABI=arm64-v8a \
  -DANDROID_PLATFORM=android-26 \
  -DCMAKE_BUILD_TYPE=Release \
  -DARM64=1 \
  -DANDROID=1 \
  -DBAD_SIGNAL=ON \
  -DNOGIT=ON \
  -DCMAKE_INSTALL_PREFIX="$BUILD/install"

echo "==> Build…"
cmake --build "$BUILD" -j"$(nproc)"

echo "==> Menyalin libbox64.so…"
mkdir -p "$OUT"
find "$BUILD" -name "libbox64.so*" -exec cp {} "$OUT/libbox64.so" \;

echo "==> Selesai: $OUT/libbox64.so"
file "$OUT/libbox64.so" 2>/dev/null || true
