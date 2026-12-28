# KSPDroid — Kerbal Space Program untuk Android

Porting **KSP (Kerbal Space Program)** ke Android via **Box64**.
Menggunakan Linux native build KSP — **tanpa Wine**, performa jauh lebih ringan.

## Arsitektur

```
┌──────────────────────────────────┐
│   KSPDroid Launcher (Kotlin)     │ ← UI, settings, mod manager
├──────────────────────────────────┤
│   JNI Bridge (C++)               │ ← Interface native
├──────────────────────────────────┤
│   Box64                          │ ← Translasi x86_64 → ARM64
├──────────────────────────────────┤
│   SDL2                           │ ← Video, Audio, Input
├──────────────────────────────────┤
│   KSP.x86_64 + GameData/         │ ← Linux build KSP (user punya)
└──────────────────────────────────┘
```

## Kenapa tanpa Wine?

| Pendekatan | Performa | Complexity |
|---|---|---|
| KSP Windows + Wine + DXVK | ⭐⭐ | Tinggi |
| **KSP Linux + Box64** | **⭐⭐⭐⭐** | **Rendah** |

KSP punya Linux native build resmi (OpenGL, x86_64). Box64 tinggal translasi instruksi CPU tanpa perlu terjemahan API Windows.

## Touch Control Mapping (KSP-specific)

| Touch | Mapping |
|-------|---------|
| Tap | Left Click |
| Drag | Part placement / camera orbit |
| Right-click (long press) | Part menu / info |
| Two-finger drag | Camera zoom / pan |
| Pinch | Zoom in/out VAB/SPH |
| Swipe up | Throttle up |
| Swipe down | Throttle down / cut |
| Tap 2 fingers | Stage (Space) |
| 4 corner buttons | SAS, RCS, Map, Maneuver |

## Profil Perangkat (auto-detect)

| Profil | Untuk | Renderer | Resolusi | FPS |
|---|---|---|---|---|
| **Snapdragon** | Adreno GPU | Vulkan | 1280×720 | 30 |
| **Helio / MediaTek** | Mali GPU (default) | OpenGL ES (`-force-gles`) | 960×540 | 30 |

Profil dideteksi dari `Build.SOC_MANUFACTURER` dan bisa diganti di Pengaturan.

## Build Requirements
- Android Studio Hedgehog+
- Android SDK 34, NDK 26+
- CMake 3.22.1+
