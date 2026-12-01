# Rencana UAS Android: Tabungan Pintar Incremental

**Status:** buff GPS 2× untuk pemasukan aktif sudah diimplementasikan dan build debug berhasil pada 1 Desember; uji runtime masih menunggu. Detail dan bukti ada di [status proyek](android-project-status.md).  
**Pelaksana:** satu pengembang.  
**Tenggat UAS:** 9 Desember 2026.

## Tujuan dan batas port

Membuat game incremental Android native dengan Kotlin dan Android Views/XML, memakai identitas serta mata uang Rupiah dari Tabungan Pintar. Pemain mengetuk celengan, membeli usaha yang menghasilkan uang virtual per detik, lalu memakai saldo virtual pada meja judi. Tidak ada WebView, login, backend, atau sinkronisasi progres dengan game browser.

Perubahan berlaku untuk port Android. Game browser di root repo tetap berdiri sendiri.

## Fitur permainan

- Saldo awal Rp500.000. Klik Kerja memberi Rp15.000; peningkatan Kerja Ganda berharga Rp1.000.000 dan menggandakan hasil klik.
- Empat usaha berulang: Kerja Sampingan (Rp250.000, +Rp1.000/detik), Usaha Kecil (Rp2.500.000, +Rp15.000/detik), Toko (Rp25.000.000, +Rp200.000/detik), dan Perusahaan (Rp250.000.000, +Rp2.500.000/detik). Harga berikutnya naik 15% secara majemuk per usaha.
- Pendapatan usaha berjalan saat aplikasi aktif. Saat dibuka kembali, pendapatan offline dihitung paling lama delapan jam.
- Shop memakai RecyclerView dengan scroll independen agar katalog dan peningkatan dapat digulir pada layar potret.
- Meja Judi memakai saldo dalam game saja. Taruhan standar Rp50.000, Rp100.000, dan Rp200.000. Dua putaran pertama memberi pembayaran kotor 2×. Peluang berikutnya 85/14/1 untuk kalah/2×/10×. Upgrade Jackpot mengubah peluang menjadi 84/14/2. Akses VIP membuka taruhan Rp1.000.000.
- Statistik lokal menunjukkan saldo, pemasukan/pengeluaran kumulatif, jumlah klik, pendapatan per detik, serta statistik judi.
- Pengaturan Animasi Game disimpan pada SharedPreferences dan aktif secara default. Pengguna dapat menonaktifkan animasi ketukan dan hadiah.
- Intent ACTION_SEND membuka chooser Android untuk membagikan ringkasan statistik game. Isi tidak memuat identitas akun atau data lokasi.
- Buff kampus opsional mengalikan semua pemasukan aktif menjadi 2× selama fix lokasi segar dan akurat menunjukkan pemain berada di area UNSRI Indralaya atau Bukit Besar. Efek berlaku pada klik celengan, pemasukan produsen, dan hadiah judi; taruhan dan kerugian tetap bernilai normal. Saat pemain di luar area atau pemeriksaan lokasi tidak valid, pengali kembali ke 1×.
- Pemain mengaktifkan pemeriksaan melalui tombol layar Main. Izin lokasi presisi diminta saat tombol ditekan. Pemantauan hanya berjalan selama Activity foreground; pemasukan offline tidak mendapat buff karena lokasi tidak dipantau di background. Fix harus berusia paling lama 30 detik dan berakurasi maksimal 100 meter. Tidak memakai background location, Maps SDK, backend, atau API key. Koordinat tidak disimpan, dicatat, atau dikirim.
- Semua nominal adalah saldo virtual; geofence lokal bukan perlindungan anti-cheat untuk leaderboard atau transaksi uang sungguhan.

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
- Room versi 3 mempertahankan migrasi 1→2 yang membuat tabel incremental. Migrasi 2→3 menambahkan lastLocationBonusAtMillis untuk versi lama. Kolom tersebut kini tidak digunakan oleh logika game, tetapi tetap dipertahankan agar skema pengguna yang sudah ada tidak perlu dihapus atau dimigrasikan lagi.
- Android meminta ACCESS_FINE_LOCATION dan ACCESS_COARSE_LOCATION bersama saat pemain menyalakan buff. Pengali 2× hanya aktif sesudah pemantau menerima fix GPS baru dengan usia maksimal 30 detik, akurasi maksimal 100 meter, dan koordinat dalam batas kampus. Lokasi di luar area, izin tidak tersedia, GPS mati, fix tidak segar, atau aplikasi berpindah ke background mengembalikan kondisi normal 1×.
- MainActivity menerapkan pengali pada hadiah klik, pendapatan produsen yang terakru selama foreground, serta pembayaran kotor judi. Kerugian dan biaya taruhan tidak digandakan. Akumulasi offline memakai pengali default 1×.
- Geofence kampus menggunakan batas koordinat dari dokumen UNSRI: [dokumen lokasi kampus UNSRI](https://sdgscenter.unsri.net/wp-content/uploads/2024/11/SDGs-UNSRI-COMPLETE-2023-FINAL-1.pdf). Koordinat hanya diproses di perangkat dan tidak dicatat.
- Pengaturan ringan memakai SharedPreferences. Statistik dibagikan sebagai teks melalui Intent; tidak ada API pihak ketiga.
- Namespace/application ID tetap com.example.tabunganpintar. Baseline: AGP 9.5.3, Gradle 9.6, compile/target SDK 37, minimum SDK 24.

## Urutan kerja menuju tenggat

| Periode | Fokus | Hasil |
|---|---|---|
| 28 Nov–1 Des | Loop incremental, migrasi Room, Shop RecyclerView, animasi, share, dan buff GPS | Source dikerjakan; status build tercantum di status proyek |
| 2–5 Des | Uji perangkat, buff di dua kampus, izin/GPS gagal, persistensi dan migrasi v2→v3 | Temuan runtime ditangani |
| 6–8 Des | Validasi manual, perapian layar kecil, build APK demo, dokumentasi bukti | Paket demo siap |
| 9 Des | Penyerahan UAS | APK dan demonstrasi |

## Kriteria selesai

APK harus dapat dibuild dan dipasang; layar utama, toko, statistik, dan meja judi dapat dipakai; progres Room tetap ada setelah restart dan migrasi lama tidak menjatuhkan data; pengaturan animasi bertahan; share hanya mengirim ringkasan statistik; serta buff 2× hanya aktif pada pemasukan berjalan ketika lokasi kampus valid. Klik, pemasukan produsen, dan hadiah judi harus terkena pengali; pemasukan offline dan kerugian taruhan tidak. Status build dan uji manual dicatat terpisah dalam [status proyek](android-project-status.md) dan [checklist penerimaan](android-acceptance.md). Build bukan bukti uji runtime.
