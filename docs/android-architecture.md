# Arsitektur Android Tabungan Pintar Incremental

Dokumen ini menjelaskan struktur port Android. Status bukti kompilasi dan pemeriksaan runtime ada di [status proyek Android](android-project-status.md). Web di root repo tetap terpisah.

## Struktur aplikasi

- MainActivity menjadi host untuk empat Fragment: Main, Usaha, Statistik, dan Meja Judi.
- UI menggunakan Kotlin, Android Views/XML, Material Components, dan navigasi bawah.
- Layar Main menampilkan saldo, laju pendapatan, celengan yang bisa diketuk, dan kontrol buff kampus.
- Shop memakai RecyclerView vertikal sebagai pemilik area gulirnya sendiri. ListAdapter dan DiffUtil memperbarui saldo, harga, status mampu beli, dan jumlah usaha.
- Ikon badge Shop digambar oleh `PixelShopIconView` sebagai pixel art Canvas 7×7, dipetakan berdasarkan ID item, dengan warna aksen kartu. Nama item tetap menjadi deskripsi aksesibilitas.
- SharedPreferences menyimpan sakelar animasi (aktif secara default) serta opt-in pemantauan buff kampus (nonaktif secara default).
- Stats membuat Intent ACTION_SEND bertipe text/plain lalu membuka chooser sistem. Teks hanya mencakup rekor game dan nominal virtual; tidak memuat identitas atau koordinat.
- IncrementalGame menjadi engine domain untuk klik, pendapatan, harga, upgrade, judi, dan penerapan pengali pendapatan.
- CampusLocation.kt memeriksa kualitas fix GPS dan area kampus. CampusLocationMonitor hidup hanya selama Activity foreground dan pemantauan opt-in.
- GameRepository dan GameDatabase menghubungkan model ke Room.

## Loop dan aliran data

State aktif memuat saldo, pemasukan/pengeluaran kumulatif, jumlah klik, statistik judi, peningkatan, dan waktu checkpoint. Jumlah produsen disimpan terpisah berdasarkan ID katalog. Pendapatan produsen berjalan saat aplikasi foreground; pendapatan offline saat aplikasi kembali dibatasi delapan jam (sepuluh jam setelah Mesin Waktu DIY) dan menggunakan pengali GPS 1×.

Katalog memuat 15 usaha dan 10 upgrade. Harga dasar usaha ditetapkan 20% lebih rendah dari rancangan awal untuk membuat awal permainan lebih ringan; saldo baru Rp500.000 dapat membeli dua usaha Uang Jajan masing-masing Rp200.000. Harga produsen berikutnya dihitung sebagai ceil(hargaDasar × 1,10^jumlahDimiliki), dengan diskon 15% bila Kartu Diskon Grosir dimiliki. Save lama memakai ID empat usaha pertama yang sama sehingga jumlah kepemilikan tetap terbaca; harga berikutnya mengikuti angka baru tanpa migrasi jumlah usaha. IncrementalGame menghitung klik, accrual produsen, taruhan, dan pembayaran judi. MainActivity meneruskan pengali 2 jika CampusLocationCheck.OnCampus aktif; di semua status lain pengali adalah 1. Saat status lokasi berubah, MainActivity terlebih dahulu mengakru pemasukan yang berlalu dengan pengali sebelumnya, lalu menerapkan status baru. Dengan demikian, waktu sebelum dan sesudah masuk/keluar geofence memakai multiplier yang sesuai. Semua nominal dihitung sebagai Long Rupiah.

## Buff kampus berdasarkan lokasi

1. Fitur nonaktif pada instalasi baru. Pengguna menekan tombol aktifkan pada layar Main; Android meminta FINE dan COARSE bersama jika izin presisi belum diberikan.
2. Bila pemain setuju, GPS_PROVIDER dimonitor dengan interval minimal 10 detik dan perpindahan 20 meter. Pemantauan berhenti pada Activity.onStop; pilihan opt-in tetap tersimpan dan monitoring lanjut saat aplikasi kembali foreground.
3. Fix yang lebih tua dari 30 detik, tanpa akurasi, atau akurasi di atas 100 meter tidak memenuhi syarat. Tidak ada fix segar selama 30 detik, izin tidak tersedia, GPS mati, atau lokasi di luar batas membuat multiplier 1×.
4. Fix valid di dalam kotak area Indralaya atau Bukit Besar membuat multiplier aktif 2×. UI menampilkan area yang terdeteksi dan status buff.
5. Pengali berlaku pada klik celengan, pemasukan pasif produsen yang berjalan saat aplikasi foreground, dan pembayaran kotor judi. Nilai taruhan, pembayaran nol/kekalahan, serta pemasukan offline tidak digandakan. Jika pemantauan dimatikan atau app ke background, multiplier kembali 1×.
6. Pengali tidak memberi bonus saldo terpisah dan tidak memiliki cooldown. totalEarned serta statistik hadiah judi mencatat nilai setelah pengali.

Koordinat hanya diproses lokal di memori; tidak ditulis ke database, log, atau jaringan. Tidak ada izin background location, Maps SDK, backend, atau API key. Geofence lokal bukan perlindungan anti-cheat.

## Aturan incremental dan judi

- Saldo awal Rp500.000; klik memberi Rp15.000. Kerja Ganda menggandakan klik, Celengan Baja meningkatkan hasil 50%, Koin Keberuntungan menambah Rp10.000 per klik.
- Lima belas produsen memiliki biaya dasar yang dipangkas 20% dari rancangan awal; harga usaha sejenis naik 10% majemuk. Kasir 24 Jam menambah pendapatan produsen 25%, Kartu Diskon Grosir mengurangi harga 15%, dan Autotap Kucing menambah pemasukan setara klik dasar setiap 10 detik.
- Pendapatan offline dihitung paling lama delapan jam (sepuluh jam dengan Mesin Waktu DIY) pada pengali lokasi 1×.
- Judi menggunakan saldo virtual. Dua putaran awal membayar bruto 2×; peluang selanjutnya kalah/2×/10× sebesar 85/14/1, lalu 84/14/2 sesudah peningkatan Jackpot. VIP membuka taruhan Rp1.000.000. Buff kampus menggandakan pembayaran kemenangan yang sedang diberikan, bukan jumlah taruhan atau dampak kalah.
- Tidak ada pembayaran, akun, backend, atau transaksi uang sungguhan.

## Room dan migrasi

Database versi 1 menyimpan sesi/bulan prototipe edukatif. Migrasi 1→2 mempertahankan tabel tersebut dan membuat incremental_state serta producer_counts. Migrasi 2→3 menambahkan kolom lastLocationBonusAtMillis. Migrasi 3→4 menambahkan tujuh flag boolean untuk upgrade baru dengan nilai default false. Kolom bonus lama tetap dipertahankan demi kompatibilitas. Katalog tidak mengubah ID empat usaha pertama; item baru disimpan memakai ID masing-masing. Rantai migrasi sudah terdaftar di Room, tetapi belum diuji dengan database lama berisi data.

## Bentuk kode

- IncrementalGame.kt — aturan domain, multiplier pemasukan, dan model state.
- MainActivity.kt — pemuatan, navigasi, aksi, persistensi Room, dan multiplier dari status GPS.
- GameFragments.kt — layar, adapter toko, preferensi tampilan, share Intent, dan UI izin/buff kampus.
- CampusLocation.kt — batas area kampus, pemeriksaan fix, dan monitoring GPS foreground.
- GamePreferences.kt — SharedPreferences untuk animasi dan opt-in buff kampus.
- data/ — entity, DAO, database, migrasi, dan repository.

## Materi Android yang digunakan

| Materi | Pemakaian |
|---|---|
| Kotlin, Activity, Fragment, Views/XML | UI dan logika lokal |
| Room | Progres game; kolom bonus lama dipertahankan untuk kompatibilitas |
| RecyclerView | Daftar toko dengan scroll mandiri |
| SharedPreferences | Animasi dan pilihan monitoring buff kampus |
| Intent | Berbagi statistik |
| Runtime permissions dan GPS | Buff pendapatan opsional di foreground |
| Backend, Maps SDK, Retrofit, FCM | Tidak digunakan |
