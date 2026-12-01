# Checklist penerimaan APK Android Tabungan Pintar Incremental

Kasus runtime tetap belum teruji sampai dijalankan pada emulator/perangkat. Catat model perangkat, versi Android/API, langkah, hasil, dan bukti pada [status proyek Android](android-project-status.md). Build berhasil tidak berarti uji runtime lulus.

## Build dan database

| ID | Skenario | Status |
|---|---|---|
| SET-01 | Android Studio membuka folder android/ dan Gradle Sync berhasil. | Belum diperiksa pada perubahan buff terbaru |
| SET-02 | assembleDebug selesai dan menghasilkan APK. | Lulus 1 Des 2026; BUILD SUCCESSFUL dalam 1m32s. |
| DB-01 | Instal baru membuat saldo Rp500.000 dan katalog usaha tanpa crash. | Belum diuji runtime |
| DB-02 | Migrasi v1→v2 mempertahankan tabel sesi/bulan lama. | Belum diuji pada database berisi data |
| DB-03 | Migrasi v2→v3 menambah kolom lama lastLocationBonusAtMillis bernilai default 0 dan mempertahankan saldo/usaha/upgrade. | Belum diuji pada database v2 berisi data |
| DB-04 | Progres, saldo, usaha, upgrade, dan statistik bertahan setelah restart. | Belum diuji untuk perubahan terbaru |

## Loop incremental dan judi

| ID | Skenario | Status |
|---|---|---|
| GAME-01 | Klik memberi Rp15.000; Kerja Ganda memberi Rp30.000. | Pengguna melaporkan pemeriksaan loop inti lulus; rincian perangkat tidak dicatat |
| GAME-02 | Pembelian mengurangi saldo, menambah pendapatan, dan harga berikutnya naik 15%. | Pengguna melaporkan pemeriksaan loop inti lulus; rincian perangkat tidak dicatat |
| GAME-03 | Pendapatan aktif dan offline mengikuti aturan, cap delapan jam; penghasilan offline selalu memakai 1×. | Belum ada bukti perangkat yang dicatat |
| GAM-01 | Dua putaran awal 2×, peluang normal dan peningkatan Jackpot benar. | Belum ada bukti perangkat yang dicatat |
| GAM-02 | VIP membuka taruhan Rp1.000.000; saldo tetap virtual. | Belum ada bukti perangkat yang dicatat |

## Fitur Android baru

| ID | Skenario | Status |
|---|---|---|
| SHOP-01 | Daftar Shop dapat digulir sendiri, tanpa menggulir layar lain; item dan harga terikat pada state terbaru. | Belum diuji runtime |
| PREF-01 | Switch animasi aktif secara default dan nilainya tetap setelah aplikasi dimulai ulang. | Belum diuji runtime |
| PREF-02 | Animasi ketukan, hadiah melayang, dan tekan tombol berhenti saat pengaturan dimatikan. | Belum diuji runtime |
| SHARE-01 | Tombol Statistik membuka chooser ACTION_SEND dan payload hanya berisi statistik game. | Belum diuji runtime |
| GPS-01 | Buff awalnya mati; izin FINE dan COARSE hanya diminta setelah pemain menekan aktifkan. Penolakan izin tidak menghalangi game. | Belum diuji runtime |
| GPS-02 | Fix segar (maksimal 30 detik), akurasi maksimal 100m, dan di Indralaya membuat multiplier menjadi 2×. | Belum diuji pada lokasi fisik |
| GPS-03 | Fix yang memenuhi syarat di Bukit Besar membuat multiplier menjadi 2×. | Belum diuji pada lokasi fisik |
| GPS-04 | Saat fix valid, hasil klik celengan, pemasukan produsen foreground, dan payout judi menjadi 2×; statistik mencatat jumlah setelah multiplier. | Belum diuji runtime |
| GPS-05 | Taruhan dan kekalahan tidak diduplikasi; pendapatan offline selalu dihitung 1×. | Belum diuji runtime |
| GPS-06 | Lokasi di luar area, usia fix kedaluwarsa, akurasi buruk, tiada fix, GPS mati, izin tidak tersedia, pemantauan dimatikan, atau app background mengembalikan penghasilan ke 1×. | Belum diuji runtime |
| GPS-07 | Pilihan opt-in bertahan; setelah aplikasi dibuka lagi, monitoring hanya lanjut saat Activity foreground. | Belum diuji runtime |
| GPS-08 | Tidak ada koordinat yang disimpan, ditulis ke log, atau dikirim ke jaringan. | Source diperiksa; runtime/network belum diperiksa |
| UI-01 | Main, Usaha, Statistik, dan Judi berfungsi pada layar potret kecil/besar. | Belum diperiksa pada perubahan terbaru |
| UI-02 | Menonaktifkan animasi menjaga kontrol dan tampilan tetap dapat digunakan. | Belum diuji runtime |

## Bukti

Pengguna melaporkan loop inti telah diperiksa sebelumnya; model perangkat/API dan screenshot/log tidak diberikan. Fitur Shop, preferensi, share, buff GPS 2×, dan migrasi v2→v3 memerlukan pemeriksaan baru. Jangan mengganti status tersebut menjadi lulus hanya berdasarkan kompilasi.
