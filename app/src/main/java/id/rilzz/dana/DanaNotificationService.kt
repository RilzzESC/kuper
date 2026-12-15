package id.rilzz.dana

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.app.Notification
import android.util.Log
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Instant

class DanaNotificationService : NotificationListenerService() {
    companion object {
        private const val TAG = "DanaNotification"
        private const val PREFS_NAME = "dana_config"
        const val KEY_RUNNING = "listener_running"

        fun requestSystemRebind(context: android.content.Context) {
            try {
                NotificationListenerService.requestRebind(ComponentName(context, DanaNotificationService::class.java))
            } catch (e: Exception) {
                Log.e(TAG, "Gagal meminta Android menghubungkan ulang listener", e)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "Notification listener service dibuat")
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "Notification access terhubung")
        if (isEnabled()) {
            ListenerNotification.show(this, "Memantau notifikasi DANA di latar belakang")
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.w(TAG, "Notification listener terputus; meminta Android menghubungkan ulang")
        if (isEnabled()) {
            ListenerNotification.show(this, "Koneksi listener terputus. Android diminta menghubungkan ulang.")
            requestSystemRebind(this)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        super.onNotificationPosted(sbn)

        if (!isEnabled()) return
        // Jangan meneruskan notifikasi aplikasi lain.
        if (sbn.packageName != "id.dana") return

        try {
            val extras = sbn.notification.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val body = (
                extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    ?: extras.getCharSequence(Notification.EXTRA_TEXT)
                )?.toString().orEmpty()

            if (title.isBlank() && body.isBlank()) return

            val payload = Data.Builder()
                .putString("package_name", sbn.packageName)
                .putString("notification_key", sbn.key)
                .putString("title", title)
                .putString("text", body)
                .putString("posted_at", Instant.ofEpochMilli(sbn.postTime).toString())
                .build()

            val request = OneTimeWorkRequestBuilder<SendDanaNotificationWorker>()
                .setInputData(payload)
                .build()

            WorkManager.getInstance(applicationContext).enqueue(request)
            ListenerNotification.show(this, "DANA terdeteksi. Menyiapkan pengiriman ke server…")
            Log.i(TAG, "Notifikasi DANA masuk antrean pengiriman")
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memasukkan notifikasi ke antrean", e)
            ListenerNotification.show(this, "Gagal memproses notifikasi. Periksa log aplikasi.")
        }
    }

    private fun isEnabled(): Boolean = getSharedPreferences("dana_config", MODE_PRIVATE)
        .getBoolean(KEY_RUNNING, false)
}
