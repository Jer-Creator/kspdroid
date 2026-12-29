package com.kspdroid.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.kspdroid.model.KspScene
import com.kspdroid.native.NativeBridge
import com.kspdroid.store.GameStore
import com.kspdroid.touch.KspTouchHandler
import com.kspdroid.touch.TouchOverlayView
import java.io.File

/**
 * Game screen: SurfaceView with touch control overlay.
 * Runs KSP.x86_64 via Box64 and displays frames in the SurfaceView.
 */
class GameActivity : AppCompatActivity(), SurfaceHolder.Callback {

    private lateinit var surfaceView: SurfaceView
    private lateinit var overlay: TouchOverlayView
    private lateinit var hud: TextView
    private lateinit var store: GameStore
    private lateinit var touchHandler: KspTouchHandler

    private var gamePid = -1
    private var running = false
    private val hudHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val hudUpdater = object : Runnable {
        override fun run() {
            updateHud()
            if (running) hudHandler.postDelayed(this, 1000)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemUi()

        store = GameStore(applicationContext)
        val cfg = store.loadConfig()
        val install = store.loadInstallation()

        if (install == null || !File(install.executablePath).exists()) {
            toast("KSP installation not found")
            finish(); return
        }

        surfaceView = SurfaceView(this)
        surfaceView.holder.addCallback(this)

        overlay = TouchOverlayView(this)

        hud = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            setShadowLayer(4f, 2f, 2f, 0xFF000000.toInt())
            textSize = 11f
            setPadding(16, 16, 16, 16)
        }

        val root = FrameLayout(this)
        root.addView(surfaceView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.addView(overlay, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.addView(hud, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        setContentView(root)

        touchHandler = KspTouchHandler(1, 1).apply {
            setProfile(store.loadTouchProfile())
        }

        overlay.onTouchListener = { ev -> touchHandler.onTouch(ev) }

        // Configure Box64 and SDL before launch
        NativeBridge.setBox64Env(GameStore.envJson(cfg.box64Preset))
        NativeBridge.initSDL2(1280, 720)

        startKsp(cfg, install.executablePath, install.gamePath)
    }

    private fun startKsp(cfg: com.kspdroid.model.KspConfig, exe: String, workDir: String) {
        val renderer = when (cfg.renderer) {
            com.kspdroid.model.Renderer.VULKAN -> NativeBridge.RENDERER_VULKAN
            com.kspdroid.model.Renderer.OPENGL -> NativeBridge.RENDERER_OPENGL
            com.kspdroid.model.Renderer.OPENGL_ES -> NativeBridge.RENDERER_GLES
        }
        gamePid = NativeBridge.launchKsp(
            executablePath = exe,
            workingDir = workDir,
            renderer = renderer,
            resolution = cfg.resolution,
            fullscreen = cfg.fullscreen,
            extraArgs = cfg.extraArgs,
            envJson = GameStore.envJson(cfg.box64Preset)
        )
        running = gamePid > 0
        if (!running) {
            toast("Failed to launch KSP: ${NativeBridge.lastError}")
        } else {
            // Run a foreground service to prevent the OS from killing the game
            startForegroundService(Intent(this, com.kspdroid.service.GameRuntimeService::class.java)
                .putExtra("pid", gamePid))
            hudHandler.post(hudUpdater)
        }
        overlay.setButtons(store.loadTouchProfile().buttons)
        overlay.visibility = View.VISIBLE
    }

    private fun updateHud() {
        val fps = NativeBridge.readFpsFromSharedMemory()
        val mem = if (gamePid > 0) NativeBridge.readMemoryUsageMb(gamePid) else 0
        val sceneName = when (NativeBridge.getCurrentScene()) {
            1 -> "VAB"; 2 -> "SPH"; 3 -> "FLIGHT"; 4 -> "MAP"; 5 -> "TRACKING"; else -> "MENU"
        }
        hud.text = "$fps FPS  |  ${mem}MB  |  $sceneName  |  PID $gamePid"
        touchHandler.setScene(
            when (NativeBridge.getCurrentScene()) {
                1 -> KspScene.VAB; 2 -> KspScene.SPH; 3 -> KspScene.FLIGHT
                4 -> KspScene.MAP_VIEW; 5 -> KspScene.TRACKING_STATION; else -> KspScene.MAIN_MENU
            }
        )
        if (!NativeBridge.isKspRunning(gamePid)) stopAndExit()
    }

    // ─── Surface ───

    override fun surfaceCreated(holder: SurfaceHolder) {
        NativeBridge.attachSurface(holder.surface)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
        NativeBridge.setResolution(w, h)
        touchHandler.setScreenSize(w, h)
        overlay.setScreenSize(w, h)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        NativeBridge.detachSurface()
    }

    // ─── Physical input (external keyboard, Bluetooth mouse) ───

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        NativeBridge.sendKeyEvent(mapAndroidKey(keyCode), true)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        NativeBridge.sendKeyEvent(mapAndroidKey(keyCode), false)
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.source and android.view.InputDevice.SOURCE_MOUSE ==
            android.view.InputDevice.SOURCE_MOUSE) {
            // Scroll wheel
            if (event.action == MotionEvent.ACTION_SCROLL) {
                val v = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                NativeBridge.sendScrollEvent((v * 120).toInt())
                return true
            }
        }
        return super.onGenericMotionEvent(event)
    }

    private fun mapAndroidKey(k: Int): Int = k  // KSP vkey approximately matches Android keycode for letters

    // ─── Lifecycle ───

    override fun onPause() {
        super.onPause()
        // Do not stop the game; leave it running in the background
    }

    override fun onDestroy() {
        super.onDestroy()
        hudHandler.removeCallbacks(hudUpdater)
        if (running) NativeBridge.stopKsp(gamePid, force = false)
        NativeBridge.destroySDL2()
    }

    private fun stopAndExit() {
        running = false
        toast("KSP stopped")
        finish()
    }

    private fun hideSystemUi() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
