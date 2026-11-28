# Tabungan Pintar Android

Game incremental native Kotlin dengan Android Views/XML untuk UAS Pemrograman Bergerak. APK memakai mata uang Rupiah dan fitur meja judi virtual. Ini proyek terpisah dari game web di root repo; tidak menggunakan WebView dan tidak menyinkronkan progres melalui backend.

Tampilan memakai box arcade bersudut potong dengan garis aksen warna; teks bergaya pixel digunakan selektif pada judul, saldo utama, dan label pendek, sementara teks penjelasan tetap monospace. Harga di toko memakai singkatan Rupiah seperti `Rp945K`, `Rp1Jt`, dan `Rp1M`; perhitungan game tetap memakai nilai Rupiah penuh.

## Mulai

1. Buka folder `android/` melalui **File → Open** di Android Studio.
2. Jika diminta, pilih Android SDK yang sudah terpasang dan setujui pemasangan SDK Platform/Build Tools yang diminta Gradle. Jangan masukkan `local.properties` ke version control.
3. Tunggu Gradle Sync, pilih emulator/perangkat, lalu tekan **Run**.
4. Build debug dari terminal pada folder ini:

   ```bash
   ./gradlew assembleDebug
   ```

APK dibuat di `app/build/outputs/apk/debug/app-debug.apk` jika build berhasil.

## Peta kerja

- [Rencana UAS](../docs/android-uas-plan.md) — scope dan jadwal.
- [Status proyek](../docs/android-project-status.md) — progres, bukti, hambatan, dan langkah berikutnya.
- [Arsitektur](../docs/android-architecture.md) — state, Room, dan alur layar.
- [Checklist penerimaan](../docs/android-acceptance.md) — pemeriksaan manual.
- [Instruksi AI Android](AGENTS.md) — batas scope dan cara melanjutkan pekerjaan.

Game web memiliki scope dan status tersendiri pada README root serta `docs/project-status.md`.
