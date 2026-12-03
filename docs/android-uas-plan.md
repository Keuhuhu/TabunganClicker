# Rencana UAS Android: Tabungan Pintar Incremental

**Status:** katalog 15 usaha dan 10 upgrade, pertumbuhan harga 10%, serta pemangkasan harga dasar 20% sudah diimplementasikan. Build debug lulus pada 2 Desember; uji runtime masih harus dilakukan. Bukti dan rincian ada di [status proyek](android-project-status.md).
**Pelaksana:** satu pengembang.
**Tenggat UAS:** 9 Desember 2026.

## Tujuan dan batas port

Membuat game incremental Android native dengan Kotlin dan Android Views/XML, memakai identitas serta mata uang Rupiah dari Tabungan Pintar. Pemain mengetuk celengan, membeli usaha yang menghasilkan uang virtual per detik, lalu memakai saldo virtual pada meja judi. Tidak ada WebView, login, backend, atau sinkronisasi progres dengan game browser.

Perubahan berlaku untuk port Android. Game browser di root repo tetap berdiri sendiri.

## Fitur permainan

- Saldo awal Rp500.000. Klik Kerja memberi Rp15.000; peningkatan Kerja Ganda berharga Rp1.000.000 dan menggandakan hasil klik.
- Tersedia 15 usaha berulang dari Uang Jajan hingga Mesin Waktu. Harga dasar usaha dibuat 20% lebih rendah untuk mempercepat awal permainan; pemain dengan saldo awal Rp500.000 dapat membeli dua Uang Jajan. Harga berikutnya untuk usaha sejenis naik 10% secara majemuk.
- Pendapatan usaha berjalan saat aplikasi aktif. Saat dibuka kembali, pendapatan offline dihitung paling lama delapan jam, atau sepuluh jam setelah Mesin Waktu DIY dibeli.
- Shop memakai RecyclerView dengan scroll independen agar katalog dan peningkatan dapat digulir pada layar potret.
- Setiap baris usaha dan upgrade di Shop memakai simbol pixel unik tanpa teks atau angka di dalam ikon; nama, efek, dan harga tetap terlihat sebagai teks.
- Meja Judi memakai saldo dalam game saja. Taruhan standar Rp50.000, Rp100.000, dan Rp200.000. Dua putaran pertama memberi pembayaran kotor 2×. Peluang berikutnya 85/14/1 untuk kalah/2×/10×. Upgrade Jackpot mengubah peluang menjadi 84/14/2. Akses VIP membuka taruhan Rp1.000.000.
- Statistik lokal menunjukkan saldo, pemasukan/pengeluaran kumulatif, jumlah klik, pendapatan per detik, serta statistik judi.
- Pengaturan Animasi Game disimpan pada SharedPreferences dan aktif secara default. Pengguna dapat menonaktifkan animasi ketukan dan hadiah.
- Intent ACTION_SEND membuka chooser Android untuk membagikan ringkasan statistik game. Isi tidak memuat identitas akun atau data lokasi.
- Buff kampus opsional mengalikan semua pemasukan aktif menjadi 2× selama fix lokasi segar dan akurat menunjukkan pemain berada di area UNSRI Indralaya atau Bukit Besar. Efek berlaku pada klik celengan, pemasukan produsen, dan hadiah judi; taruhan dan kerugian tetap bernilai normal. Saat pemain di luar area atau pemeriksaan lokasi tidak valid, pengali kembali ke 1×.
- Pemain mengaktifkan pemeriksaan melalui tombol layar Main. Izin lokasi presisi diminta saat tombol ditekan. Pemantauan hanya berjalan selama Activity foreground; pemasukan offline tidak mendapat buff karena lokasi tidak dipantau di background. Fix harus berusia paling lama 30 detik dan berakurasi maksimal 100 meter. Tidak memakai background location, Maps SDK, backend, atau API key. Koordinat tidak disimpan, dicatat, atau dikirim.
- Semua nominal adalah saldo virtual; geofence lokal bukan perlindungan anti-cheat untuk leaderboard atau transaksi uang sungguhan.

## Katalog permainan yang sudah diimplementasikan

Semua item berikut tersedia di Shop. ID empat usaha pertama dipertahankan agar jumlah milik pemain pada save lama tetap terbaca. Harga dasar usaha 20% di bawah rancangan awal; pendapatan per detik mengikuti nilai dalam tabel status.

### 15 usaha

1. Uang Jajan
2. Jasa Titip Kantin
3. Rental Charger
4. Risol Mayo
5. Warung Mi Instan
6. Laundry Sepatu
7. Minimarket Kampus
8. Usaha Kos
9. Perusahaan Perbankan
10. Tambang Batu Bara
11. Kilang Minyak
12. Armada Kapal Kargo
13. Imperium Perputaran Uang
14. Tambang Asteroid
15. Mesin Waktu

### 10 upgrade

1. Kerja Ganda — klik menghasilkan 2× uang; Rp1.000.000.
2. Akses Meja VIP — membuka taruhan Rp1.000.000; Rp350.000.
3. Peluang Jackpot ×2 — peluang jackpot naik 1% ke 2%; Rp250.000.
4. Autotap Kucing — menambah pemasukan sebesar satu klik setiap 10 detik; Rp2.500.000.
5. Celengan Baja — nilai klik bertambah 50%; Rp2.000.000.
6. Kasir 24 Jam — pendapatan usaha bertambah 25%; Rp10.000.000.
7. Kartu Diskon Grosir — harga usaha turun 15%; Rp5.000.000.
8. Mesin Waktu DIY — batas pemasukan offline naik dari 8 ke 10 jam; Rp20.000.000.
9. Asuransi Boncos — mengembalikan 25% taruhan saat kalah; Rp4.000.000.
10. Koin Keberuntungan — menambah Rp10.000 pada setiap klik; Rp2.000.000.

## Hal yang dihapus dari APK

APK tidak menyertakan materi edukasi, kuis, cerita utama atau bulanan, kalender 12 bulan, event berkala, refleksi, ataupun ending naratif. Game menjadi loop incremental tanpa akhir simulasi tahunan.

## Materi Android yang diterapkan

| Materi | Penerapan |
|---|---|
| Kotlin, Activity, Fragment, Views/XML | Empat layar utama dalam satu Activity dengan navigasi bawah |
| Room | Saldo, statistik, jumlah usaha, peningkatan; kolom bonus lokasi lama tetap ada demi kompatibilitas |
| RecyclerView | Katalog usaha dan peningkatan dengan daftar yang dapat digulir mandiri |
| SharedPreferences | Preferensi animasi dan pilihan aktifkan buff kampus |
| Intent | Berbagi ringkasan statistik melalui chooser sistem Android |
| GPS dan izin runtime | Buff pemasukan 2× lokal berdasarkan fix foreground pada dua area kampus |
| Retrofit/backend, Maps SDK, FCM | Tidak digunakan |

## Keputusan teknis

- Engine Kotlin menangani klik, biaya usaha, pemasukan offline, peningkatan, taruhan, dan pengali pemasukan kampus.
- Room versi 4 mempertahankan migrasi 1→2 yang membuat tabel incremental dan 2→3 yang menambahkan lastLocationBonusAtMillis untuk versi lama. Migrasi 3→4 menambahkan tujuh flag untuk upgrade baru dengan default false; tidak menghapus data saldo atau jumlah usaha.
- Harga usaha sejenis berikutnya dihitung dari jumlah yang sudah dimiliki dengan faktor 1,10 majemuk. Perubahan faktor tidak mengubah skema Room; save lama memakai faktor baru pada pembelian berikutnya.
- Android meminta ACCESS_FINE_LOCATION dan ACCESS_COARSE_LOCATION bersama saat pemain menyalakan buff. Pengali 2× hanya aktif sesudah pemantau menerima fix GPS baru dengan usia maksimal 30 detik, akurasi maksimal 100 meter, dan koordinat dalam batas kampus. Lokasi di luar area, izin tidak tersedia, GPS mati, fix tidak segar, atau aplikasi berpindah ke background mengembalikan kondisi normal 1×.
- MainActivity menerapkan pengali pada hadiah klik, pendapatan produsen yang terakru selama foreground, serta pembayaran kotor judi. Kerugian dan biaya taruhan tidak digandakan. Akumulasi offline memakai pengali default 1×.
- Geofence kampus menggunakan batas koordinat dari dokumen UNSRI: [dokumen lokasi kampus UNSRI](https://sdgscenter.unsri.net/wp-content/uploads/2024/11/SDGs-UNSRI-COMPLETE-2023-FINAL-1.pdf). Koordinat hanya diproses di perangkat dan tidak dicatat.
- Pengaturan ringan memakai SharedPreferences. Statistik dibagikan sebagai teks melalui Intent; tidak ada API pihak ketiga.
- Namespace/application ID tetap com.example.tabunganpintar. Baseline: AGP 9.5.3, Gradle 9.6, compile/target SDK 37, minimum SDK 24.

## Urutan kerja menuju tenggat

| Periode | Fokus | Hasil |
|---|---|---|
| 28 Nov–1 Des | Loop incremental, migrasi Room, Shop RecyclerView, animasi, share, dan buff GPS | Source dikerjakan; status build tercantum di status proyek |
| 2–5 Des | Uji perangkat, buff di dua kampus, izin/GPS gagal, persistensi dan migrasi Room v3→v4 | Temuan runtime ditangani |
| 6–8 Des | Validasi manual, perapian layar kecil, build APK demo, dokumentasi bukti | Paket demo siap |
| 9 Des | Penyerahan UAS | APK dan demonstrasi |

## Kriteria selesai

APK harus dapat dibuild dan dipasang; layar utama, toko, statistik, dan meja judi dapat dipakai; progres Room tetap ada setelah restart dan migrasi lama tidak menjatuhkan data; pengaturan animasi bertahan; share hanya mengirim ringkasan statistik; serta buff 2× hanya aktif pada pemasukan berjalan ketika lokasi kampus valid. Klik, pemasukan produsen, dan hadiah judi harus terkena pengali; pemasukan offline dan kerugian taruhan tidak. Status build dan uji manual dicatat terpisah dalam [status proyek](android-project-status.md) dan [checklist penerimaan](android-acceptance.md). Build bukan bukti uji runtime.
