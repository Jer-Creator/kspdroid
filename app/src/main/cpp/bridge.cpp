/**
 * KSPDroid — Main JNI Bridge
 * Menghubungkan Kotlin NativeBridge dengan Box64 runner + SDL shim.
 */
#include <jni.h>
#include <android/log.h>
#include <string>
#include <cstring>

#define TAG "KSPDroid"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

// ─── Modul eksternal ───
namespace box64 {
    bool  set_env_from_json(const std::string& json);
    bool  self_test();
    std::string version();
    int   launch(const std::string& exe, const std::string& workdir,
                 int renderer, const std::string& res, bool fullscreen,
                 const std::string& extra_args, const std::string& env_json);
    bool  stop(int pid, bool force);
    bool  alive(int pid);
    int   current_pid();
}

namespace sdlshim {
    bool init(int w, int h);
    void destroy();
    bool attach(jobject surface, JNIEnv* env);
    void detach();
    bool resize(int w, int h);
    bool touch(int id, int action, float x, float y, float pressure);
    bool key(int vkey, bool pressed);
    bool mouse(int action, float x, float y, int button);
    bool scroll(int delta);
    bool axis(int axis, float value);
}

namespace procutil {
    int  mem_mb(int pid);
}

namespace fpsmon {
    int  read_fps();
    int  current_scene();
}

// ─── State global ───
static std::string g_last_error;
static bool g_init = false;

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_nInit(JNIEnv* env, jobject, jstring filesDir, jstring cacheDir) {
    const char* fd = env->GetStringUTFChars(filesDir, nullptr);
    const char* cd = env->GetStringUTFChars(cacheDir, nullptr);
    LOGI("Init: files=%s cache=%s", fd, cd);

    setenv("BOX64_LD_LIBRARY_PATH", (std::string(fd) + "/box64").c_str(), 1);
    setenv("BOX64_PATH",             (std::string(fd) + "/box64").c_str(), 1);
    setenv("BOX64_NOBANNER", "1", 1);
    setenv("BOX64_DYNAREC", "1", 1);
    // Unity player hint — Box64 has a dedicated Unity path
    setenv("BOX64_UNITYPLAYER", "1", 1);

    env->ReleaseStringUTFChars(filesDir, fd);
    env->ReleaseStringUTFChars(cacheDir, cd);
    g_init = true;
    return JNI_TRUE;
}

// ─── Box64 ───

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_setBox64Env(JNIEnv* env, jobject, jstring json) {
    const char* j = env->GetStringUTFChars(json, nullptr);
    bool ok = box64::set_env_from_json(j);
    if (!ok) g_last_error = "setBox64Env failed";
    env->ReleaseStringUTFChars(json, j);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_testBox64(JNIEnv*, jobject) {
    return box64::self_test() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_kspdroid_native_NativeBridge_getBox64Version(JNIEnv* env, jobject) {
    return env->NewStringUTF(box64::version().c_str());
}

// ─── Launch ───

JNIEXPORT jint JNICALL
Java_com_kspdroid_native_NativeBridge_launchKsp(JNIEnv* env, jobject,
        jstring exe, jstring workdir, jint renderer, jstring res,
        jboolean fullscreen, jstring extraArgs, jstring envJson) {
    const char* e  = env->GetStringUTFChars(exe, nullptr);
    const char* wd = env->GetStringUTFChars(workdir, nullptr);
    const char* r  = env->GetStringUTFChars(res, nullptr);
    const char* ea = env->GetStringUTFChars(extraArgs, nullptr);
    const char* ej = env->GetStringUTFChars(envJson, nullptr);

    int pid = box64::launch(e, wd, renderer, r, fullscreen, ea, ej);
    if (pid <= 0) g_last_error = "launchKsp failed — check the path and Box64";

    env->ReleaseStringUTFChars(exe, e);
    env->ReleaseStringUTFChars(workdir, wd);
    env->ReleaseStringUTFChars(res, r);
    env->ReleaseStringUTFChars(extraArgs, ea);
    env->ReleaseStringUTFChars(envJson, ej);
    return pid;
}

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_stopKsp(JNIEnv*, jobject, jint pid, jboolean force) {
    return box64::stop(pid, force) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_isKspRunning(JNIEnv*, jobject, jint pid) {
    return box64::alive(pid) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_kspdroid_native_NativeBridge_getKspPid(JNIEnv*, jobject) {
    return box64::current_pid();
}

// ─── Runtime info ───

JNIEXPORT jint JNICALL
Java_com_kspdroid_native_NativeBridge_readFpsFromSharedMemory(JNIEnv*, jobject) {
    return fpsmon::read_fps();
}

JNIEXPORT jint JNICALL
Java_com_kspdroid_native_NativeBridge_readMemoryUsageMb(JNIEnv*, jobject, jint pid) {
    return procutil::mem_mb(pid);
}

JNIEXPORT jint JNICALL
Java_com_kspdroid_native_NativeBridge_getCurrentScene(JNIEnv*, jobject) {
    return fpsmon::current_scene();
}

// ─── SDL2 shim ───

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_initSDL2(JNIEnv*, jobject, jint w, jint h) {
    return sdlshim::init(w, h) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_kspdroid_native_NativeBridge_destroySDL2(JNIEnv*, jobject) {
    sdlshim::destroy();
}

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_sendTouchEvent(JNIEnv*, jobject,
        jint id, jint action, jfloat x, jfloat y, jfloat pressure) {
    return sdlshim::touch(id, action, x, y, pressure) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_sendKeyEvent(JNIEnv*, jobject, jint vkey, jboolean pressed) {
    return sdlshim::key(vkey, pressed) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_sendMouseEvent(JNIEnv*, jobject,
        jint action, jfloat x, jfloat y, jint button) {
    return sdlshim::mouse(action, x, y, button) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_sendScrollEvent(JNIEnv*, jobject, jint delta) {
    return sdlshim::scroll(delta) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_sendAxisEvent(JNIEnv*, jobject, jint axis, jfloat value) {
    return sdlshim::axis(axis, value) ? JNI_TRUE : JNI_FALSE;
}

// ─── Graphics ───

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_attachSurface(JNIEnv* env, jobject, jobject surface) {
    return sdlshim::attach(surface, env) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_kspdroid_native_NativeBridge_detachSurface(JNIEnv*, jobject) {
    sdlshim::detach();
}

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_setResolution(JNIEnv*, jobject, jint w, jint h) {
    return sdlshim::resize(w, h) ? JNI_TRUE : JNI_FALSE;
}

// ─── System ───

JNIEXPORT jboolean JNICALL
Java_com_kspdroid_native_NativeBridge_shutdown(JNIEnv*, jobject) {
    sdlshim::destroy();
    g_init = false;
    return JNI_TRUE;
}

JNIEXPORT jstring JNICALL
Java_com_kspdroid_native_NativeBridge_getLastError(JNIEnv* env, jobject) {
    return env->NewStringUTF(g_last_error.c_str());
}

} // extern "C"
