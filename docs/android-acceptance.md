# Checklist penerimaan APK Android Tabungan Pintar Incremental

Kasus runtime belum lulus sampai dijalankan pada emulator/perangkat. Catat model perangkat, versi Android/API, langkah, hasil, dan bukti pada [status proyek Android](android-project-status.md). Build berhasil hanya membuktikan kompilasi.

## Build dan database

| ID | Skenario | Status |
|---|---|---|
| SET-01 | Android Studio membuka folder android/ dan Gradle Sync berhasil. | Belum diperiksa pada perubahan katalog |
| SET-02 | `assembleDebug` selesai dan menghasilkan APK dengan source terbaru. | Lulus 2 Des 2026; BUILD SUCCESSFUL dalam 57 detik setelah penyempurnaan ikon pixel. |
| DB-01 | Instal baru membuat saldo Rp500.000 dan semua 15 usaha serta 10 upgrade. | Belum diuji runtime |
| DB-02 | Migrasi 1→2 mempertahankan tabel sesi/bulan lama. | Belum diuji pada database berisi data |
| DB-03 | Migrasi 2→3 menambah `lastLocationBonusAtMillis` dengan default 0. | Belum diuji pada database versi 2 |
| DB-04 | Migrasi 3→4 menambah tujuh flag upgrade dengan default false dan mempertahankan saldo/usaha lama. | Source terdaftar; migrasi data belum diuji |
| DB-05 | Saldo, semua usaha, upgrade, dan statistik bertahan setelah aplikasi dimulai ulang. | Belum diuji |

## Loop, katalog, dan judi

| ID | Skenario | Status |
|---|---|---|
| GAME-01 | Klik dasar Rp15.000; Kerja Ganda 2×; Celengan Baja +50%; Koin Keberuntungan +Rp10.000 per klik. | Belum diuji runtime |
| GAME-02 | Saldo awal Rp500.000 bisa membeli dua Uang Jajan; harga dasar usaha telah diturunkan 20%. | Belum diuji runtime |
| GAME-03 | Harga Uang Jajan naik 10% majemuk: Rp200.000, Rp220.000, Rp242.000. | Belum diuji runtime |
| GAME-04 | Semua 15 usaha muncul urut dengan biaya dan pendapatan yang sesuai; pembelian menambah income. | Belum diuji runtime |
| GAME-05 | Kartu Diskon Grosir mengurangi biaya unit sebesar 15%, tanpa mengubah kenaikan 10% sebelum diskon. | Belum diuji runtime |
| GAME-06 | Offline income maksimum 8 jam; Mesin Waktu DIY menaikkan cap menjadi 10 jam. | Belum diuji runtime |
| GAM-01 | Dua putaran judi awal membayar bruto 2×; peluang normal dan upgrade Jackpot benar. | Belum diuji runtime |
| GAM-02 | VIP membuka taruhan Rp1.000.000; Asuransi Boncos mengembalikan 25% taruhan yang kalah. | Belum diuji runtime |

## Upgrade dan Shop

| ID | Skenario | Status |
|---|---|---|
| UP-01 | Shop menampilkan 10 upgrade, biaya, efek, dan status dimiliki dengan benar. | Belum diuji runtime |
| UP-02 | Autotap Kucing menambah income setara klik dasar setiap 10 detik; Kasir 24 Jam menaikkan income produsen 25%. | Belum diuji runtime |
| UP-03 | Semua upgrade hanya dapat dibeli sekali; saldo berkurang sesuai harga dan status tersimpan. | Belum diuji runtime |
| SHOP-01 | Daftar usaha/upgrade dapat digulir sendiri dan item/harga terikat ke state terbaru. | Belum diuji runtime |
| ICON-01 | Semua 15 usaha dan 10 upgrade menampilkan ikon pixel unik tanpa angka/kata di badge; ikon tidak terpotong pada kartu Shop. | Belum diperiksa visual di emulator |
| ICON-02 | Screen reader tetap mengumumkan deskripsi simbol dan nama item; teks nama, harga, serta efek masih terbaca. | Belum diuji aksesibilitas |

## Fitur Android lain

| ID | Skenario | Status |
|---|---|---|
| PREF-01 | Switch animasi aktif secara default dan bertahan setelah restart. | Belum diuji runtime |
| PREF-02 | Animasi ketukan, hadiah melayang, dan tekan tombol berhenti saat pengaturan dimatikan. | Belum diuji runtime |
| SHARE-01 | Tombol Statistik membuka chooser ACTION_SEND dan hanya membagikan statistik game. | Belum diuji runtime |
| GPS-01 | Izin lokasi baru diminta setelah pemain mengaktifkan buff; menolak izin tidak menghalangi game. | Belum diuji runtime |
| GPS-02 | Fix segar (maksimal 30 detik), akurasi maksimal 100m, dan lokasi di Indralaya/Bukit Besar membuat multiplier menjadi 2×. | Belum diuji pada lokasi fisik |
| GPS-03 | Klik, pemasukan usaha aktif, dan payout judi menjadi 2×; biaya taruhan/kekalahan tidak digandakan. | Belum diuji runtime |
| GPS-04 | Lokasi invalid, di luar area, GPS mati, izin tidak tersedia, buff off, atau app background mengembalikan penghasilan ke 1×; offline selalu 1×. | Belum diuji runtime |
| GPS-05 | Koordinat tidak disimpan, ditulis ke log, atau dikirim ke jaringan. | Source diperiksa; runtime/network belum diperiksa |
| UI-01 | Main, Usaha, Statistik, dan Judi berfungsi pada layar potret kecil/besar. | Belum diuji pada perubahan terbaru |

## Bukti

Uji loop inti lama pernah dilaporkan lulus oleh pengguna, tetapi perangkat, versi Android, dan langkahnya tidak tercatat. Jangan gunakan laporan tersebut sebagai bukti bagi katalog atau upgrade yang baru.
