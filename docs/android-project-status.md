# Status proyek Android

**Diperbarui:** 2 Desember 2026
**Sumber status tunggal:** status game web ada di `../docs/project-status.md` dan tetap terpisah.

## Ringkasan

Port Android adalah game incremental native dengan layar Main, Usaha, Statistik, dan Meja Judi. Katalog live kini berisi 15 usaha dan 10 upgrade. Untuk membuat awal permainan lebih ramah, biaya dasar semua usaha diturunkan 20% dari rancangan sebelumnya; saldo awal Rp500.000 cukup untuk membeli dua Uang Jajan. Harga usaha sejenis berikutnya tetap naik majemuk 10%. Upgrade baru tersimpan melalui migrasi Room versi 3→4.

Perubahan katalog dan ekonomi ini belum diverifikasi di emulator. Build debug terbaru dicatat setelah pemeriksaan selesai di bagian Hasil pemeriksaan. Room sudah memiliki migrasi 3→4 di source, tetapi belum dicoba terhadap database lama yang memiliki progres.

## Kondisi source

| Area | Status | Bukti dan batas |
|---|---|---|
| Game incremental | Source diperluas | 15 usaha, 10 upgrade, klik manual, pemasukan pasif, statistik, offline income, dan judi saldo virtual. Runtime belum diperiksa. |
| Ekonomi awal | Source diperbarui | Saldo awal Rp500.000; Uang Jajan kini berharga Rp200.000; biaya dasar turun 20%, harga berulang naik 10%. Save lama mempertahankan jumlah empat usaha lama melalui ID yang sama. |
| Shop RecyclerView | Source tersedia | 15 usaha dan 10 upgrade disajikan dalam daftar dengan scroll sendiri. Status kepemilikan dan harga telah diikat ke state game. Scroll/binding belum diperiksa runtime. |
| Ikon Shop | Source diperbarui | Dua puluh lima simbol pixel unik digambar pada Canvas; badge angka/kata diganti dan nama item tetap tersedia untuk aksesibilitas. Belum diperiksa secara visual di emulator. |
| Upgrade dan persistensi | Source tersedia | Tujuh upgrade baru masuk ke entity dan migrasi Room 3→4. Penyimpanan setelah dibeli belum diuji di perangkat. |
| Preferensi animasi | Source tersedia | SharedPreferences, aktif secara default; restart belum diuji. |
| Share statistik | Source tersedia | ACTION_SEND text/plain melalui chooser; chooser belum diuji di perangkat. |
| Buff GPS 2× | Source tersedia | Fix segar dan akurat di area UNSRI Indralaya/Bukit Besar menggandakan klik, income aktif, dan payout judi. Kondisi gagal, izin, dan lokasi fisik belum diuji. |
| Privasi lokasi | Source diperiksa | Opt-in lokal; monitoring berhenti saat Activity masuk background. Koordinat tidak disimpan/dikirim. Pemeriksaan runtime/network belum dilakukan. |
| Room dan migrasi | Source diperbarui | Database v4, termasuk kolom upgrade baru. Rantai migrasi 1→2→3→4 belum diuji pada database berisi data. |
| Backend | Tidak ada | APK tetap offline; tanpa akun, Supabase, atau sinkron progres web. |
| Uji perangkat | Belum dilakukan untuk perubahan terbaru | Belum ada catatan emulator/perangkat untuk katalog, upgrade, atau GPS. |

## Katalog usaha

Pendapatan menunjukkan hasil per unit per detik. Biaya adalah biaya dasar unit pertama sebelum diskon; harga berikutnya dikali 1,10 untuk setiap unit yang sudah dimiliki.

| # | Usaha | Biaya awal | Pendapatan |
|---:|---|---:|---:|
| 1 | Uang Jajan | Rp200.000 | Rp1.000/detik |
| 2 | Jasa Titip Kantin | Rp2.000.000 | Rp15.000/detik |
| 3 | Rental Charger | Rp20.000.000 | Rp200.000/detik |
| 4 | Risol Mayo | Rp200.000.000 | Rp2.500.000/detik |
| 5 | Warung Mi Instan | Rp400.000.000 | Rp5.000.000/detik |
| 6 | Laundry Sepatu | Rp1.000.000.000 | Rp12.500.000/detik |
| 7 | Minimarket Kampus | Rp2.400.000.000 | Rp30.000.000/detik |
| 8 | Usaha Kos | Rp6.000.000.000 | Rp75.000.000/detik |
| 9 | Perusahaan Perbankan | Rp14.400.000.000 | Rp180.000.000/detik |
| 10 | Tambang Batu Bara | Rp36.000.000.000 | Rp450.000.000/detik |
| 11 | Kilang Minyak | Rp88.000.000.000 | Rp1.100.000.000/detik |
| 12 | Armada Kapal Kargo | Rp220.000.000.000 | Rp2.750.000.000/detik |
| 13 | Imperium Perputaran Uang | Rp560.000.000.000 | Rp7.000.000.000/detik |
| 14 | Tambang Asteroid | Rp1.400.000.000.000 | Rp17.500.000.000/detik |
| 15 | Mesin Waktu | Rp3.600.000.000.000 | Rp45.000.000.000/detik |

## Upgrade

| Upgrade | Harga | Efek source |
|---|---:|---|
| Kerja Ganda | Rp1.000.000 | Klik menghasilkan 2× uang |
| Akses Meja VIP | Rp350.000 | Membuka taruhan Rp1.000.000 |
| Peluang Jackpot ×2 | Rp250.000 | Peluang jackpot menjadi 2% |
| Autotap Kucing | Rp2.500.000 | Income setara klik dasar setiap 10 detik |
| Celengan Baja | Rp2.000.000 | Nilai klik naik 50% |
| Kasir 24 Jam | Rp10.000.000 | Pendapatan produsen naik 25% |
| Kartu Diskon Grosir | Rp5.000.000 | Biaya produsen turun 15% |
| Mesin Waktu DIY | Rp20.000.000 | Batas income offline bertambah 2 jam |
| Asuransi Boncos | Rp4.000.000 | Mengembalikan 25% taruhan ketika kalah |
| Koin Keberuntungan | Rp2.000.000 | Menambah Rp10.000 untuk setiap klik |

## Hasil pemeriksaan

| Tanggal | Pemeriksaan | Hasil |
|---|---|---|
| 2 Des 2026 | `assembleDebug` setelah ikon Shop pixel diterapkan | BUILD SUCCESSFUL dalam 57 detik; APK debug dibuat di `app/build/outputs/apk/debug/app-debug.apk`. Build hanya memeriksa kompilasi, bukan perilaku visual runtime atau migrasi data lama. |
| Sebelum 1 Des 2026 | Uji loop inti manual | Pengguna melaporkan lulus; perangkat, API, dan langkah uji tidak dicatat. |

## Pekerjaan berikutnya

1. Pasang build terbaru dan pastikan pemasangan baru menampilkan 15 usaha dan 10 upgrade.
2. Periksa saldo awal Rp500.000 dapat membeli dua Uang Jajan dan harga usaha sejenis naik 10%: Rp200.000, Rp220.000, lalu Rp242.000.
3. Beli setiap jenis upgrade, periksa efeknya, keluar dan buka ulang aplikasi untuk memastikan status bertahan.
4. Uji migrasi Room dari save versi sebelumnya dengan saldo dan jumlah usaha nyata sebelum mengganti atau menghapus data aplikasi.
5. Uji GPS di kedua area UNSRI, izin ditolak, GPS mati, lokasi tidak akurat, dan kondisi app background.
6. Periksa Shop, tampilan potret kecil, animasi off, share chooser, serta APK demo di perangkat.

Build sukses tidak dianggap sebagai bukti bahwa langkah runtime tersebut sudah lulus.
