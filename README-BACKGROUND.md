# DANA Listener — Background + Status Notification + Reliable Send Queue

## Fitur revisi
- START/STOP disimpan di `SharedPreferences`.
- `NotificationListenerService` menerima notifikasi dari Android tanpa Activity harus terbuka.
- Hanya package `id.dana` yang diteruskan.
- Notifikasi status permanen berjudul **DANA Listener aktif** ditampilkan saat listener tersambung (memerlukan izin notifikasi Android 13+).
- WorkManager mengantrekan pengiriman dan mencoba ulang ketika jaringan/server sementara gagal.
- Status notifikasi diperbarui setelah notifikasi DANA terdeteksi dan berhasil dikirim.

## Cara pemasangan dan pengujian
1. Build dan install APK.
2. Buka aplikasi, isi HTTPS Base URL, endpoint, dan token, lalu simpan.
3. Tekan **BUKA PENGATURAN NOTIFICATION ACCESS**, lalu izinkan DANA Listener.
4. Izinkan notifikasi aplikasi saat diminta Android 13+ agar indikator status dapat terlihat di bar notifikasi.
5. Kembali ke aplikasi dan tekan **START**.
6. Pastikan muncul notifikasi tetap **DANA Listener aktif**.
7. Tutup Activity dengan tombol Home atau swipe dari recent apps (jangan Force stop). Kirim notifikasi DANA uji dan periksa server.
8. Tekan **STOP** dari aplikasi untuk menghentikan penerusan.

## Penting untuk Tecno / HiOS
- Setelan baterai aplikasi ke **Unrestricted / Don't optimize** bila tersedia.
- Izinkan **Auto-start** dan aktivitas latar belakang bila opsi tersebut tersedia pada versi HiOS perangkat.
- Jangan tekan **Force stop** dari App info. Android menghentikan komponen aplikasi setelah Force stop dan aplikasi tidak dapat mengakalinya.
- Pastikan Notification Access tetap aktif setelah pembaruan/reinstall.

## Batasan Android yang perlu dipahami
`NotificationListenerService` adalah layanan khusus yang di-bind oleh sistem Android. Ini bukan foreground service biasa; Android mengelola koneksinya. Notifikasi permanen yang ditampilkan aplikasi adalah indikator status, bukan jaminan bahwa Android/OEM tidak akan pernah mematikan proses. WorkManager membantu menjaga pekerjaan pengiriman yang sudah masuk antrean, tetapi tidak dapat membaca notifikasi baru ketika Notification Access dimatikan, aplikasi di-Force stop, atau sistem/OEM menonaktifkan listener.

## Build
Project memakai JDK 17, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, compileSdk 35 dan WorkManager 2.10.0.
```bash
gradle --no-daemon clean :app:assembleDebug
```
APK debug jika build berhasil: `app/build/outputs/apk/debug/app-debug.apk`.
