# Tabungan Pintar Android

Game incremental native Kotlin dengan Android Views/XML untuk UAS Pemrograman Bergerak. APK memakai Rupiah virtual, meja judi dalam game, dan progres lokal di Room. Proyek Android berada di folder ini dan terpisah dari game browser di root repo; APK tidak memakai WebView atau backend.

Tampilan memakai panel arcade dengan sudut membulat, garis aksen, dan teks pixel selektif untuk judul serta saldo. Shop memakai RecyclerView yang dapat digulir sendiri; nominal disingkat seperti Rp945K atau Rp1Jt, sementara perhitungan menyimpan nilai Rupiah penuh.

Setiap usaha dan upgrade memiliki simbol pixel unik yang digambar langsung di Android Canvas. Ikon tidak memakai huruf, angka, emoji, atau aset eksternal; nama, efek, harga, dan jumlah tetap ditampilkan sebagai teks.

## Fitur

- Ketuk celengan untuk mendapat saldo; 15 usaha dan 10 peningkatan menambah laju permainan. Koin Keberuntungan menambah Rp10.000 per ketukan, Celengan Baja memperbesar hasil ketukan 50%, dan beberapa peningkatan lain menambah pemasukan, diskon, atau perlindungan.
- Pendapatan offline dihitung paling lama delapan jam.
- Harga dasar usaha 20% lebih rendah dari rancangan awal. Dengan saldo awal Rp500.000, pemain dapat langsung membeli dua Uang Jajan. Harga pembelian usaha sejenis berikutnya naik 10% secara majemuk.
- Meja judi menggunakan saldo virtual saja.
- Buff GPS opsional menggandakan pemasukan aktif menjadi 2× di area UNSRI Indralaya atau Bukit Besar. Buff berlaku untuk hasil ketukan, pemasukan produsen, dan hadiah judi. Nilai taruhan dan kekalahan tidak digandakan.
- Pemain menyalakan pemantauan lewat tombol layar Main. Izin lokasi baru diminta saat tombol ditekan. Lokasi hanya diperiksa selama aplikasi terbuka; fix harus berusia maksimal 30 detik dan akurat hingga 100 meter. Saat berada di luar area atau lokasi tidak valid, pemasukan kembali 1×. Pemasukan offline tidak memakai pengali lokasi.
- Koordinat hanya dipakai lokal untuk memeriksa area; tidak disimpan, dicatat, atau dikirim. Menolak izin tidak membatasi fitur lain.
- Statistik lokal bisa dibagikan lewat menu share Android; teks yang dibagikan hanya berisi ringkasan statistik, tanpa identitas atau lokasi.
- Animasi ketukan dan efek hadiah dapat dimatikan melalui Statistik.

## Mulai

1. Buka folder android/ melalui File → Open di Android Studio.
2. Pilih Android SDK yang sudah terpasang dan setujui pemasangan SDK Platform/Build Tools yang diminta Gradle. Jangan masukkan local.properties ke version control.
3. Tunggu Gradle Sync, pilih emulator/perangkat, lalu tekan Run.
4. Build debug dari terminal pada folder ini:

   ./gradlew assembleDebug

Jika build berhasil, APK berada di app/build/outputs/apk/debug/app-debug.apk.

## Peta kerja

- [Rencana UAS](docs/android-uas-plan.md) — scope dan jadwal.
- [Status proyek](docs/android-project-status.md) — progres, bukti, batas, dan langkah berikutnya.
- [Arsitektur](docs/android-architecture.md) — aliran state, Room, GPS, dan layar.
- [Checklist penerimaan](docs/android-acceptance.md) — pemeriksaan manual yang masih harus dilakukan.
- [Instruksi kerja Android](AGENTS.md) — batas scope dan dokumentasi sesi berikutnya.

Repository ini hanya memuat port Android. Scope game web dikelola terpisah di proyek induk.
