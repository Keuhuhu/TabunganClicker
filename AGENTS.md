# Instruksi kerja Android Tabungan Pintar

Instruksi ini berlaku untuk `android/` saja. Game web di root, `src/`, dan `styles/` tetap memiliki scope serta status sendiri.

## Sebelum bekerja

1. Baca [README Android](README.md), [rencana](../docs/android-uas-plan.md), [status](../docs/android-project-status.md), [arsitektur](../docs/android-architecture.md), dan [checklist](../docs/android-acceptance.md).
2. Periksa kode aktual sebelum menyimpulkan fitur sudah berjalan.

## Scope Android aktif

- Satu pengembang; aplikasi native Kotlin dan Android Views/XML dengan layout potret yang dapat digulir.
- Game incremental memakai Rupiah: klik Kerja, produsen pemasukan berulang, peningkatan, statistik lokal, dan meja judi dengan saldo virtual.
- Tidak ada materi edukasi, kuis, cerita, event bulanan, kalender 12 bulan, ending naratif, WebView, akun, backend, atau sinkronisasi cloud.
- Jangan mengubah `src/`, `styles/`, atau scope browser tanpa permintaan eksplisit.
- Pendapatan offline dibatasi delapan jam; semua nominal dalam game dan tidak ada transaksi uang sungguhan.
- Pertahankan migrasi database yang aman. Jangan hapus tabel lama sebelum terbukti tidak dibutuhkan oleh migrasi/data pengguna.

## Dokumentasi dan pemeriksaan

- Setelah perubahan scope atau fitur, perbarui `../docs/android-project-status.md`, rencana/arsitektur bila keputusan berubah, dan checklist sesuai hasil yang benar-benar diperiksa.
- Pisahkan bukti kompilasi dari uji emulator/perangkat. Jangan menyebut migrasi atau alur runtime lulus tanpa pengujian nyata.
- Jangan tambahkan kredensial atau backend ke source. Jika papan peringkat daring dibutuhkan, tentukan layanan dan konfigurasi secara terpisah.
- Jangan jalankan tes atau pemeriksaan tambahan yang tidak diminta; build kompilasi boleh dipakai untuk memastikan source dapat dibuat.
