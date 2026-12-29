# KSPDroid Build Guide (for Beginners)

## Overview
KSPDroid is an Android launcher for running the **KSP Linux build** via **Box64**.
You still need a **legal KSP Linux build** (from Steam/GOG) — this app does **not** include game files.

---

## 1. PC Prerequisites

- **Android Studio** (Hedgehog 2023.1.1 atau lebih baru)
- **Android SDK 34** (bisa install via Android Studio SDK Manager)
- **Android NDK r26+** (Sdk Manager → SDK Tools → NDK)
- **CMake 3.22.1+**
- **Git** + terminal

## 2. Open the Project

1. Place the `KSPDroid/` folder on your PC
2. Android Studio → **Open** → select the `KSPDroid` folder
3. Wait for Gradle sync to finish

## 3. Build Box64 + SDL2 (One Time)

```bash
# In the terminal inside the KSPDroid folder
export ANDROID_NDK_HOME=$HOME/Android/Sdk/ndk/26.1.10909125

# Clone & build Box64 → app/src/main/jniLibs/arm64-v8a/libbox64.so
sh scripts/build-box64.sh

# Build SDL2 → app/src/main/jniLibs/arm64-v8a/libSDL2.so
sh scripts/build-sdl2.sh
```

> **Note:** Building Box64 takes 10–30 minutes. This is a normal cross-compilation
> and may be slow. SDL2 builds faster.

## 4. Prepare the KSP Files on the Phone

Copy the KSP Linux build to the phone storage, for example:
```
/storage/emulated/0/KSP/
├── KSP.x86_64          ← main executable
├── KSP_Data/           ← Unity assets
├── GameData/           ← mods directory
└── build.txt           ← version
```

## 5. Build and Install the APK

- Android Studio → **Build** → **Build APK(s)** → find the APK in `app/build/outputs/apk/`
- Install it on the phone
- Open the app → grant storage access → **Select KSP Folder** → choose the KSP folder

## 6. Play!

- Tap **▶ START KSP**
- The game screen appears with a touch-control overlay
- Use the virtual buttons: throttle, stage, SAS, RCS, map, zoom, time warp

---

## Troubleshooting

| Issue | Solution |
|---------|--------|
| "Native layer failed to load" | Make sure `libbox64.so`, `libSDL2.so`, and `libkspdroid.so` are in jniLibs before building |
| KSP crashes while loading | Try the Box64 "Compatibility" preset in Settings |
| Black screen | Switch the renderer to OpenGL (Zink) or lower the resolution |
| Game is slow | Set the FPS cap to 30, disable VSync, and lower the resolution to 1024x576 |

---

## Legal
KSPDroid does not include game files. You must own a legal copy of KSP for Linux.
This project is intended for personal use.