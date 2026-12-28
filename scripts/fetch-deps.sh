#!/bin/sh
# ─────────────────────────────────────────────────────────────
#  fetch-deps.sh — ambil prebuilt Box64 + SDL2 untuk Android arm64
#
#  Menyalin binary ke app/src/main/jniLibs/arm64-v8a/ setelah
#  di-download & disiapkan.
#
#  Jalankan: sh scripts/fetch-deps.sh
# ─────────────────────────────────────────────────────────────
set -e

JNI_DIR="app/src/main/jniLibs/arm64-v8a"
CACHE_DIR=".deps-cache"
mkdir -p "$JNI_DIR" "$CACHE_DIR"

echo "==> Menyiapkan dependensi KSPDroid"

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
  echo "==> Box64 akan di-build via NDK (lihat scripts/build-box64.sh)"
  echo "    Setelah build selesai, salin hasilnya ke $JNI_DIR/libbox64.so"
else
  echo "==> libbox64.so sudah ada, lewati"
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
  echo "==> SDL2 akan di-build via NDK (lihat scripts/build-sdl2.sh)"
  echo "    Setelah build selesai, salin hasilnya ke $JNI_DIR/libSDL2.so"
else
  echo "==> libSDL2.so sudah ada, lewati"
fi

# ─── 3. KSP Box64 runtime files (opsional, dari game sendiri) ───
echo ""
echo "==> Catatan penting:"
echo "    • KSPDroid TIDAK menyertakan file game KSP."
echo "    • Kamu perlu KSP Linux build legal (dari Steam/GOG) yang disalin ke HP."
echo "    • Box64 & SDL2 perlu di-build sendiri via NDK — lihat scripts/build-*.sh"
echo ""
echo "==> Selesai. Cek status:"
ls -la "$JNI_DIR" 2>/dev/null || true
