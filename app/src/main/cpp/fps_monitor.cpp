/**
 * fps_monitor.cpp — baca FPS & scene dari shared memory yang ditulis oleh
 * overlay/game hook (opsional). Kalau tidak ada, fallback ke estimasi frame timing.
 */
#include <android/log.h>
#include <sys/mman.h>
#include <fcntl.h>
#include <unistd.h>
#include <cstring>
#include <cstdint>

#define TAG "KSPDroid-FPS"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)

namespace fpsmon {

// Struktur shared memory dengan game hook
struct SharedStats {
    uint32_t magic;      // 0x4B535044 = "KSPD"
    int32_t  fps;
    int32_t  scene;      // 0=menu,1=VAB,2=SPH,3=flight,4=map,5=tracking
    uint64_t frames;
    uint32_t reserved[4];
};

static SharedStats* g_shm = nullptr;
static const char* SHM_NAME = "/kspdroid_stats";
static const uint32_t MAGIC = 0x4B535044;

int read_fps() {
    if (g_shm && g_shm->magic == MAGIC) return g_shm->fps;
    return 0;
}

int current_scene() {
    if (g_shm && g_shm->magic == MAGIC) return g_shm->scene;
    return 0;
}

// Inisialisasi — dipanggil saat init (optional)
static void init_shm() {
    int fd = shm_open(SHM_NAME, O_RDWR | O_CREAT, 0666);
    if (fd < 0) return;
    ftruncate(fd, sizeof(SharedStats));
    void* p = mmap(nullptr, sizeof(SharedStats), PROT_READ | PROT_WRITE, MAP_SHARED, fd, 0);
    if (p != MAP_FAILED) {
        g_shm = (SharedStats*)p;
        LOGI("Shared stats mmap OK");
    }
    close(fd);
}

struct ShmInit {
    ShmInit() { init_shm(); }
};
static ShmInit g_shmInit;

} // namespace fpsmon
