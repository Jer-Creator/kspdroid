package com.kspdroid.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.kspdroid.databinding.ActivityMainBinding
import com.kspdroid.model.KspConfig
import com.kspdroid.model.KspInstallation
import com.kspdroid.native.NativeBridge
import com.kspdroid.store.GameStore
import java.io.File

/**
 * Layar utama: deteksi instalasi KSP, konfigurasi, dan tombol Play.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var store: GameStore
    private var detection: KspInstallation = KspInstallation()

    private val pickGameFolder = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let { onGameFolderPicked(it) } }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* tidak fatal kalau ditolak */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        store = GameStore(applicationContext)

        // Inisialisasi native layer
        if (!NativeBridge.init(filesDir.absolutePath, cacheDir.absolutePath)) {
            toast("Native layer gagal dimuat: ${NativeBridge.lastError}")
        }

        requestPermissionsIfNeeded()
        setupUi()
        autoDetectKsp()
    }

    private fun setupUi() {
        binding.btnPickFolder.setOnClickListener {
            pickGameFolder.launch(null)
        }

        binding.btnPlay.setOnClickListener {
            if (!detection.isInstalled) {
                toast("Pilih folder KSP terlebih dahulu")
                return@setOnClickListener
            }
            startActivity(Intent(this, GameActivity::class.java))
        }

        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        binding.btnGamedata.setOnClickListener {
            openFolder(File(detection.gamePath, "GameData"))
        }

        binding.btnVerify.setOnClickListener { verifyInstallation() }
    }

    private fun autoDetectKsp() {
        binding.tvStatus.text = "Mencari instalasi KSP…"
        val candidates = listOf(
            File(Environment.getExternalStorageDirectory(), "KSP"),
            File(Environment.getExternalStorageDirectory(), "Games/KSP"),
            File(getExternalFilesDir(null), "ksp"),
            File("/sdcard/KSP")
        )
        val found = candidates.firstOrNull { File(it, "KSP.x86_64").exists() }
        if (found != null) {
            detection = (store.loadInstallation() ?: KspInstallation()).copy(
                isInstalled = true,
                gamePath = found.absolutePath,
                executablePath = File(found, "KSP.x86_64").absolutePath
            )
            renderStatus()
        } else {
            val saved = store.loadInstallation()
            if (saved != null && File(saved.executablePath).exists()) {
                detection = saved
                renderStatus()
            } else {
                binding.tvStatus.text = "KSP belum terdeteksi. Tekan 'Pilih Folder KSP' untuk menunjuk folder berisi KSP.x86_64."
                renderConfig()
            }
        }
    }

    private fun onGameFolderPicked(uri: Uri) {
        val path = uri.path ?: return
        // Coba beberapa pola path content:// → filesystem
        val real = resolvePath(uri) ?: path
        val exe = File(real, "KSP.x86_64")
        if (!exe.exists()) {
            toast("KSP.x86_64 tidak ada di folder ini")
            return
        }
        detection = KspInstallation(
            isInstalled = true,
            gamePath = real,
            executablePath = exe.absolutePath,
            version = readVersion(File(real, "build.txt")),
            unityVersion = readUnityVersion(File(real, "KSP_Data/globalgamemanagers"))
        )
        store.saveInstallation(detection)
        renderStatus()
        toast("KSP terdeteksi: ${detection.version}")
    }

    private fun verifyInstallation() {
        val exe = File(detection.executablePath)
        val dataDir = File(detection.gamePath, "KSP_Data")
        val gd = File(detection.gamePath, "GameData")
        val ok = exe.exists() && dataDir.exists()
        val mods = if (gd.exists()) gd.listFiles()?.count { it.isDirectory } ?: 0 else 0
        detection = detection.copy(installedMods = List(mods) { "mod$it" })
        renderStatus()
        toast(if (ok) "Instalasi valid. $mods folder di GameData." else "File game tidak lengkap!")
    }

    private fun renderStatus() {
        binding.tvStatus.text = buildString {
            appendLine("✅ KSP terdeteksi")
            appendLine("Path : ${detection.gamePath}")
            appendLine("Versi: ${detection.version.ifEmpty { "-" }}")
            appendLine("Unity: ${detection.unityVersion.ifEmpty { "-" }}")
        }
        binding.btnPlay.isEnabled = true
        renderConfig()
    }

    private fun renderConfig() {
        val cfg = store.loadConfig()
        binding.tvConfig.text = buildString {
            appendLine("Profil   : ${cfg.deviceProfile.label}")
            appendLine("Renderer : ${cfg.renderer.label}")
            appendLine("Resolusi : ${cfg.resolution}")
            appendLine("Box64    : ${cfg.box64Preset.label}")
            appendLine("Batas FPS: ${cfg.fpsLimit}")
        }
    }

    private fun readVersion(f: File): String =
        if (f.exists()) f.readText().trim().take(32) else ""

    private fun readUnityVersion(f: File): String {
        try {
            if (!f.exists()) return ""
            val bytes = f.readBytes()
            val s = String(bytes, Charsets.ISO_8859_1)
            return Regex("""(\d{4}\.\d+\.\d+[a-z]\d+)""").find(s)?.value ?: ""
        } catch (_: Exception) {
            return ""
        }
    }

    private fun resolvePath(uri: Uri): String? {
        // Untuk document tree URI, path biasanya /storage/emulated/0/...
        val docId = try {
            android.provider.DocumentsContract.getTreeDocumentId(uri)
        } catch (_: Exception) { null } ?: return null
        val parts = docId.split(":")
        return if (parts.size == 2) "${parts[0]}/${parts[1]}" else null
    }

    private fun openFolder(dir: File) {
        if (!dir.exists()) { toast("Folder tidak ada"); return }
        try {
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.fromFile(dir), "resource/folder")
            }
            startActivity(i)
        } catch (_: Exception) { toast(dir.absolutePath) }
    }

    private fun requestPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            !Environment.isExternalStorageManager()) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:$packageName")
                })
            } catch (_: Exception) {}
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
