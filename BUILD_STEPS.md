# Build Guide KSPDroid (untuk pemula)

## Ringkasan
KSPDroid = launcher Android untuk menjalankan **KSP Linux build** via **Box64**.
Kamu tetap perlu **KSP Linux build legal** (dari Steam/GOG) — app ini TIDAK menyertakan file game.

---

## 1. Prasyarat di PC kamu

- **Android Studio** (Hedgehog 2023.1.1 atau lebih baru)
- **Android SDK 34** (bisa install via Android Studio SDK Manager)
- **Android NDK r26+** (Sdk Manager → SDK Tools → NDK)
- **CMake 3.22.1+**
- **Git** + terminal

## 2. Buka project

1. Taruh folder `KSPDroid/` di PC kamu
2. Android Studio → **Open** → pilih folder `KSPDroid`
3. Tunggu Gradle sync selesai

## 3. Build Box64 + SDL2 (sekali saja)

```bash
# Di terminal dalam folder KSPDroid
export ANDROID_NDK_HOME=$HOME/Android/Sdk/ndk/26.1.10909125

# Clone & build Box64 → app/src/main/jniLibs/arm64-v8a/libbox64.so
sh scripts/build-box64.sh

# Build SDL2 → app/src/main/jniLibs/arm64-v8a/libSDL2.so
sh scripts/build-sdl2.sh
```

> **Catatan:** build Box64 butuh waktu 10–30 menit. Ini cross-compile biasa,
> wajar lambat. SDL2 lebih cepat.

## 4. Siapkan file KSP di HP

KSP Linux build, salin ke penyimpanan HP, misalnya folder:
```
/storage/emulated/0/KSP/
├── KSP.x86_64          ← executable utama
├── KSP_Data/           ← aset Unity
├── GameData/           ← tempat mod
└── build.txt           ← versi
```

## 5. Build & install APK

- Android Studio → **Build** → **Build APK(s)** → dapatkan APK di `app/build/outputs/apk/`
- Install ke HP
- Buka app → izinkan akses storage → **Pilih Folder KSP** → arahkan ke folder KSP

## 6. Main!

- Tekan **▶ MULAI KSP**
- Layar game muncul dengan overlay touch control di atasnya
- Gunakan tombol virtual: throttle, stage, SAS, RCS, map, zoom, time warp

---

## Troubleshooting

| Masalah | Solusi |
|---------|--------|
| "Native layer gagal dimuat" | Pastikan `libbox64.so`, `libSDL2.so`, `libkspdroid.so` ada di jniLibs sebelum build |
| KSP crash saat load | Coba preset Box64 "Compatibility" di Pengaturan |
| Layar hitam | Ganti renderer ke OpenGL (Zink) atau turunkan resolusi |
| Game lambat | Set FPS cap 30, matikan VSync, turunkan resolusi ke 1024x576 |

---

## Legal
KSPDroid tidak menyertakan file game. Kamu wajib punya salinan KSP Linux yang legal.
Proyek ini untuk penggunaan pribadi.