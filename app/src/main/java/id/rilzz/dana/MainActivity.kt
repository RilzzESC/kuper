package id.rilzz.dana

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import android.provider.Settings.Secure
import android.content.ComponentName
import android.graphics.Color
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewGroup
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("dana_config", MODE_PRIVATE) }
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var serverUrl: EditText
    private lateinit var endpoint: EditText
    private lateinit var apiToken: EditText
    private lateinit var status: TextView
    private val defaultEndpoint = "/api/notifications"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        requestNotificationPermissionIfNeeded()
    }

    private fun buildUi() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 36, 32, 32)
            setBackgroundColor(Color.WHITE)
        }
        fun label(value: String) {
            layout.addView(TextView(this).apply {
                text = value; textSize = 14f; setTextColor(Color.DKGRAY)
                setPadding(0, 14, 0, 5)
            })
        }
        fun input(hintText: String, value: String): EditText {
            return EditText(this).apply {
                hint = hintText; setSingleLine(true); setText(value)
                layout.addView(this)
            }
        }

        layout.addView(TextView(this).apply {
            text = "DANA LISTENER"; textSize = 25f; setTextColor(Color.BLACK)
        })
        layout.addView(TextView(this).apply {
            text = "Penerus notifikasi DANA ke server • Background mode"
            textSize = 13f; setTextColor(Color.DKGRAY); setPadding(0, 4, 0, 12)
        })

        label("SERVER BASE URL")
        serverUrl = input("https://domain-anda.com", prefs.getString("server_url", "") ?: "")
        label("API ENDPOINT")
        endpoint = input(defaultEndpoint, prefs.getString("endpoint", defaultEndpoint) ?: defaultEndpoint)
        label("API TOKEN")
        apiToken = input("Bearer token value", prefs.getString("api_token", "") ?: "")

        layout.addView(Button(this).apply {
            text = "SIMPAN KONFIGURASI"
            setOnClickListener { if (saveConfig()) Toast.makeText(this@MainActivity, "Konfigurasi disimpan", Toast.LENGTH_SHORT).show() }
        })
        layout.addView(Button(this).apply {
            text = "TES KONEKSI SERVER"
            setOnClickListener { if (saveConfig()) testConnection() }
        })

        status = TextView(this).apply {
            textSize = 16f; setTextColor(Color.BLACK); setPadding(0, 22, 0, 16)
        }
        layout.addView(status)

        layout.addView(Button(this).apply {
            text = "BUKA PENGATURAN NOTIFICATION ACCESS"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        })
        layout.addView(Button(this).apply {
            text = "START — JALANKAN DI LATAR BELAKANG"
            setOnClickListener { startListener() }
        })
        layout.addView(Button(this).apply {
            text = "STOP — HENTIKAN LISTENER"
            setOnClickListener { stopListener() }
        })
        layout.addView(TextView(this).apply {
            text = "PENTING: Izinkan notifikasi aplikasi. Pada pengaturan baterai Tecno, pilih Unrestricted/Don't optimize dan izinkan Auto-start bila tersedia. Jangan gunakan Force stop jika ingin listener tetap bekerja."
            textSize = 12f; setTextColor(Color.DKGRAY); setPadding(0, 18, 0, 0)
        })

        setContentView(ScrollView(this).apply { addView(layout) })
        refreshStatus()
    }

    private fun saveConfig(): Boolean {
        val base = serverUrl.text.toString().trim().trimEnd('/')
        val path = endpoint.text.toString().trim()
        val token = apiToken.text.toString().trim()
        if (!base.startsWith("https://") || base.contains(" ") || path.isBlank() || !path.startsWith("/") || token.isBlank()) {
            Toast.makeText(this, "Periksa URL HTTPS, endpoint, dan token", Toast.LENGTH_LONG).show()
            return false
        }
        prefs.edit().putString("server_url", base).putString("endpoint", path)
            .putString("api_token", token).apply()
        return true
    }

    private fun startListener() {
        if (!saveConfig()) return
        if (!hasNotificationAccess()) {
            Toast.makeText(this, "Aktifkan Notification Access terlebih dahulu", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            return
        }
        prefs.edit().putBoolean(DanaNotificationService.KEY_RUNNING, true).apply()
        ListenerNotification.show(this, "Mengaktifkan pemantauan notifikasi DANA…")
        DanaNotificationService.requestSystemRebind(this)
        refreshStatus()
        Toast.makeText(this, "START aktif. Listener berjalan melalui layanan Android.", Toast.LENGTH_LONG).show()
    }

    private fun stopListener() {
        prefs.edit().putBoolean(DanaNotificationService.KEY_RUNNING, false).apply()
        ListenerNotification.cancel(this)
        refreshStatus()
        Toast.makeText(this, "Listener dihentikan", Toast.LENGTH_SHORT).show()
    }

    private fun hasNotificationAccess(): Boolean {
        val enabled = Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        val component = ComponentName(this, DanaNotificationService::class.java).flattenToString()
        return enabled.split(":").any { it.equals(component, ignoreCase = true) }
    }

    private fun refreshStatus() {
        val running = prefs.getBoolean(DanaNotificationService.KEY_RUNNING, false)
        val access = hasNotificationAccess()
        status.text = "Status: ${if (running) "START aktif" else "STOP"}\nNotification Access: ${if (access) "Diizinkan" else "Belum diizinkan"}\nMode: ${if (running && access) "Pemantauan latar belakang" else "Belum memantau"}"
    }

    override fun onResume() { super.onResume(); if (::status.isInitialized) refreshStatus() }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7402)
        }
    }

    private fun testConnection() {
        val base = prefs.getString("server_url", "") ?: ""
        status.text = "Status: Menghubungkan ke server…"
        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("$base/health").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000; readTimeout = 10000; requestMethod = "GET"
                }
                val code = connection.responseCode
                runOnUiThread { status.text = "Status: Server merespons HTTP $code\nNotification Access: ${if (hasNotificationAccess()) "Diizinkan" else "Belum diizinkan"}" }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Status: Gagal terhubung - ${e.message}" }
            } finally { connection?.disconnect() }
        }
    }

    override fun onDestroy() { executor.shutdown(); super.onDestroy() }
}
