cmake_minimum_required(VERSION 3.22.1)
project("kspdroid" VERSION 1.0.0 LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# ─── Sumber JNI bridge kita ───
set(KSP_SOURCES
    bridge.cpp
    box64_runner.cpp
    sdl_shim.cpp
    proc_utils.cpp
    fps_monitor.cpp
)

add_library(kspdroid SHARED ${KSP_SOURCES})

find_library(ANDROID_LIB android)
find_library(LOG_LIB log)
find_library(EGL_LIB EGL)
find_library(GLES_LIB GLESv3)
find_library(VULKAN_LIB vulkan)

target_link_libraries(kspdroid
    ${ANDROID_LIB}
    ${LOG_LIB}
    ${EGL_LIB}
    ${GLES_LIB}
    ${VULKAN_LIB}
    dl m c
)

target_include_directories(kspdroid PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})

target_compile_options(kspdroid PRIVATE
    -Wall -Wextra -Wno-unused-parameter
    -fvisibility=hidden -fstack-protector-strong
)

target_compile_definitions(kspdroid PRIVATE
    KSPDROID_VERSION="${PROJECT_VERSION}"
)

# ─── Catatan ───
# libbox64.so dan libSDL2.so disalin ke jniLibs/arm64-v8a/ sebagai
# prebuilt binary hasil cross-compile. Keduanya di-load via dlopen()
# saat runtime dari bridge.cpp, bukan di-link statis, agar APK tetap ramping.
