# DANA Listener — Start/Stop Background Mode

## Perubahan
- Tombol START mengaktifkan penerusan notifikasi.
- Tombol STOP menghentikan penerusan notifikasi.
- Status START/STOP disimpan di SharedPreferences sehingga tetap berlaku ketika aplikasi utama ditutup.
- Hanya notifikasi dari package `id.dana` yang diteruskan ke API.
- `NotificationListenerService` dikelola Android dan dapat terus menerima notifikasi saat Activity ditutup; aplikasi tidak perlu dibiarkan terbuka.

## Cara memakai
1. Install APK hasil build.
2. Isi Server Base URL (HTTPS), endpoint `/api/notifications`, dan API Token.
3. Tekan SIMPAN KONFIGURASI.
4. Buka pengaturan Notification Access dan aktifkan **DANA Listener**.
5. Kembali ke aplikasi, tekan START.
6. Untuk menghentikan penerusan, buka aplikasi dan tekan STOP.

## Catatan Android
Izin Notification Access wajib diberikan manual oleh pengguna. Jangan membatasi aplikasi melalui Battery Saver/Background restriction jika perangkat mematikan listener secara agresif. Pengaturan autostart dan optimasi baterai dapat berbeda menurut merek/perangkat.

## Build
Project memakai Android Gradle Plugin 8.7.3, Kotlin 2.0.21, JDK 17, compileSdk 35, dan Gradle 8.9.
Jalankan dari folder proyek:
```bash
gradle --no-daemon clean :app:assembleDebug
```
APK debug: `app/build/outputs/apk/debug/app-debug.apk`
