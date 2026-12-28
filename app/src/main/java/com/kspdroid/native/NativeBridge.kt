package com.kspdroid.native

/**
 * JNI bridge ke native C++ untuk menjalankan KSP (Linux x86_64) via Box64.
 *
 * libkspdroid.so = library inti (JNI bridge) — wajib ada.
 * libSDL2.so / libbox64.so = opsional; bila belum ada, app tetap jalan
 * dalam mode terbatas (UI terbuka, tombol Play belum berfungsi).
 */
object NativeBridge {

    private var initialized = false

    /** Pesan error terakhir — aman dibaca walau library gagal dimuat. */
    var lastError: String = ""
        private set

    @JvmStatic
    fun init(filesDir: String, cacheDir: String): Boolean {
        if (initialized) return true

        // 1) Library inti + STL
        try {
            System.loadLibrary("c++_shared")
            System.loadLibrary("kspdroid")
        } catch (e: UnsatisfiedLinkError) {
            lastError = "libkspdroid gagal dimuat: ${e.message}"
            android.util.Log.e("NativeBridge", lastError)
            return false
        }

        // 2) Library opsional — hilang tidak menggagalkan init
        for (lib in listOf("SDL2", "box64")) {
            try {
                System.loadLibrary(lib)
            } catch (e: UnsatisfiedLinkError) {
                android.util.Log.w("NativeBridge", "$lib tidak tersedia (opsional): ${e.message}")
            }
        }

        initialized = try {
            nInit(filesDir, cacheDir)
        } catch (t: Throwable) {
            lastError = t.message ?: "nInit() gagal"
            false
        }
        return initialized
    }

    fun isInitialized(): Boolean = initialized

    // ─── Environment / Box64 ───
    external fun setBox64Env(envJson: String): Boolean
    external fun testBox64(): Boolean
    external fun getBox64Version(): String

    // ─── Game Launch ───
    external fun launchKsp(
        executablePath: String,
        workingDir: String,
        renderer: Int,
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
    external fun getCurrentScene(): Int

    // ─── Input (SDL2 injection) ───
    external fun initSDL2(width: Int, height: Int): Boolean
    external fun destroySDL2()
    external fun sendTouchEvent(pointerId: Int, action: Int, x: Float, y: Float, pressure: Float): Boolean
    external fun sendKeyEvent(vkey: Int, pressed: Boolean): Boolean
    external fun sendMouseEvent(action: Int, x: Float, y: Float, button: Int): Boolean
    external fun sendScrollEvent(delta: Int): Boolean
    external fun sendAxisEvent(axis: Int, value: Float): Boolean

    // ─── Graphics ───
    external fun attachSurface(surface: android.view.Surface): Boolean
    external fun detachSurface()
    external fun setResolution(width: Int, height: Int): Boolean

    // ─── System ───
    private external fun nInit(filesDir: String, cacheDir: String): Boolean
    external fun shutdown(): Boolean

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
