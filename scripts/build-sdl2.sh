#!/bin/sh
# ─────────────────────────────────────────────────────────────
#  build-sdl2.sh — cross-compile SDL2 untuk Android arm64
#
#  Prerequisites: Android NDK r26+ ($ANDROID_NDK_HOME), cmake, git
#  Hasil: app/src/main/jniLibs/arm64-v8a/libSDL2.so
# ─────────────────────────────────────────────────────────────
set -e

if [ -z "$ANDROID_NDK_HOME" ]; then
  echo "ERROR: set ANDROID_NDK_HOME dulu"
  exit 1
fi

NDK="$ANDROID_NDK_HOME"
TOOLCHAIN="$NDK/build/cmake/android.toolchain.cmake"
SRC=".deps-cache/SDL"
BUILD=".deps-cache/SDL-build"
OUT="app/src/main/jniLibs/arm64-v8a"

if [ ! -d "$SRC" ]; then
  echo "==> Clone SDL2…"
  git clone --depth 1 --branch release-2.30.0 https://github.com/libsdl-org/SDL.git "$SRC"
fi

echo "==> Configuring…"
cmake -S "$SRC" -B "$BUILD" \
  -DCMAKE_TOOLCHAIN_FILE="$TOOLCHAIN" \
  -DANDROID_ABI=arm64-v8a \
  -DANDROID_PLATFORM=android-26 \
  -DCMAKE_BUILD_TYPE=Release \
  -DSDL_SHARED=ON \
  -DSDL_STATIC=OFF \
  -DSDL_TEST=OFF \
  -DSDL_ANDROID_JAVA_SOURCE_DIR=""

echo "==> Build…"
cmake --build "$BUILD" -j"$(nproc)"

echo "==> Copy libSDL2.so…"
mkdir -p "$OUT"
find "$BUILD" -name "libSDL2.so" -exec cp {} "$OUT/libSDL2.so" \;

echo "==> Selesai: $OUT/libSDL2.so"
