# KSPDroid — Kerbal Space Program for Android

Ports **KSP (Kerbal Space Program)** to Android via **Box64**.
Uses the native Linux build of KSP — **without Wine**, with significantly lower overhead.

## Architecture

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
│   KSP.x86_64 + GameData/         │ ← KSP Linux build (provided by the user)
└──────────────────────────────────┘
```

## Why without Wine?

| Approach | Performance | Complexity |
|---|---|---|
| KSP Windows + Wine + DXVK | ⭐⭐ | Tinggi |
| **KSP Linux + Box64** | **⭐⭐⭐⭐** | **Low** |

KSP has an official native Linux build (OpenGL, x86_64). Box64 only translates CPU instructions, without translating Windows APIs.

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

## Device Profiles (Auto-detected)

| Profile | For | Renderer | Resolution | FPS |
|---|---|---|---|---|
| **Snapdragon** | Adreno GPU | Vulkan | 1280×720 | 30 |
| **Helio / MediaTek** | Mali GPU (default) | OpenGL ES (`-force-gles`) | 960×540 | 30 |

The profile is detected from `Build.SOC_MANUFACTURER` and can be changed in Settings.

## Build Requirements
- Android Studio Hedgehog+
- Android SDK 34, NDK 26+
- CMake 3.22.1+
