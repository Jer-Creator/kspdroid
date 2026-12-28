package com.kspdroid.ui

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import androidx.appcompat.app.AppCompatActivity
import com.kspdroid.R
import com.kspdroid.model.*
import com.kspdroid.store.GameStore
import com.kspdroid.native.NativeBridge

/**
 * Layar pengaturan: profil perangkat (Snapdragon / Helio), renderer,
 * resolusi, preset Box64, FPS.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var store: GameStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GameStore(applicationContext)
        val cfg = store.loadConfig()

        setContentView(R.layout.activity_settings)

        val profileSpinner = findViewById<android.widget.Spinner>(R.id.spinnerProfile)
        val rendererSpinner = findViewById<android.widget.Spinner>(R.id.spinnerRenderer)
        val presetSpinner = findViewById<android.widget.Spinner>(R.id.spinnerPreset)
        val resSpinner = findViewById<android.widget.Spinner>(R.id.spinnerResolution)
        val fpsSpinner = findViewById<android.widget.Spinner>(R.id.spinnerFps)
        val cbVsync = findViewById<android.widget.CheckBox>(R.id.cbVsync)
        val cbAudio = findViewById<android.widget.CheckBox>(R.id.cbAudio)
        val cbZink = findViewById<android.widget.CheckBox>(R.id.cbZink)
        val btnSave = findViewById<android.widget.Button>(R.id.btnSave)
        val tvVersion = findViewById<android.widget.TextView>(R.id.tvNativeVersion)

        // ── Profil perangkat ──
        val profiles = DeviceProfile.values()
        profileSpinner.adapter = android.widget.ArrayAdapter(this,
            android.R.layout.simple_spinner_dropdown_item, profiles.map { it.label })
        profileSpinner.setSelection(profiles.indexOf(cfg.deviceProfile).coerceAtLeast(0))

        // ── Renderer ──
        val renderers = Renderer.values()
        rendererSpinner.adapter = android.widget.ArrayAdapter(this,
            android.R.layout.simple_spinner_dropdown_item, renderers.map { it.label })
        rendererSpinner.setSelection(renderers.indexOf(cfg.renderer))

        // ── Preset Box64 ──
        val presets = Box64Preset.values()
        presetSpinner.adapter = android.widget.ArrayAdapter(this,
            android.R.layout.simple_spinner_dropdown_item, presets.map { it.label })
        presetSpinner.setSelection(presets.indexOf(cfg.box64Preset))

        // ── Resolusi ──
        val resolutions = listOf("800x600", "960x540", "1024x576", "1280x720", "1600x900", "1920x1080")
        resSpinner.adapter = android.widget.ArrayAdapter(this,
            android.R.layout.simple_spinner_dropdown_item, resolutions)
        resSpinner.setSelection(resolutions.indexOf(cfg.resolution).coerceAtLeast(1))

        // ── FPS ──
        val fpsOpts = listOf(24, 30, 45, 60)
        fpsSpinner.adapter = android.widget.ArrayAdapter(this,
            android.R.layout.simple_spinner_dropdown_item, fpsOpts.map { "$it FPS" })
        fpsSpinner.setSelection(fpsOpts.indexOf(cfg.fpsLimit).coerceAtLeast(1))

        cbVsync.isChecked = cfg.vsync
        cbAudio.isChecked = cfg.audioEnabled
        cbZink.isChecked = cfg.enableZink

        // Pilih profil → langsung set default renderer/resolusi/FPS.
        // Guard: callback awal Spinner (saat layout) tidak boleh menimpa config tersimpan.
        var lastProfile = cfg.deviceProfile
        profileSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                val p = profiles[pos]
                if (p == lastProfile) return
                lastProfile = p
                val d = defaultConfigFor(p)
                rendererSpinner.setSelection(renderers.indexOf(d.renderer).coerceAtLeast(0))
                resSpinner.setSelection(resolutions.indexOf(d.resolution).coerceAtLeast(0))
                fpsSpinner.setSelection(fpsOpts.indexOf(d.fpsLimit).coerceAtLeast(0))
                cbZink.isChecked = d.enableZink
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        tvVersion.text = "Box64: ${NativeBridge.getBox64Version()}"

        btnSave.setOnClickListener {
            val newCfg = cfg.copy(
                deviceProfile = profiles[profileSpinner.selectedItemPosition],
                renderer = renderers[rendererSpinner.selectedItemPosition],
                box64Preset = presets[presetSpinner.selectedItemPosition],
                resolution = resolutions[resSpinner.selectedItemPosition],
                fpsLimit = fpsOpts[fpsSpinner.selectedItemPosition],
                vsync = cbVsync.isChecked,
                audioEnabled = cbAudio.isChecked,
                enableZink = cbZink.isChecked
            )
            store.saveConfig(newCfg)
            NativeBridge.setBox64Env(GameStore.envJson(newCfg.box64Preset))
            android.widget.Toast.makeText(this, "Pengaturan disimpan", android.widget.Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
