# Cara mendapatkan APK lewat GitHub

1. Ekstrak ZIP proyek ini di komputer.
2. Buka repository GitHub kamu.
3. Pilih **Add file → Upload files**.
4. Unggah seluruh isi folder proyek, termasuk folder `app` dan `.github`.
   - Pastikan file `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/`, dan `.github/` berada di root repository.
   - Jangan mengunggah folder pembungkus `Gitz_Creator_Studio_v0.1.1` sebagai satu folder di dalam repository.
5. Tulis pesan commit, misalnya `Add Android app and cloud APK build`, lalu klik **Commit changes**.
6. Buka tab **Actions**. Workflow **Build Android APK** akan berjalan otomatis.
7. Setelah status hijau/sukses, buka hasil workflow dan unduh artifact `gitz-creator-studio-debug-apk`.

Jika build gagal, buka workflow yang merah dan kirim screenshot bagian error log.
