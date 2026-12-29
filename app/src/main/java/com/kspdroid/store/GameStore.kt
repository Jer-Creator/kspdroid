package com.kspdroid.store

import android.content.Context
import com.google.gson.Gson
import com.kspdroid.model.*
import java.io.File

/**
 * Stores KSP configuration, installation, and touch profile in SharedPreferences and JSON files.
 */
class GameStore(private val ctx: Context) {

    private val prefs = ctx.getSharedPreferences("kspdroid", Context.MODE_PRIVATE)
    private val gson = Gson()

    // ─── Instalasi ───
    fun saveInstallation(i: KspInstallation) {
        prefs.edit().putString(KEY_INSTALL, gson.toJson(i)).apply()
    }

    fun loadInstallation(): KspInstallation? =
        prefs.getString(KEY_INSTALL, null)?.let { gson.fromJson(it, KspInstallation::class.java) }

    // ─── Config ───
    fun saveConfig(c: KspConfig) {
        prefs.edit().putString(KEY_CONFIG, gson.toJson(c)).apply()
    }

    fun loadConfig(): KspConfig =
        prefs.getString(KEY_CONFIG, null)?.let { gson.fromJson(it, KspConfig::class.java) }
            ?: defaultConfigFor(detectDeviceProfile())

    // ─── Touch Profile ───
    fun saveTouchProfile(p: KspTouchProfile) {
        prefs.edit().putString(KEY_TOUCH, gson.toJson(p)).apply()
    }

    fun loadTouchProfile(): KspTouchProfile =
        prefs.getString(KEY_TOUCH, null)?.let { gson.fromJson(it, KspTouchProfile::class.java) }
            ?: KspTouchProfile()

    // ─── Scan mods from GameData/ ───
    fun scanMods(gamePath: String): List<KspMod> {
        val gd = File(gamePath, "GameData")
        if (!gd.exists() || !gd.isDirectory) return emptyList()
        return gd.listFiles { f -> f.isDirectory }?.map { dir ->
            val versionFile = File(dir, "version.txt")
            val version = if (versionFile.exists()) versionFile.readText().trim() else ""
            KspMod(name = dir.name, folderName = dir.name, version = version,
                path = dir.absolutePath, sizeBytes = dir.walkTopDown().sumOf { it.length() })
        }?.sortedBy { it.name.lowercase() } ?: emptyList()
    }

    companion object {
        private const val KEY_INSTALL = "ksp_installation"
        private const val KEY_CONFIG = "ksp_config"
        private const val KEY_TOUCH = "ksp_touch_profile"

        /** Serialize Box64 preset environment variables to JSON for native code. */
        fun envJson(p: Box64Preset): String = Gson().toJson(p.envVars)
    }
}
