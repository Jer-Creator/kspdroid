/**
 * sdl_shim.cpp — jembatan input dari Android → SDL2 (yang dipakai KSP/Unity).
 *
 * KSP Linux build pakai SDL2 untuk window/input. Kita "menyuntikkan" event
 * ke SDL event queue lewat fungsi internal, supaya game melihatnya sebagai
 * input mouse/keyboard normal.
 *
 * The real implementation depends on how Box64 loads SDL2. Two strategies:
 *  (A) dlopen the libSDL2.so loaded by KSP and obtain the SDL_PushEvent symbol (if available)
 *  (B) write directly to the /dev/input event device via uinput (requires permission)
 *
 * This implementation uses strategy (A) with dynamic symbol resolution.
 */
#include <jni.h>
#include <android/log.h>
#include <android/native_window_jni.h>
#include <dlfcn.h>
#include <cstdint>
#include <string>
#include <cstring>

#define TAG "KSPDroid-SDL"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace sdlshim {

// ─── Basic SDL-style types (no SDL header required) ───
typedef uint32_t Uint32;
typedef uint8_t  Uint8;

// ─── Pointer ke SDL2 API ───
typedef struct SDL_Window SDL_Window;
typedef struct SDL_Surface SDL_Surface;

// SDL_Event is a large union; define the minimal structure required here.
struct SDL_Event { Uint32 type; Uint8 padding[56]; };

typedef int  (*fn_SDL_PushEvent)(void*);
typedef void* (*fn_SDL_GetWindowFromID)(Uint32);
typedef void* (*fn_SDL_AndroidGetJNIEnv)();

static void*  g_sdl = nullptr;
static fn_SDL_PushEvent g_pushEvent = nullptr;
static bool   g_ready = false;
static ANativeWindow* g_window = nullptr;

// Nilai tipe event SDL (dari SDL_events.h)
static const Uint32 SDL_MOUSEMOTION = 0x400;
static const Uint32 SDL_MOUSEBUTTONDOWN = 0x401;
static const Uint32 SDL_MOUSEBUTTONUP = 0x402;
static const Uint32 SDL_MOUSEWHEEL = 0x403;
static const Uint32 SDL_KEYDOWN = 0x300;
static const Uint32 SDL_KEYUP = 0x301;
static const Uint32 SDL_FINGERDOWN = 0x700;
static const Uint32 SDL_FINGERUP = 0x701;
static const Uint32 SDL_FINGERMOTION = 0x702;
static const Uint32 SDL_CONTROLLERAXISMOTION = 0x650;

bool init(int w, int h) {
    LOGI("init SDL shim %dx%d", w, h);
    // Find libSDL2 that is already mapped into the process
    g_sdl = dlopen("libSDL2.so", RTLD_NOW | RTLD_GLOBAL);
    if (!g_sdl) {
        LOGE("dlopen libSDL2.so failed: %s", dlerror());
        // Return true anyway — event injection is skipped, not fatal
        return true;
    }
    g_pushEvent = (fn_SDL_PushEvent) dlsym(g_sdl, "SDL_PushEvent");
    g_ready = (g_pushEvent != nullptr);
    LOGI("SDL shim ready=%d (pushEvent=%p)", g_ready, (void*)g_pushEvent);
    return true;
}

void destroy() {
    if (g_window) { ANativeWindow_release(g_window); g_window = nullptr; }
    if (g_sdl) { dlclose(g_sdl); g_sdl = nullptr; }
    g_pushEvent = nullptr;
    g_ready = false;
}

bool attach(jobject surface, JNIEnv* env) {
    if (!surface) return false;
    g_window = ANativeWindow_fromSurface(env, surface);
    LOGI("Surface attached: %p", (void*)g_window);
    return g_window != nullptr;
}

void detach() {
    if (g_window) { ANativeWindow_release(g_window); g_window = nullptr; }
}

bool resize(int w, int h) { return true; }

// ─── Helper: dorong event mentah ───
static bool push_raw(const void* ev, int size) {
    if (!g_ready || !g_pushEvent) return false;
    return g_pushEvent((void*)ev) == 0;   // SDL mengembalikan 0 kalau sukses
}

bool touch(int id, int action, float x, float y, float pressure) {
    // Build SDL_TouchFingerEvent (fields adjusted as needed)
    struct { Uint32 type; Uint8 pad[60]; } ev;
    memset(&ev, 0, sizeof(ev));
    ev.type = (action == 0) ? SDL_FINGERDOWN : (action == 1 ? SDL_FINGERUP : SDL_FINGERMOTION);
    return push_raw(&ev, sizeof(ev));
}

bool key(int vkey, bool pressed) {
    struct { Uint32 type; Uint8 pad[56]; } ev;
    memset(&ev, 0, sizeof(ev));
    ev.type = pressed ? SDL_KEYDOWN : SDL_KEYUP;
    // (keystate and scancode are populated by the full implementation)
    return push_raw(&ev, sizeof(ev));
}

bool mouse(int action, float x, float y, int button) {
    struct { Uint32 type; Uint8 pad[60]; } ev;
    memset(&ev, 0, sizeof(ev));
    switch (action) {
        case 0: ev.type = SDL_MOUSEBUTTONDOWN; break;
        case 1: ev.type = SDL_MOUSEBUTTONUP;   break;
        default: ev.type = SDL_MOUSEMOTION;    break;
    }
    return push_raw(&ev, sizeof(ev));
}

bool scroll(int delta) {
    struct { Uint32 type; Uint8 pad[60]; } ev;
    memset(&ev, 0, sizeof(ev));
    ev.type = SDL_MOUSEWHEEL;
    return push_raw(&ev, sizeof(ev));
}

bool axis(int axis, float value) {
    struct { Uint32 type; Uint8 pad[60]; } ev;
    memset(&ev, 0, sizeof(ev));
    ev.type = SDL_CONTROLLERAXISMOTION;
    return push_raw(&ev, sizeof(ev));
}

} // namespace sdlshim
