# Status proyek Android

**Diperbarui:** 1 Desember 2026  
**Sumber status tunggal:** status game web dicatat terpisah di project-status.md.

## Ringkasan

Port Android adalah game incremental native dengan layar Main, Usaha, Statistik, dan Meja Judi. Fitur yang telah ditambahkan mencakup Shop RecyclerView, preferensi animasi, share statistik via Intent, serta buff GPS opsional yang menggandakan pemasukan aktif di area UNSRI Indralaya atau Bukit Besar.

Perubahan buff GPS 2× berhasil dikompilasi dalam build debug pada 1 Desember. Belum ada pemeriksaan runtime di emulator/perangkat untuk perilaku buff, izin, lokasi, dan migrasi Room. Migrasi Room versi 2→3 juga belum diuji pada database berisi data.

Pengguna sebelumnya melaporkan pemeriksaan manual loop inti berhasil. Perangkat/API dan bukti langkah tidak dicatat, sehingga laporan itu tidak dianggap sebagai verifikasi fitur baru.

## Kondisi source

| Area | Status | Bukti dan batas |
|---|---|---|
| Platform dan loop incremental | Source tersedia | Kotlin, XML, Room, empat layar; saldo awal Rp500.000, klik Rp15.000, empat usaha, upgrade, judi virtual, dan offline cap 8 jam. |
| Shop RecyclerView | Source dan build lulus | RecyclerView + ListAdapter/DiffUtil dengan daftar produsen dan upgrade. Pengguliran dan binding saldo/harga belum diuji runtime. |
| Preferensi animasi | Source dan build lulus | SharedPreferences, default aktif; switch berada di Statistik. Restart dan penghormatan seluruh animasi belum diuji runtime. |
| Share statistik | Source dan build lulus | ACTION_SEND text/plain melalui chooser. Payload tidak memuat nama, email, atau lokasi; chooser belum diuji di perangkat. |
| Buff GPS 2× | Source dan build lulus | Saat aktif di foreground dengan fix berusia maksimal 30 detik dan akurasi maksimal 100m di area kampus, pengali berlaku pada klik, pemasukan produsen, dan hadiah judi. Taruhan, kerugian, dan pemasukan offline tidak dikalikan. Pengujian lokasi, izin, status gagal, dan runtime belum dilakukan. |
| Privasi lokasi | Source diperiksa | Opt-in disimpan di SharedPreferences. Monitoring dihentikan saat Activity masuk background. Koordinat tidak disimpan atau dikirim. Pemeriksaan jaringan/runtime belum dilakukan. |
| Room dan migrasi | Source dan build lulus | Database v3. Kolom timestamp bonus lama tetap ada untuk kompatibilitas tetapi tidak dipakai. Migrasi versi 2 berisi progres belum diuji. |
| UI arcade | Source tersedia | Box bersudut membulat, teks pixel selektif, shop ringkas K/Jt/M/T, animasi yang dapat dimatikan. Tampilan setelah fitur baru belum diperiksa. |
| Backend | Tidak ada | APK tetap offline; tidak login, memakai Supabase, atau sinkron progres dengan web. |
| Uji perangkat | Belum dilakukan untuk fitur baru | Tidak ada pemeriksaan emulator/perangkat dalam pekerjaan ini. |

## Hasil pemeriksaan

| Tanggal | Pemeriksaan | Hasil |
|---|---|---|
| 1 Des 2026 | assembleDebug dengan Gradle 9.6, tanpa configuration cache, daemon tunggal, dan compiler Kotlin in-process | BUILD SUCCESSFUL dalam 1 menit 32 detik; APK debug berhasil dibuat. Kompilator memberi warning bahwa LocationProvider dan OUT_OF_SERVICE deprecated pada Android API; tidak menghentikan build. |
| 1 Des 2026 | Pemeriksaan source dan dokumentasi Android | Perubahan buff lama sekali klaim diganti dengan multiplier aktif; dokumentasi Android diperbarui. Tidak ada perubahan pada src/ atau styles/ game web. Perubahan .idea yang sudah ada dipertahankan. |
| Sebelum 1 Des 2026 | Uji loop inti manual | Pengguna melaporkan lulus; perangkat, API, dan catatan langkah tidak tersedia. |
| Menunggu | Share, toggle animasi, Shop RecyclerView, buff GPS, migrasi v2→v3 | Belum diuji di emulator/perangkat. |

## Pekerjaan berikutnya

1. Uji di perangkat: izin lokasi baru ditanya setelah tombol ditekan; penolakan tetap memungkinkan bermain; GPS mati, lokasi tidak akurat, fix lama, atau di luar kampus membuat pengali 1×.
2. Dengan lokasi kampus valid, periksa klik, pendapatan produsen, dan pembayaran kemenangan judi tepat 2×. Pastikan biaya taruhan, kerugian, dan pendapatan offline tidak ikut berlipat.
3. Uji aplikasi masuk background lalu kembali: pemantauan harus berhenti di background, pilihan opt-in bertahan, dan pemantauan berlanjut hanya saat Activity foreground.
4. Uji Room pada database v2 berisi progres; saldo/upgrade/usaha harus bertahan dan kolom bonus lama tidak mengubah saldo.
5. Uji Shop scroll terpisah, status pembelian dan biaya; uji switch animasi setelah pindah layar dan restart.
6. Uji Intent chooser dan pastikan hanya ringkasan statistik yang muncul.
7. Periksa layout di ponsel potret kecil/besar serta build APK debug untuk demo.

## Keputusan ekonomi

| Produsen | Biaya awal | Pendapatan | Harga berikutnya |
|---|---:|---:|---|
| Kerja Sampingan | Rp250.000 | Rp1.000/detik | ×1,15 |
| Usaha Kecil | Rp2.500.000 | Rp15.000/detik | ×1,15 |
| Toko | Rp25.000.000 | Rp200.000/detik | ×1,15 |
| Perusahaan | Rp250.000.000 | Rp2.500.000/detik | ×1,15 |

Nilai adalah saldo game, bukan uang sungguhan. Buff lokasi diperiksa lokal dan tidak dirancang sebagai sistem anti-cheat.
