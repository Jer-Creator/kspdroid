package com.kspdroid.model

/**
 * KSP installation status (Linux build).
 */
data class KspInstallation(
    val isInstalled: Boolean = false,
    val gamePath: String = "",              // folder containing KSP.x86_64
    val executablePath: String = "",        // .../KSP.x86_64
    val version: String = "",               // e.g. "1.12.5"
    val unityVersion: String = "",          // e.g. "2019.4.18f1"
    val installedMods: List<String> = emptyList(),
    val sizeBytes: Long = 0L
)

/**
 * Box64 and graphics runtime configuration for KSP.
 */
data class KspConfig(
    val deviceProfile: DeviceProfile = DeviceProfile.HELIO,
    val box64Preset: Box64Preset = Box64Preset.KSP_OPTIMIZED,
    val renderer: Renderer = Renderer.OPENGL_ES,
    val resolution: String = "960x540",
    val fullscreen: Boolean = true,
    val vsync: Boolean = false,
    val fpsLimit: Int = 30,
    val audioEnabled: Boolean = true,
    val audioDriver: AudioDriver = AudioDriver.PULSEAUDIO,
    val forceGlesVersion: Int = 32,         // GLES 3.2
    val enableZink: Boolean = false,        // OpenGL via Vulkan (when renderer=OPENGL)
    val ldPreload: List<String> = emptyList(),
    val extraEnv: Map<String, String> = emptyMap(),
    val maxPhysicsDeltaTime: Float = 0.04f, // KSP physics tuning
    val extraArgs: String = ""              // CLI arguments for KSP.x86_64
)

enum class Renderer(val label: String, val flag: String) {
    VULKAN("Vulkan (Fastest)", "-force-vulkan"),
    OPENGL("OpenGL (via Zink)", "-force-glcore"),
    OPENGL_ES("OpenGL ES", "-force-gles")
}

enum class AudioDriver(val label: String) {
    PULSEAUDIO("PulseAudio"),
    ALSA("ALSA"),
    OBOE("Oboe (low-latency)"),
    DISABLED("Disabled")
}

enum class Box64Preset(val label: String, val envVars: Map<String, String>) {
    DEFAULT("Default", emptyMap()),

    KSP_OPTIMIZED("KSP Optimized", mapOf(
        "BOX64_DYNAREC_BIGBLOCK" to "3",
        "BOX64_DYNAREC_STRONGMEM" to "0",
        "BOX64_DYNAREC_SAFEFLAGS" to "0",
        "BOX64_DYNAREC_FASTNAN" to "1",
        "BOX64_DYNAREC_FASTROUND" to "1",
        "BOX64_DYNAREC_X87DOUBLE" to "1",
        "BOX64_DYNAREC_ALIGNED_ATOMICS" to "1",
        "BOX64_DYNAREC_CALLRET" to "1",
        "BOX64_DYNAREC_WAIT" to "1",
        "BOX64_MMAP32" to "1",
        "BOX64_AVX" to "2",
        "BOX64_UNITYPLAYER" to "1"
    )),

    KSP_COMPATIBILITY("KSP Compatibility (slow, stable)", mapOf(
        "BOX64_DYNAREC_BIGBLOCK" to "0",
        "BOX64_DYNAREC_STRONGMEM" to "1",
        "BOX64_DYNAREC_SAFEFLAGS" to "2",
        "BOX64_DYNAREC_FASTNAN" to "0",
        "BOX64_DYNAREC_CALLRET" to "0"
    ))
}

/**
 * Runtime information while KSP is running.
 */
data class KspRuntimeStatus(
    val isRunning: Boolean = false,
    val pid: Int = -1,
    val fps: Int = 0,
    val framesTotal: Long = 0L,
    val uptimeMs: Long = 0L,
    val memoryMb: Int = 0,
    val scene: KspScene = KspScene.UNKNOWN
)

enum class KspScene {
    MAIN_MENU, VAB, SPH, FLIGHT, TRACKING_STATION, MAP_VIEW, UNKNOWN
}

/**
 * Mod detected in GameData/.
 */
data class KspMod(
    val name: String,
    val folderName: String,
    val version: String = "",
    val author: String = "",
    val isEnabled: Boolean = true,
    val path: String = "",
    val sizeBytes: Long = 0L
)

/**
 * Device profile — choose according to the phone chipset.
 *  • Snapdragon/Adreno → Vulkan 1280×720
 *  • Helio/MediaTek/Mali → OpenGL ES 960×540 (MediaTek Vulkan driver is slower)
 */
enum class DeviceProfile(val label: String, val summary: String) {
    SNAPDRAGON("Snapdragon (Adreno)", "Vulkan · 1280×720 · FPS 30"),
    HELIO("Helio / MediaTek (Mali)", "OpenGL ES · 960×540 · FPS 30")
}

/** Default configuration for each profile. */
fun defaultConfigFor(profile: DeviceProfile): KspConfig = when (profile) {
    DeviceProfile.SNAPDRAGON -> KspConfig(
        deviceProfile = DeviceProfile.SNAPDRAGON,
        box64Preset = Box64Preset.KSP_OPTIMIZED,
        renderer = Renderer.VULKAN,
        resolution = "1280x720",
        fpsLimit = 30
    )
    DeviceProfile.HELIO -> KspConfig(
        deviceProfile = DeviceProfile.HELIO,
        box64Preset = Box64Preset.KSP_OPTIMIZED,
        renderer = Renderer.OPENGL_ES,
        resolution = "960x540",
        fpsLimit = 30
    )
}

/** Automatically detect the profile from Build.SOC_MANUFACTURER / Build.HARDWARE. */
fun detectDeviceProfile(): DeviceProfile {
    val soc = if (android.os.Build.VERSION.SDK_INT >= 31)
        android.os.Build.SOC_MANUFACTURER.lowercase() else ""
    val hw = android.os.Build.HARDWARE.lowercase()
    return when {
        soc.contains("qualcomm") || soc.contains("snapdragon") -> DeviceProfile.SNAPDRAGON
        soc.contains("mediatek") || soc.contains("helio") -> DeviceProfile.HELIO
        hw.contains("qcom") || hw.contains("kalama") || hw.contains("lahaina") -> DeviceProfile.SNAPDRAGON
        else -> DeviceProfile.HELIO   // safe default: Mali/GLES
    }
}
