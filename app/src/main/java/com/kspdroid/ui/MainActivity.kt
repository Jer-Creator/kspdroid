package com.kspdroid.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.kspdroid.databinding.ActivityMainBinding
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
    private var pendingPickPath: String? = null

    private val pickGameFolder = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let { onGameFolderPicked(it) } }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* tidak fatal kalau ditolak */ }

    private val allFilesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val pending = pendingPickPath
        pendingPickPath = null
        if (hasAllFilesAccess()) {
            if (pending != null) applyPickedFolder(pending) else autoDetectKsp()
        } else {
            toast("Izin 'Akses semua file' belum diberikan")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        store = GameStore(applicationContext)

        // Inisialisasi native layer
        if (!NativeBridge.init(filesDir.absolutePath, cacheDir.absolutePath)) {
            toast("Native layer gagal dimuat: ${NativeBridge.lastError}")
        }

        requestNotificationPermission()
        setupUi()
    }

    override fun onResume() {
        super.onResume()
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
            if (!hasAllFilesAccess()) {
                requestAllFilesAccess()
                return@setOnClickListener
            }
            startActivity(Intent(this, GameActivity::class.java))
        }

        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        binding.btnGamedata.setOnClickListener {
            if (!detection.isInstalled) {
                toast("Pilih folder KSP terlebih dahulu")
                return@setOnClickListener
            }
            openFolder(File(detection.gamePath, "GameData"))
        }

        binding.btnVerify.setOnClickListener { verifyInstallation() }

        binding.tvStatus.setOnClickListener {
            if (!hasAllFilesAccess()) requestAllFilesAccess()
        }
    }

    private fun autoDetectKsp() {
        if (!hasAllFilesAccess()) {
            detection = KspInstallation()
            binding.tvSubtitle.text = "Izin belum diberikan"
            binding.tvStatus.text = "KSPDroid butuh izin 'Akses semua file' untuk membaca folder game. Ketuk tulisan ini untuk membukanya."
            binding.btnPlay.isEnabled = false
            renderConfig()
            return
        }

        val candidates = listOf(
            File(Environment.getExternalStorageDirectory(), "KSP"),
            File(Environment.getExternalStorageDirectory(), "Games/KSP"),
            File(getExternalFilesDir(null), "ksp"),
            File("/sdcard/KSP")
        )
        val saved = store.loadInstallation()
        val restored = saved?.takeIf {
            it.isInstalled && it.executablePath.isNotEmpty() && File(it.executablePath).exists()
        }
        val found = candidates.firstOrNull { File(it, "KSP.x86_64").exists() }

        when {
            restored != null -> {
                detection = restored
                renderStatus()
            }
            found != null -> {
                detection = (saved ?: KspInstallation()).copy(
                    isInstalled = true,
                    gamePath = found.absolutePath,
                    executablePath = File(found, "KSP.x86_64").absolutePath
                )
                store.saveInstallation(detection)
                renderStatus()
            }
            else -> {
                detection = KspInstallation()
                binding.tvSubtitle.text = "Belum terpasang"
                binding.tvStatus.text = "KSP belum terdeteksi.\nTekan 'Pilih Folder', lalu arahkan ke folder yang berisi KSP.x86_64 dan KSP_Data."
                binding.btnPlay.isEnabled = false
                renderConfig()
            }
        }
    }

    private fun onGameFolderPicked(uri: Uri) {
        val path = resolvePath(uri)
        if (path == null) {
            toast("Gagal membaca folder yang dipilih")
            return
        }
        if (!hasAllFilesAccess()) {
            pendingPickPath = path
            toast("Beri izin 'Akses semua file' untuk KSPDroid")
            requestAllFilesAccess()
            return
        }
        applyPickedFolder(path)
    }

    private fun applyPickedFolder(path: String) {
        val dir = File(path)
        if (!dir.isDirectory) {
            toast("Folder tidak bisa dibaca: $path")
            return
        }
        val exe = findExe(dir)
        if (exe == null) {
            val listing = dir.listFiles()?.take(8)?.joinToString(", ") { it.name } ?: "tidak terbaca"
            toast("KSP.x86_64 tidak ada di folder ini. Isi: $listing")
            return
        }
        val root = exe.parentFile ?: dir
        detection = KspInstallation(
            isInstalled = true,
            gamePath = root.absolutePath,
            executablePath = exe.absolutePath,
            version = readVersion(File(root, "build.txt")),
            unityVersion = readUnityVersion(File(root, "KSP_Data/globalgamemanagers"))
        )
        store.saveInstallation(detection)
        renderStatus()
        toast("KSP terdeteksi: ${detection.version.ifEmpty { root.name }}")
    }

    /** Cari KSP.x86_64 di folder ini atau subfolder (maks 3 level). */
    private fun findExe(dir: File, depth: Int = 0): File? {
        val direct = File(dir, "KSP.x86_64")
        if (direct.exists()) return direct
        if (depth >= 3) return null
        val children = dir.listFiles() ?: return null
        for (c in children) {
            if (!c.isDirectory) continue
            if (c.name == "KSP_Data" || c.name == "GameData" || c.name.startsWith(".")) continue
            findExe(c, depth + 1)?.let { return it }
        }
        return null
    }

    private fun verifyInstallation() {
        if (!detection.isInstalled) {
            toast("Pilih folder KSP terlebih dahulu")
            return
        }
        val exe = File(detection.executablePath)
        val dataDir = File(detection.gamePath, "KSP_Data")
        val gd = File(detection.gamePath, "GameData")
        val ok = exe.exists() && dataDir.exists()
        val mods = if (gd.exists()) gd.listFiles()?.count { it.isDirectory } ?: 0 else 0
        detection = detection.copy(installedMods = List(mods) { "mod$it" })
        renderStatus()
        toast(if (ok) "Instalasi valid. $mods folder di GameData." else "File game tidak lengkap (KSP_Data tidak ditemukan)!")
    }

    private fun renderStatus() {
        binding.tvSubtitle.text = "Terpasang" +
            (if (detection.version.isNotEmpty()) " · v${detection.version}" else "")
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
        try { if (f.exists()) f.readText().trim().take(32) else "" } catch (_: Exception) { "" }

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

    /**
     * Ubah tree URI SAF ("primary:KSP_Extracted") menjadi path absolut
     * ("/storage/emulated/0/KSP_Extracted").
     */
    private fun resolvePath(uri: Uri): String? {
        val docId = try {
            DocumentsContract.getTreeDocumentId(uri)
        } catch (_: Exception) { null } ?: return null
        val sep = docId.indexOf(':')
        if (sep < 0) return null
        val volume = docId.substring(0, sep)
        val rel = docId.substring(sep + 1)
        val base = when {
            volume.equals("primary", ignoreCase = true) || volume.equals("home", ignoreCase = true) ->
                Environment.getExternalStorageDirectory().absolutePath
            else -> "/storage/$volume"
        }
        return if (rel.isEmpty()) base else "$base/$rel"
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

    private fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    private fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        try {
            allFilesLauncher.launch(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:$packageName")
                }
            )
        } catch (_: Exception) {
            try {
                allFilesLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            } catch (_: Exception) {
                toast("Buka Pengaturan → Aplikasi → KSPDroid → Izin → Akses semua file")
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
