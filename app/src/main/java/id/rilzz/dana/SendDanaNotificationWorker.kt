package id.rilzz.dana

import android.content.Context
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class SendDanaNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("dana_config", Context.MODE_PRIVATE)
        if (!prefs.getBoolean(DanaNotificationService.KEY_RUNNING, false)) {
            return Result.success()
        }

        val baseUrl = prefs.getString("server_url", "").orEmpty().trim().trimEnd('/')
        val endpoint = prefs.getString("endpoint", "/api/notifications").orEmpty().trim()
        val token = prefs.getString("api_token", "").orEmpty().trim()
        if (!baseUrl.startsWith("https://") || !endpoint.startsWith("/") || token.isBlank()) {
            Log.e(TAG, "Konfigurasi server belum lengkap; pengiriman dibatalkan")
            ListenerNotification.show(applicationContext, "Konfigurasi server belum lengkap. Buka aplikasi untuk memperbaiki.")
            return Result.failure()
        }

        val payload = JSONObject().apply {
            put("source", "dana")
            put("package_name", inputData.getString("package_name") ?: "id.dana")
            put("notification_key", inputData.getString("notification_key") ?: "")
            put("title", inputData.getString("title") ?: "")
            put("text", inputData.getString("text") ?: "")
            put("posted_at", inputData.getString("posted_at") ?: "")
        }.toString()

        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(baseUrl + endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 20000
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code in 200..299) {
                Log.i(TAG, "Notifikasi DANA berhasil dikirim. HTTP $code")
                ListenerNotification.show(applicationContext, "Listener aktif • Notifikasi DANA berhasil dikirim ke server")
                Result.success()
            } else if (code == 408 || code == 429 || code >= 500) {
                Log.w(TAG, "Server sementara tidak tersedia. HTTP $code; akan dicoba ulang")
                Result.retry()
            } else {
                Log.e(TAG, "Server menolak notifikasi. HTTP $code")
                ListenerNotification.show(applicationContext, "Server menolak data (HTTP $code). Periksa token dan endpoint.")
                Result.failure()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengirim notifikasi; WorkManager akan mencoba ulang", e)
            Result.retry()
        } finally {
            connection?.disconnect()
        }
    }

    companion object { private const val TAG = "DanaSendWorker" }
}
