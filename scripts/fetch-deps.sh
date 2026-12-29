#!/bin/sh
# ─────────────────────────────────────────────────────────────
#  fetch-deps.sh — fetch prebuilt Box64 + SDL2 for Android arm64
#
#  Copy binaries to app/src/main/jniLibs/arm64-v8a/ after
#  downloading and preparing them.
#
#  Run: sh scripts/fetch-deps.sh
# ─────────────────────────────────────────────────────────────
set -e

JNI_DIR="app/src/main/jniLibs/arm64-v8a"
CACHE_DIR=".deps-cache"
mkdir -p "$JNI_DIR" "$CACHE_DIR"

echo "==> Preparing KSPDroid dependencies"

# ─── 1. Box64 (cross-compiled untuk Android arm64) ───
# Sumber: github.com/ptitSeb/box64
# Build dgn: cmake -DANDROID=1 -DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake
BOX64_REPO="https://github.com/ptitSeb/box64.git"
BOX64_TAG="v0.2.8"

if [ ! -f "$JNI_DIR/libbox64.so" ]; then
  echo "==> Clone Box64 ($BOX64_TAG)…"
  if [ ! -d "$CACHE_DIR/box64" ]; then
    git clone --depth 1 --branch "$BOX64_TAG" "$BOX64_REPO" "$CACHE_DIR/box64"
  fi
  echo "==> Box64 will be built via the NDK (see scripts/build-box64.sh)"
  echo "    After building, copy the result to $JNI_DIR/libbox64.so"
else
  echo "==> libbox64.so already exists, skipping"
fi

# ─── 2. SDL2 (cross-compiled untuk Android arm64) ───
# Sumber: github.com/libsdl-org/SDL (branch SDL2)
SDL_REPO="https://github.com/libsdl-org/SDL.git"
SDL_TAG="release-2.30.0"

if [ ! -f "$JNI_DIR/libSDL2.so" ]; then
  echo "==> Clone SDL2 ($SDL_TAG)…"
  if [ ! -d "$CACHE_DIR/SDL" ]; then
    git clone --depth 1 --branch "$SDL_TAG" "$SDL_REPO" "$CACHE_DIR/SDL"
  fi
  echo "==> SDL2 will be built via the NDK (see scripts/build-sdl2.sh)"
  echo "    After building, copy the result to $JNI_DIR/libSDL2.so"
else
  echo "==> libSDL2.so already exists, skipping"
fi

# ─── 3. KSP Box64 runtime files (optional, from the game itself) ───
echo ""
echo "==> Important notes:"
echo "    • KSPDroid does NOT include KSP game files."
echo "    • You need a legal KSP Linux build (from Steam/GOG) copied to the phone."
echo "    • Box64 & SDL2 must be built separately via the NDK — see scripts/build-*.sh"
echo ""
echo "==> Done. Check status:"
ls -la "$JNI_DIR" 2>/dev/null || true
