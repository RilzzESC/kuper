package id.rilzz.dana

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.InputType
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
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private val defaultEndpoint = "/api/notifications"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        refreshStatus()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 36, 40, 32)
            setBackgroundColor(Color.rgb(247, 249, 252))
        }
        fun label(value: String) {
            root.addView(TextView(this).apply {
                text = value; textSize = 13f; setTextColor(Color.rgb(75, 85, 99))
                setPadding(0, 15, 0, 5)
            })
        }
        fun input(hintValue: String, value: String, secret: Boolean = false): EditText {
            return EditText(this).apply {
                hint = hintValue; setText(value); setSingleLine(true)
                textSize = 14f
                if (secret) inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                root.addView(this, LinearLayout.LayoutParams(-1, -2))
            }
        }
        root.addView(TextView(this).apply {
            text = "DANA LISTENER"; textSize = 25f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(20, 35, 65))
        })
        root.addView(TextView(this).apply {
            text = "Penerus notifikasi DANA ke server"; textSize = 13f
            setTextColor(Color.DKGRAY); setPadding(0, 4, 0, 14)
        })

        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(20, 18, 20, 18)
            setBackgroundColor(Color.WHITE)
        }
        status = TextView(this).apply { textSize = 16f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.DKGRAY) }
        statusCard.addView(status)
        statusCard.addView(TextView(this).apply {
            text = "Layanan akan tetap memantau saat aplikasi ditutup selama izin Android aktif."
            textSize = 12f; setTextColor(Color.GRAY); setPadding(0, 7, 0, 0)
        })
        root.addView(statusCard)

        label("SERVER BASE URL")
        serverUrl = input("https://domain-server-anda", prefs.getString("server_url", "") ?: "")
        label("API ENDPOINT")
        endpoint = input(defaultEndpoint, prefs.getString("endpoint", defaultEndpoint) ?: defaultEndpoint)
        label("API TOKEN")
        apiToken = input("Token API", prefs.getString("api_token", "") ?: "", true)

        val saveButton = Button(this).apply { text = "SIMPAN KONFIGURASI"; setOnClickListener { saveConfig() } }
        root.addView(saveButton)
        val testButton = Button(this).apply { text = "TES KONEKSI SERVER"; setOnClickListener { if (saveConfig()) testConnection() } }
        root.addView(testButton)

        val permissionButton = Button(this).apply {
            text = "BUKA PENGATURAN NOTIFICATION ACCESS"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        root.addView(permissionButton)

        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, 18, 0, 4) }
        startButton = Button(this).apply {
            text = "▶ START"; setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(22, 145, 86))
            setOnClickListener { startListener() }
        }
        stopButton = Button(this).apply {
            text = "■ STOP"; setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(190, 55, 55))
            setOnClickListener { stopListener() }
        }
        controls.addView(startButton, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 8 })
        controls.addView(stopButton, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = 8 })
        root.addView(controls)

        root.addView(TextView(this).apply {
            text = "Catatan: Android meminta izin Notification Access secara manual. Aktifkan akses untuk DANA Listener, lalu kembali dan tekan START."
            textSize = 12f; setTextColor(Color.DKGRAY); setPadding(2, 14, 2, 0)
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return enabled.split(":").any { it.contains(packageName) }
    }

    private fun saveConfig(): Boolean {
        val base = serverUrl.text.toString().trim().trimEnd('/')
        val path = endpoint.text.toString().trim()
        val token = apiToken.text.toString().trim()
        if (!base.startsWith("https://", true) || base.contains(" ") || path.isBlank() || !path.startsWith("/") || token.isBlank()) {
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
        prefs.edit().putBoolean("listener_enabled", true).apply()
        refreshStatus()
        Toast.makeText(this, "DANA Listener aktif di latar belakang", Toast.LENGTH_SHORT).show()
    }

    private fun stopListener() {
        prefs.edit().putBoolean("listener_enabled", false).apply()
        refreshStatus()
        Toast.makeText(this, "Penerusan notifikasi dihentikan", Toast.LENGTH_SHORT).show()
    }

    private fun refreshStatus() {
        val running = prefs.getBoolean("listener_enabled", false)
        val access = hasNotificationAccess()
        status.text = when {
            running && access -> "● AKTIF — memantau notifikasi DANA"
            running -> "● MENUNGGU — izin Notification Access belum aktif"
            else -> "● STOP — layanan tidak meneruskan notifikasi"
        }
        status.setTextColor(when { running && access -> Color.rgb(22, 145, 86); running -> Color.rgb(190, 120, 20); else -> Color.rgb(190, 55, 55) })
        startButton.isEnabled = !running || !access
        stopButton.isEnabled = running
    }

    private fun testConnection() {
        val base = prefs.getString("server_url", "") ?: ""
        status.text = "Menguji koneksi server..."
        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = URL("$base/health").openConnection() as HttpURLConnection
                connection.connectTimeout = 10000; connection.readTimeout = 10000
                val code = connection.responseCode
                runOnUiThread { status.text = if (code in 200..299) "Server online (HTTP $code)" else "Server merespons (HTTP $code)" }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Koneksi gagal: ${e.message}" }
            } finally { connection?.disconnect() }
        }
    }

    override fun onResume() { super.onResume(); if (::status.isInitialized) refreshStatus() }
    override fun onDestroy() { executor.shutdown(); super.onDestroy() }
}
