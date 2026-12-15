
package id.rilzz.dana

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.app.Notification
import android.util.Log

import org.json.JSONObject

import java.net.URL
import java.net.HttpURLConnection
import java.time.Instant
import java.util.concurrent.Executors

class DanaNotificationService : NotificationListenerService() {

    companion object {
        private const val TAG = "DanaNotification"
        private const val PREFS_NAME = "dana_config"

        private const val DEFAULT_ENDPOINT = "/api/notifications"

        private const val CONNECT_TIMEOUT = 15000
        private const val READ_TIMEOUT = 15000
    }

    // Background executor
    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Notification Listener started")
    }

    // Called whenever Android receives a notification
    override fun onNotificationPosted(
        sbn: StatusBarNotification
    ) {
        super.onNotificationPosted(sbn)

        try {
            // Hanya teruskan notifikasi dari aplikasi resmi DANA.
            if (sbn.packageName != "id.dana") return

            val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            if (!prefs.getBoolean("listener_enabled", false)) return

            val notification = sbn.notification
            val extras = notification.extras

            // Read notification content
            val title = extras
                .getCharSequence(Notification.EXTRA_TITLE)
                ?.toString()
                .orEmpty()

            val body = (
                extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    ?: extras.getCharSequence(Notification.EXTRA_TEXT)
                )?.toString().orEmpty()

            // Ignore empty notifications
            if (title.isBlank() && body.isBlank()) {
                return
            }

            // Read configuration
            val baseUrl = prefs
                .getString("server_url", "")
                .orEmpty()
                .trim()

            val endpoint = prefs
                .getString(
                    "endpoint",
                    DEFAULT_ENDPOINT
                )
                .orEmpty()
                .trim()

            val token = prefs
                .getString("api_token", "")
                .orEmpty()
                .trim()

            // Validate configuration
            if (
                !baseUrl.startsWith(
                    "https://",
                    ignoreCase = true
                ) ||
                endpoint.isBlank() ||
                !endpoint.startsWith("/") ||
                token.isBlank()
            ) {
                Log.w(TAG, "Server configuration incomplete")
                return
            }

            val fullUrl = baseUrl.trimEnd('/') + endpoint

            // Build JSON payload
            val payload = JSONObject().apply {
                put("source", "dana")
                put("package_name", sbn.packageName)
                put("notification_key", sbn.key)
                put("title", title)
                put("text", body)
                put(
                    "posted_at",
                    Instant.ofEpochMilli(sbn.postTime).toString()
                )
            }.toString()

            Log.d(TAG, "Notification detected: ${sbn.packageName}")

            // Send asynchronously
            executor.execute {
                sendToApi(
                    fullUrl,
                    token,
                    payload
                )
            }

        } catch (e: Exception) {
            Log.e(TAG, "Notification processing error", e)
        }
    }

    // Send notification to Python API
    private fun sendToApi(
        fullUrl: String,
        token: String,
        payload: String
    ) {
        var connection: HttpURLConnection? = null

        try {
            Log.d(TAG, "Sending notification to server")

            connection = URL(fullUrl).openConnection()
                as HttpURLConnection

            connection.requestMethod = "POST"

            connection.connectTimeout = CONNECT_TIMEOUT
            connection.readTimeout = READ_TIMEOUT

            connection.doOutput = true
            connection.useCaches = false

            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=utf-8"
            )

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )

            // Write JSON request
            connection.outputStream.use { output ->
                output.write(
                    payload.toByteArray(Charsets.UTF_8)
                )
                output.flush()
            }

            // Read HTTP response
            val responseCode = connection.responseCode

            val responseStream =
                if (responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

            val response = responseStream
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            if (responseCode in 200..299) {
                Log.i(
                    TAG,
                    "Notification sent successfully. HTTP $responseCode"
                )
            } else {
                Log.e(
                    TAG,
                    "Server rejected request. HTTP $responseCode: $response"
                )
            }

        } catch (e: Exception) {
            Log.e(
                TAG,
                "API connection failed: ${e.message}",
                e
            )
        } finally {
            connection?.disconnect()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "Notification access connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.w(TAG, "Notification access disconnected")
    }

    override fun onDestroy() {
        executor.shutdown()
        Log.d(TAG, "Notification Listener stopped")
        super.onDestroy()
    }
}
