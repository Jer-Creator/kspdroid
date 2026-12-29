/**
 * box64_runner.cpp — runs KSP.x86_64 (Linux ELF x86_64) via Box64 on Android ARM64.
 *
 * Strategi:
 *  1. fork() → child
 *  2. child: set up the environment (LD_LIBRARY_PATH, BOX64_*), chdir to the working directory,
 *     exec box64 <KSP.x86_64> <args>
 *  3. parent: kembalikan PID
 *
 * The Box64 binary and libraries are stored in filesDir/box64/ (extracted from assets during installation).
 */
#include <jni.h>
#include <android/log.h>
#include <string>
#include <vector>
#include <map>
#include <sstream>
#include <cstdlib>
#include <cstring>
#include <cstdio>
#include <cerrno>
#include <unistd.h>
#include <sys/wait.h>
#include <sys/types.h>
#include <signal.h>
#include <fcntl.h>

#define TAG "KSPDroid-Box64"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace box64 {

static std::string g_box64_bin;      // path ke binary box64
static int         g_pid = -1;

// ─── JSON parser minimal (untuk env vars) ───
static std::map<std::string, std::string> parse_flat_json(const std::string& j) {
    std::map<std::string, std::string> out;
    size_t i = 0;
    while ((i = j.find('"', i)) != std::string::npos) {
        size_t ks = i + 1;
        size_t ke = j.find('"', ks);
        if (ke == std::string::npos) break;
        std::string key = j.substr(ks, ke - ks);
        size_t colon = j.find(':', ke);
        if (colon == std::string::npos) break;
        size_t vs = j.find('"', colon);
        if (vs == std::string::npos) break;
        size_t ve = j.find('"', vs + 1);
        if (ve == std::string::npos) break;
        out[key] = j.substr(vs + 1, ve - vs - 1);
        i = ve + 1;
    }
    return out;
}

bool set_env_from_json(const std::string& json) {
    auto map = parse_flat_json(json);
    for (auto& [k, v] : map) {
        LOGI("  env %s=%s", k.c_str(), v.c_str());
        setenv(k.c_str(), v.c_str(), 1);
    }
    return true;
}

bool self_test() {
    // Check that the Box64 binary exists and is executable
    if (g_box64_bin.empty()) return false;
    return access(g_box64_bin.c_str(), X_OK) == 0;
}

std::string version() {
    // Jalankan `box64 -v` singkat
    if (g_box64_bin.empty()) return "box64 (not extracted)";
    FILE* p = popen((g_box64_bin + " --version 2>&1 | head -1").c_str(), "r");
    if (!p) return "unknown";
    char buf[256] = {0};
    if (fgets(buf, sizeof(buf), p)) {}
    pclose(p);
    std::string s(buf);
    while (!s.empty() && (s.back() == '\n' || s.back() == '\r')) s.pop_back();
    return s.empty() ? "box64" : s;
}

void set_box64_binary(const std::string& path) { g_box64_bin = path; }

int launch(const std::string& exe, const std::string& workdir,
           int renderer, const std::string& res, bool fullscreen,
           const std::string& extra_args, const std::string& env_json) {

    // Resolve environment variables from JSON
    set_env_from_json(env_json);

    // Flag renderer
    std::string rflag;
    switch (renderer) {
        case 0: rflag = "-force-vulkan"; break;
        case 1: rflag = "-force-glcore";  setenv("MESA_GL_VERSION_OVERRIDE", "4.5", 1); break;
        case 2: rflag = "-force-gles";    break;
        default: rflag = "-force-vulkan";
    }

    std::string sflag = fullscreen ? "-screen-fullscreen 1" : "-screen-fullscreen 0";
    std::string resflag = "-screen-width " + res.substr(0, res.find('x'))
                        + " -screen-height " + res.substr(res.find('x') + 1);

    // Env tambahan untuk integrasi Android graphics
    setenv("SDL_VIDEODRIVER", "android", 1);
    setenv("SDL_AUDIODRIVER", "android", 1);
    setenv("SDL_ANDROID_BLOCK_ON_PAUSE", "0", 1);
    setenv("SDL_TOUCH_MOUSE_EVENTS", "0", 1);   // kita handle touch manual
    setenv("MESA_LOADER_DRIVER_OVERRIDE", "zink", renderer == 1 ? 1 : 0);
    setenv("GALLIUM_DRIVER", "zink", renderer == 1 ? 1 : 0);
    setenv("TU_DEBUG", "noconform", 0);

    // Bangun argv: box64 [args] <exe> [rflag] [res] [fullscreen] [extra]
    std::vector<std::string> args;
    args.push_back(g_box64_bin.empty() ? "box64" : g_box64_bin);
    args.push_back(exe);
    args.push_back(rflag);
    args.push_back("-screen-width");  args.push_back(res.substr(0, res.find('x')));
    args.push_back("-screen-height"); args.push_back(res.substr(res.find('x') + 1));
    if (fullscreen) args.push_back("-screen-fullscreen");
    if (!extra_args.empty()) args.push_back(extra_args);

    std::vector<char*> argv;
    for (auto& a : args) argv.push_back(const_cast<char*>(a.c_str()));
    argv.push_back(nullptr);

    LOGI("Launching: %s", exe.c_str());
    pid_t pid = fork();
    if (pid < 0) {
        LOGE("fork() failed: %s", strerror(errno));
        return -1;
    }
    if (pid == 0) {
        // ─── Child ───
        if (!workdir.empty()) {
            if (chdir(workdir.c_str()) != 0)
                LOGE("chdir(%s) failed", workdir.c_str());
        }
        execvp(argv[0], argv.data());
        LOGE("execvp failed: %s", strerror(errno));
        _exit(127);
    }

    // ─── Parent ───
    g_pid = pid;
    LOGI("Box64 started, PID=%d", pid);
    return pid;
}

bool stop(int pid, bool force) {
    if (pid <= 0) return false;
    int sig = force ? SIGKILL : SIGTERM;
    if (kill(pid, sig) != 0) {
        // Try to terminate the entire process group
        kill(-pid, sig);
    }
    if (g_pid == pid) g_pid = -1;
    return true;
}

bool alive(int pid) {
    if (pid <= 0) return false;
    // kill(pid, 0) mengembalikan 0 kalau proses ada
    return kill(pid, 0) == 0;
}

int current_pid() { return g_pid; }

} // namespace box64
