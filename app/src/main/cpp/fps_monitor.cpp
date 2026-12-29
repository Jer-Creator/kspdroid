/**
 * fps_monitor.cpp — baca FPS & scene dari statistik bersama.
 *
 * Note: Android Bionic does not provide shm_open(), so statistics are stored in
 * process memory (placeholder). This can later be replaced with memfd/file + inotify if
 * hook in-game tersedia.
 */
#include <android/log.h>
#include <cstdint>
#include <cstring>

#define TAG "KSPDroid-FPS"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

namespace fpsmon {

struct SharedStats {
    uint32_t magic;      // 0x4B535044 = "KSPD"
    int32_t  fps;
    int32_t  scene;      // 0=menu,1=VAB,2=SPH,3=flight,4=map,5=tracking
    uint64_t frames;
    uint32_t reserved[4];
};

static SharedStats g_stats = { 0x4B535044, 0, 0, 0, {0, 0, 0, 0} };

int read_fps() {
    return g_stats.fps;
}

int current_scene() {
    return g_stats.scene;
}

} // namespace fpsmon
