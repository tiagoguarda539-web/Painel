package com.lunar.externo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import rikka.shizuku.Shizuku
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private val SHIZUKU_CODE = 100
    private lateinit var btnMain: Button
    private lateinit var statusText: TextView

    private val notifPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { checkAllPermissions() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF000000.toInt())
            setPadding(50, 50, 50, 50)
        }

        val title = TextView(this).apply {
            text = "LUNAR EXTERNO"
            setTextColor(0xFFFF6B00.toInt())
            textSize = 24f
            setPadding(0, 0, 0, 20)
        }

        statusText = TextView(this).apply {
            text = "Verificando..."
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 14f
            setPadding(0, 0, 0, 40)
        }

        btnMain = Button(this).apply {
            text = "INICIAR"
            setTextColor(0xFF000000.toInt())
            setBackgroundColor(0xFFFF6B00.toInt())
            setOnClickListener { runSetupFlow() }
        }

        root.addView(title)
        root.addView(statusText)
        root.addView(btnMain)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        checkAllPermissions()
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabledServices.contains(packageName, ignoreCase = true)
    }

    private fun checkAllPermissions() {
        val missing = mutableListOf<String>()
        if (!Settings.canDrawOverlays(this)) missing.add("Overlay")
        if (!isAccessibilityEnabled()) missing.add("Acessibilidade")
        if (!checkShizuku()) missing.add("Shizuku")
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) missing.add("Notificação")

        if (missing.isEmpty()) {
            statusText.text = "Pronto!"
            statusText.setTextColor(0xFF00FF00.toInt())
            btnMain.text = "ABRIR PAINEL"
        } else {
            statusText.text = "Faltando: ${missing.joinToString(", ")}"
            statusText.setTextColor(0xFFFF6B00.toInt())
            btnMain.text = "RESOLVER PENDÊNCIAS"
        }
    }

    private fun runSetupFlow() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (!isAccessibilityEnabled()) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        if (!checkShizuku()) {
            if (!Shizuku.pingBinder()) {
                Toast.makeText(this, "Abra o Shizuku e ative a Depuração Wi-Fi", Toast.LENGTH_LONG).show()
                try {
                    startActivity(packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api"))
                } catch (e: Exception) { Toast.makeText(this, "Shizuku não instalado", Toast.LENGTH_SHORT).show() }
            } else {
                Shizuku.requestPermission(SHIZUKU_CODE)
            }
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        // Injeta o daemon
        injectDaemon()
    }

    private fun injectDaemon() {
        statusText.text = "Injetando Daemon..."
        
        // Pega o binário compilado pelo NDK na pasta nativeLibraryDir
        val nativeLib = File(applicationInfo.nativeLibraryDir, "liblunar_daemon.so")
        val cacheDaemon = File(cacheDir, "lunar_daemon")
        
        try {
            nativeLib.copyTo(cacheDaemon, overwrite = true)
        } catch (e: Exception) {
            statusText.text = "Erro: Binário C++ não achado."
            return
        }

        val cmd = arrayOf(
            "cp ${cacheDaemon.absolutePath} /data/local/tmp/lunar_daemon",
            "chmod 755 /data/local/tmp/lunar_daemon",
            "rm -f /data/local/tmp/lunar_esp",
            "setsid /data/local/tmp/lunar_daemon &",
            "rm -rf /data/data/com.dts.freefireth/cache/*" // Anti-Blacklist
        )

        Thread {
            try {
                for (c in cmd) {
                    val process = Shizuku.newProcess(arrayOf("sh", "-c", c), null, null)
                    process.waitFor()
                }
                runOnUiThread {
                    statusText.text = "Daemon rodando!"
                    startService(Intent(this, ModMenuService::class.java))
                    val ffIntent = packageManager.getLaunchIntentForPackage("com.dts.freefireth") ?: packageManager.getLaunchIntentForPackage("com.dts.freefiremax")
                    if (ffIntent != null) startActivity(ffIntent)
                }
            } catch (e: Exception) {
                runOnUiThread { statusText.text = "Erro: ${e.message}" }
            }
        }.start()
    }

    private fun checkShizuku(): Boolean {
        return try { Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED } catch (e: Exception) { false }
    }
}
