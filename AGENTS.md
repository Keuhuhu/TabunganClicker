# Instruksi kerja Android Tabungan Pintar

Instruksi ini berlaku untuk folder android/ saja. Game web di root, src/, dan styles/ tetap memiliki scope serta status sendiri.

## Sebelum bekerja

1. Baca README Android, rencana, status, arsitektur, dan checklist pada docs Android.
2. Periksa kode aktual sebelum menyimpulkan fitur sudah berjalan.

## Scope Android aktif

- Satu pengembang; aplikasi native Kotlin dan Android Views/XML dengan layout potret yang dapat digulir.
- Game incremental memakai Rupiah virtual: klik Kerja, produsen pemasukan berulang, peningkatan, statistik lokal, dan meja judi virtual.
- Katalog aktif berisi 15 usaha dan 10 upgrade di `IncrementalGame.kt`; harga dasar usaha telah dibuat 20% lebih rendah agar awal permainan ramah. Harga usaha sejenis berikutnya naik 10% majemuk setiap kali dibeli.
- Shop menampilkan simbol pixel unik untuk tiap usaha dan upgrade melalui custom Android View; nama dan informasi pembelian tetap berupa teks yang dapat dibaca.
- Shop memakai RecyclerView. SharedPreferences menyimpan pengaturan animasi ringan dan pilihan untuk mengaktifkan buff kampus. Intent chooser membagikan statistik saja.
- Buff GPS opsional menggandakan seluruh pemasukan aktif menjadi 2× ketika fix yang segar dan akurat menunjukkan pemain berada di UNSRI Indralaya atau Bukit Besar. Ini berlaku untuk klik, pemasukan produsen, dan hadiah judi; nilai taruhan dan kekalahan tidak digandakan.
- Pemain mengaktifkan pemantauan dari tombol di layar Main. Izin lokasi diminta saat itu; GPS hanya dipantau saat Activity foreground. Fix harus berusia maksimal 30 detik dan akurasinya maksimal 100 meter. Di luar area, saat lokasi tidak valid, pemantauan mati, atau aplikasi di background, pengali adalah 1×. Pemasukan offline tidak digandakan.
- Jangan menyimpan, mencatat, atau mengirim koordinat. Aplikasi tetap dapat dimainkan jika izin ditolak.
- Tidak ada materi edukasi, kuis, cerita, event bulanan, kalender 12 bulan, ending naratif, WebView, akun, backend, atau sinkronisasi cloud.
- Jangan mengubah src/, styles/, atau scope browser tanpa permintaan eksplisit.
- Pendapatan offline dibatasi delapan jam; Mesin Waktu DIY menambah batas dua jam. Seluruh saldo adalah virtual dan tidak ada pembayaran uang sungguhan.
- Pertahankan migrasi Room yang aman. Database versi 4 memiliki kolom lastLocationBonusAtMillis dari implementasi bonus lama serta tujuh flag upgrade baru. Kolom itu kini tidak dipakai, tetapi dipertahankan demi kompatibilitas data.

## Dokumentasi dan pemeriksaan

- Dokumen Android kanonis untuk repository ini berada di folder docs/; pada workspace proyek induk folder itu terlihat sebagai android/docs/. Di workspace gabungan, selaraskan pula salinan ../docs/android-*.md serta bagian Android pada README induk jika berkas tersebut tersedia.
- Setelah perubahan fitur atau scope, perbarui status, rencana/arsitektur bila keputusan berubah, checklist, dan README Android.
- Pisahkan bukti kompilasi dari uji emulator/perangkat dan migrasi database. Jangan menyatakan runtime atau migrasi lulus tanpa pemeriksaan nyata.
- Jangan menambahkan kredensial atau backend. Koordinat hanya dipakai untuk pemeriksaan lokal dan tidak disimpan/dikirim.
- Jangan menambahkan atau menjalankan tes otomatis kecuali diminta. Build kompilasi boleh dipakai untuk memastikan source dapat dibuat.
