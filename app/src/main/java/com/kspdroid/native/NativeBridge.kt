package com.kspdroid.native

/**
 * JNI bridge ke native C++ untuk menjalankan KSP (Linux x86_64) via Box64.
 *
 * Native libs di jniLibs/arm64-v8a/:
 *   - libc++_shared.so   (Android STL)
 *   - libbox64.so        (x86_64 → ARM64 translator)
 *   - libSDL2.so         (video/audio/input)
 *   - libkspdroid.so     (JNI bridge kita)
 */
object NativeBridge {

    private var initialized = false

    fun init(filesDir: String, cacheDir: String): Boolean {
        if (initialized) return true
        return try {
            System.loadLibrary("c++_shared")
            System.loadLibrary("SDL2")
            System.loadLibrary("box64")
            System.loadLibrary("kspdroid")
            initialized = nInit(filesDir, cacheDir)
            initialized
        } catch (e: UnsatisfiedLinkError) {
            android.util.Log.e("NativeBridge", "Gagal load native lib: ${e.message}", e)
            false
        }
    }

    // ─── Environment / Box64 ───
    /** Set environment variables Box64 dari JSON preset. */
    external fun setBox64Env(envJson: String): Boolean
    /** Verifikasi Box64 bisa jalan dengan binary test. */
    external fun testBox64(): Boolean
    /** Dapatkan versi Box64. */
    external fun getBox64Version(): String

    // ─── Game Launch ───
    /**
     * Jalankan KSP.x86_64 via Box64.
     * @return PID proses, atau -1 kalau gagal.
     */
    external fun launchKsp(
        executablePath: String,
        workingDir: String,
        renderer: Int,            // 0=Vulkan, 1=OpenGL/Zink, 2=GLES
        resolution: String,
        fullscreen: Boolean,
        extraArgs: String,
        envJson: String
    ): Int

    external fun stopKsp(pid: Int, force: Boolean): Boolean
    external fun isKspRunning(pid: Int): Boolean
    external fun getKspPid(): Int

    // ─── Runtime info ───
    external fun readFpsFromSharedMemory(): Int
    external fun readMemoryUsageMb(pid: Int): Int
    external fun getCurrentScene(): Int   // 0=menu,1=VAB,2=SPH,3=flight,4=map,5=tracking

    // ─── Input (SDL2 injection) ───
    external fun initSDL2(width: Int, height: Int): Boolean
    external fun destroySDL2()
    external fun sendTouchEvent(pointerId: Int, action: Int, x: Float, y: Float, pressure: Float): Boolean
    external fun sendKeyEvent(vkey: Int, pressed: Boolean): Boolean
    external fun sendMouseEvent(action: Int, x: Float, y: Float, button: Int): Boolean
    external fun sendScrollEvent(delta: Int): Boolean
    /** Analog axis untuk pitch/yaw/roll (nilai -1..1). */
    external fun sendAxisEvent(axis: Int, value: Float): Boolean

    // ─── Graphics ───
    external fun attachSurface(surface: android.view.Surface): Boolean
    external fun detachSurface()
    external fun setResolution(width: Int, height: Int): Boolean

    // ─── System ───
    private external fun nInit(filesDir: String, cacheDir: String): Boolean
    external fun shutdown(): Boolean
    external fun getLastError(): String

    // ─── Konstanta (object tidak boleh punya companion object) ───
    const val TOUCH_DOWN = 0
    const val TOUCH_UP = 1
    const val TOUCH_MOVE = 2
    const val MOUSE_DOWN = 0
    const val MOUSE_UP = 1
    const val MOUSE_MOVE = 2

    const val RENDERER_VULKAN = 0
    const val RENDERER_OPENGL = 1
    const val RENDERER_GLES = 2
}
