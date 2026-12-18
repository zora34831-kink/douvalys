# DovyaL Music

Aplikasi pemutar musik Android native.

- Nama aplikasi: **DovyaL Music**
- Nama APK: **DovyaL.apk**
- Application ID: `dovyal.music`
- Kotlin + Jetpack Compose
- Media3 ExoPlayer + MediaSession
- Pustaka musik lokal, pencarian, pemutar latar belakang, antrean, lirik, daftar putar, favorit, pengatur waktu, dan pengaturan audio.
- Antarmuka orisinal dengan permukaan liquid-glass.

## Fondasi dan lisensi

Aplikasi ini memakai pustaka Android open-source (AndroidX, Jetpack Compose, Media3, Coil, dan Backdrop). Referensi fitur pemutar lokal: [Metro](https://github.com/MuntashirAkon/Metro) (GPL-3.0). Kode Metro tidak disalin ke aplikasi ini pada tahap identitas awal; jika kode GPL diintegrasikan, lisensi dan atribusi serta distribusi source yang sesuai akan dipertahankan.

## Build

Jalankan `gradle :app:assembleDebug` dengan JDK 17 dan Android SDK 36.

APK debug dihasilkan di `app/build/outputs/apk/debug/app-debug.apk`.
