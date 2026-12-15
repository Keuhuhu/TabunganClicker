# Checklist penerimaan APK Android Tabungan Pintar Incremental

Kasus runtime belum lulus sampai dijalankan pada emulator/perangkat. Catat model perangkat, versi Android/API, langkah, hasil, dan bukti pada [status proyek Android](android-project-status.md). Build berhasil hanya membuktikan kompilasi.

## Build dan database

| ID | Skenario | Status |
|---|---|---|
| SET-01 | Android Studio membuka folder android/ dan Gradle Sync berhasil. | Belum diperiksa pada perubahan katalog |
| SET-02 | `assembleDebug` selesai dan menghasilkan APK dengan source terbaru. | Lulus 5 Des 2026 setelah BottomNavigationView, detail item, Bagikan Statistik, dan FCM, tanpa `google-services.json` (lihat status proyek). |
| SET-03 | `lintDebug` selesai tanpa error. | Lulus 5 Des 2026 setelah perubahan yang sama: 0 error (lihat status proyek untuk peringatan). |
| SET-04 | Dengan `SUPABASE_URL`/`SUPABASE_PUBLISHABLE_KEY` terisi, Gradle Sync dan `assembleDebug` berhasil; dengan secret/service_role key, build gagal dengan pesan yang jelas. | Sebagian: `assembleDebug` berhasil 4 Des 2026 dengan publishable key nyata; jalur penolakan secret key belum dicoba lewat Gradle |
| DB-01 | Instal baru membuat saldo Rp500.000 dan semua 15 usaha serta 10 upgrade. | Belum diuji runtime |
| DB-02 | Migrasi 1→2 mempertahankan tabel sesi/bulan lama. | Belum diuji pada database berisi data |
| DB-03 | Migrasi 2→3 menambah `lastLocationBonusAtMillis` dengan default 0. | Belum diuji pada database versi 2 |
| DB-04 | Migrasi 3→4 menambah tujuh flag upgrade dengan default false dan mempertahankan saldo/usaha lama. | Source terdaftar; migrasi data belum diuji |
| DB-06 | Migrasi ke versi 6: memasang APK baru di atas save versi 4 (atau versi 5 dari build uji Target Tabungan) membuka game dengan saldo, usaha, dan upgrade yang sama; tabel `achievements` terisi 15 butir saat load. | SQL migrasi identik dengan `GameDatabase_Impl` hasil KSP (6 Des 2026); migrasi data belum diuji di HP |
| DB-07 | Migrasi ke versi 7: memasang APK baru di atas save versi 6 mempertahankan saldo, usaha, upgrade, dan pencapaian; tarikan gacha pertama gratis. | Belum diuji runtime |
| DB-05 | Saldo, semua usaha, upgrade, dan statistik bertahan setelah aplikasi dimulai ulang. | Belum diuji |

## Loop, katalog, dan gacha

| ID | Skenario | Status |
|---|---|---|
| GAME-01 | Klik dasar Rp15.000; Kerja Ganda 2×; Celengan Baja +50%; Koin Keberuntungan +Rp10.000 per klik. | Belum diuji runtime |
| GAME-02 | Saldo awal Rp500.000 bisa membeli dua Uang Jajan; harga dasar usaha telah diturunkan 20%. | Belum diuji runtime |
| GAME-03 | Harga Uang Jajan naik 10% majemuk: Rp200.000, Rp220.000, Rp242.000. | Belum diuji runtime |
| GAME-04 | Semua 15 usaha muncul urut dengan biaya dan pendapatan yang sesuai; pembelian menambah income. | Belum diuji runtime |
| GAME-05 | Kartu Diskon Grosir mengurangi biaya unit sebesar 15%, tanpa mengubah kenaikan 10% sebelum diskon. | Belum diuji runtime |
| GAME-06 | Offline income maksimum 8 jam; Mesin Waktu DIY menaikkan cap menjadi 10 jam. | Belum diuji runtime |
| GAM-01 | Tarikan 1× pertama gratis, berikutnya Rp5 juta. Pet pertama otomatis menjadi pendamping dan tampil di samping celengan. | Belum diuji runtime |
| GAM-02 | Tiket Gacha 10× membuka tarikan 10×. Jimat mengubah peluang Legendaris ke 6%. Asuransi mengubah pengembalian ke 50%. | Belum diuji runtime |
| GAM-03 | Salinan ke-3 memainkan perubahan ke wujud manusia dan membuka fotonya di koleksi; bonus menjadi dua kali lipat. Salinan ke-4 mengembalikan sebagian harga tanpa menaikkan total terkumpul. | Belum diuji runtime |
| GAM-04 | Keluar paksa atau memutar layar di tengah animasi: pet dan saldo tetap tersimpan, dan HUD tidak membeku. | Belum diuji runtime |
| GAM-05 | Mengganti atau mengistirahatkan pendamping mengubah pendapatan; posisi celengan, lantai, dan koin tetap rapi di layar 360dp. | Belum diuji runtime |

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
| PREF-02 | Animasi ketukan, koin dan angka hadiah, tekan tombol, pembelian, mesin gacha, dan pindah tab berhenti saat pengaturan dimatikan. | Belum diuji runtime |
| GPS-01 | Izin lokasi baru diminta setelah pemain mengaktifkan buff; menolak izin tidak menghalangi game. | Belum diuji runtime |
| GPS-02 | Fix segar (maksimal 30 detik), akurasi maksimal 100m, dan lokasi di Indralaya/Bukit Besar membuat multiplier menjadi 2×. | Belum diuji pada lokasi fisik |
| GPS-03 | Klik dan pemasukan usaha aktif menjadi 2×; gacha tidak terpengaruh. | Belum diuji runtime |
| GPS-04 | Lokasi invalid, di luar area, GPS mati, izin tidak tersedia, buff off, atau app background mengembalikan penghasilan ke 1×; offline selalu 1×. | Belum diuji runtime |
| GPS-05 | Koordinat tidak disimpan, ditulis ke log, atau dikirim ke jaringan. | Source diperiksa; runtime/network belum diperiksa |
| GPS-06 | Pada perangkat dengan Google Play services, buff memakai Fused Location Provider: status berubah dari "Memeriksa lokasi" ke hasil area dalam ±30 detik; mematikan lokasi saat memantau menampilkan "GPS tidak aktif". | Build lulus 4 Des 2026; belum diuji runtime |
| GPS-07 | Pada emulator/perangkat tanpa Google Play services, buff tetap berjalan lewat LocationManager GPS dengan aturan yang sama. | Belum diuji runtime |
| GPS-08 | Pemain diam di dalam area kampus (emulator: Set Location sekali, lalu tunggu lebih dari 1 menit tanpa mengubah titik): status tetap BUFF 2× AKTIF dan tidak berubah menjadi "Belum ada fix GPS segar". | Perbaikan 5 Des; belum diuji runtime |
| GPS-09 | Buff menyala di luar kampus dengan fix akurat: panel kampus dan Peta Kampus menampilkan jarak ke area terdekat (mis. "3,2 km ke Indralaya"), berubah saat pemain berpindah cukup jauh, dan berganti menjadi BUFF 2× AKTIF saat masuk area. Status awal muncul lebih cepat bila HP punya lokasi terakhir yang masih segar. Jarak tidak disimpan atau dikirim. | Build lulus 6 Des 2026; belum diuji runtime |
| SND-01 | Dengan Suara game aktif, terdengar bunyi pada ketukan celengan (nada naik saat combo), bonus combo, beli usaha, upgrade, engkol, detak, dan pembukaan kapsul gacha, dan tonggak saldo. | Build lulus 4 Des 2026; belum diuji runtime |
| SND-02 | Mematikan Suara game di Rekor membungkam semua efek; pilihan bertahan setelah aplikasi ditutup dan dibuka lagi. | Belum diuji runtime |
| MUS-01 | Musik latar berputar berulang saat game terbuka, berhenti saat aplikasi ke background atau ada telepon, dan lanjut saat kembali. | Build lulus 8 Des 2026; belum diuji runtime |
| MUS-02 | Slider Musik latar di Rekor langsung mengubah volume; 0% mematikan musik tanpa mengubah efek suara; pilihan bertahan setelah aplikasi dibuka lagi. | Belum diuji runtime |
| MUS-03 | PLAYLIST SPESIAL (bila ada lagu): putar, lagu berikutnya, pindah otomatis di akhir lagu, kembali ke musik game, dan tetap berlanjut setelah ganti tema. Pada 0%, PUTAR PLAYLIST menaikkan volume ke 40%. | Belum diuji runtime |
| SEC-01 | Dengan minimal 100 tarikan gacha, 7 ketukan berurutan pada tab Rekor membuka pencapaian rahasia dan LAGU RAHASIA di Pengaturan; tetap terbuka setelah aplikasi dibuka lagi. Di bawah 100 tarikan tidak ada reaksi. Pencapaian tetap menampilkan 15 butir. | Belum diuji runtime |
| SND-03 | Ketukan sangat cepat (±10/detik) tidak membuat bunyi menumpuk atau pecah, dan aplikasi tidak tersendat. | Belum diuji runtime |
| SND-04 | Keluar ke layar utama Android saat bunyi panjang (Legendaris) berjalan menghentikan bunyi; membuka aplikasi lagi tidak crash. Tombol volume mengubah volume media. | Belum diuji runtime |
| FLOW-01 | Rekor → DATA TERSIMPAN menampilkan saldo, unit usaha, dan jam simpan dari Room; selama layar terbuka dan ada pemasukan pasif, jam simpan dan saldo tersimpan berubah sendiri sekitar setiap 5 detik. | Build lulus 4 Des 2026; belum diuji runtime |
| FLOW-02 | Setelah membeli usaha lalu membuka Rekor, UNIT USAHA TERSIMPAN sama dengan USAHA DIMILIKI. | Belum diuji runtime |
| LANG-01 | Memilih ENGLISH di Rekor memuat ulang layar dalam bahasa Inggris dan tetap di tab Rekor; saldo, usaha, dan upgrade tidak berubah; tidak muncul toast pendapatan offline. | Build lulus 4 Des 2026; belum diuji runtime |
| LANG-02 | Dalam English, layar Main, Usaha, Rekor, Gacha, HUD, tab bar, toast, dan nama/deskripsi katalog berbahasa Inggris; singkatan nominal memakai K/M/B/T dengan titik desimal (mis. Rp2.3M). Tidak ada teks terpotong pada layar 320dp. | Belum diuji runtime |
| LANG-03 | Pilihan bahasa bertahan setelah aplikasi ditutup paksa dan dibuka lagi, pada Android 13+ dan pada Android 12 ke bawah. | Belum diuji runtime |
| LANG-04 | Pada Android 13+, aplikasi muncul di Pengaturan → Bahasa aplikasi dengan pilihan Indonesia/English; perangkat berbahasa Inggris tetap membuka game dalam bahasa Indonesia sampai pemain memilih English. | Belum diuji runtime |
| UI-01 | Main, Usaha, Statistik, dan Gacha berfungsi pada layar potret kecil/besar. | Sebagian: keempat layar tampil tanpa terpotong di emulator 1080×2400/420dpi (4 Des 2026, sebelum unit pixel 3dp); layar kecil belum diuji |
| UI-07 | HUD di atas menampilkan saldo dan pendapatan per detik di semua tab dan ikut bertambah setiap detik; badge 2× hanya muncul saat buff kampus aktif. | Belum diuji runtime |
| UI-08 | Tab bar pixel berpindah ke keempat layar; tuts emas bergeser ke tab terpilih, ikon tab terpilih melompat, dan ikon tab lain memudar. | Belum diuji runtime; sejak 5 Des diperiksa lewat NAV-01 sampai NAV-05 |
| UI-09 | Di Usaha, tab USAHA/UPGRADE berganti daftar; mengetuk baris yang terjangkau membeli item; baris redup tidak bereaksi; upgrade yang dimiliki hijau dan berada di bawah. | Belum diuji runtime |
| UI-02 | Saldo di HUD tampil ringkas (mis. Rp2,3Jt, Rp1,1M) tanpa terpotong; nilai penuh terlihat di Rekor; tidak ada simbol `$` di teks. | Build lulus 4 Des 2026; belum diuji runtime |
| UI-03 | Baris beli dan tombol taruh yang saldonya belum cukup tampak redup dan tidak bisa ditekan; upgrade yang dimiliki tetap hijau "DIMILIKI". | Belum diuji runtime |
| UI-04 | Mematikan Animasi game, atau mengaktifkan "Hapus animasi" di Android, menghentikan animasi ketukan, hadiah, pembelian, hasil gacha, dan pindah tab; ketukan cepat beruntun tetap tercatat. | Belum diuji runtime |
| UI-06 | Judul layar, saldo Main, ringkasan Shop, dan angka hadiah pop tampil dengan font pixel Silkscreen; tidak ada glyph kosong atau teks terpotong pada layar 320dp. | Build lulus 4 Des 2026; belum diperiksa visual |
| UI-05 | Tombol tarik gacha terang kembali begitu saldo cukup. | Belum diuji runtime |
| FX-01 | Ketukan celengan: celengan memantul, koin keluar dari celah dan memantul di tumpukan, angka hadiah muncul; COMBO dan petunjuk "BONUS 10× DI ×50" muncul mulai ketukan ke-3 dan hilang ±1 detik setelah berhenti. | Build lulus 4 Des 2026; belum diuji runtime |
| FX-02 | Ketukan sangat cepat (±10/detik selama 10 detik) tetap tercatat semua dan aplikasi tidak tersendat atau melambat. | Belum diuji runtime |
| FX-03 | Saldo HUD bergulir; menembus Rp1Jt/Rp10Jt/... untuk pertama kali dalam sesi memicu perayaan sekali; membuka aplikasi tidak memicu perayaan. | Belum diuji runtime |
| FX-04 | Shop: baris belum terjangkau menampilkan bilah tabungan; kilau muncul saat baris menjadi terjangkau; beli usaha memancarkan koin dan "+1"; upgrade memicu "UPGRADE!" dan konfeti dari baris yang benar. | Belum diuji runtime |
| FX-05 | Gacha: engkol, kapsul jatuh, detak, warna naik, lalu terbuka tanpa tersendat; Epik dan Legendaris lebih meriah; tarikan 10× berakhir dengan ringkasan; ketukan melewati; saldo HUD baru berubah setelah ditutup. | Belum diuji runtime |
| FX-06 | Langit Main: bintang berkelip, bintang jatuh sesekali, celengan bernapas dan berkedip; koin pemasukan jatuh saat ada usaha. | Belum diuji runtime |
| FX-07 | Dengan Animasi game mati atau "Hapus animasi" aktif: tidak ada partikel, getar layar, kilatan, gulungan berputar, atau langit bergerak; hasil gacha langsung tampil; getaran sentuh mengikuti pengaturan sistem. | Belum diuji runtime |
| VIS-01 | Ikon aplikasi di launcher (bulat dan kotak) menampilkan celengan pixel dan langit malam tanpa terpotong; Android 7 memakai bitmap yang sama. | Belum diperiksa di launcher |
| VIS-02 | Tombol (KETUK, gacha, bagikan, tab Toko, kampus) tampak sebagai tuts timbul; saat ditekan muka dan labelnya turun; tombol nonaktif abu-abu. | Belum diuji runtime |
| VIS-03 | HUD: saldo di layar gelap dengan koin yang berputar sesekali dan berputar cepat saat pemasukan besar; chip pendapatan hijau; badge 2X tidak membuat saldo terpotong di layar 320dp. | Terpotong di HP 360dp (laporan 7 Des 2026); teks yang mengecil otomatis lulus build 8 Des 2026, belum diuji runtime |
| VIS-09 | Di layar 360dp: saldo dan laju utuh dengan buff kampus aktif dan mati; panel kampus rapi (judul dan keterangan singkat) saat mati, di luar kampus, dan aktif. Dengan font sistem diperbesar, nominal mengecil dan tidak terpotong, termasuk di Gacha dan grid Pencapaian. | Lebar teks dihitung untuk 320–411dp pada font 1,0 dan 1,3; build lulus 8 Des 2026; belum diuji runtime |
| VIS-04 | Main: celengan baru utuh di atas tumpukan koin dan sejajar dengan cakrawala; sorotan berada di belakang celengan; awan bergeser; celengan tersenyum saat diketuk; meter combo terisi sampai bonus ke-50. | Belum diuji runtime |
| VIS-05 | Usaha: kartu terjangkau berwarna aksen dan turun saat ditekan; kartu belum terjangkau abu-abu dengan ikon pudar dan bilah tabungan; upgrade dimiliki hijau dengan centang; setiap kartu usaha menampilkan "×N" dalam kotak gelap yang terbaca utuh (×0 abu-abu, ≥1 emas), bertambah dan berdenyut setelah membeli; membeli beruntun sampai ×10/×100 tidak membuat angka terpotong; nama/harga tidak terpotong di layar 320dp. | Belum diuji runtime |
| VIS-06 | Gacha: mesin kapsul, kartu koleksi, siluet pet yang belum dimiliki, dan foto wujud manusia tampil tajam di GELAP dan TERANG. | Belum diuji runtime |
| VIS-07 | Rekor: pita bagian berwarna dengan ikon, baris berselang-seling, sakelar pixel Animasi game dapat diketuk dan dibaca TalkBack sebagai sakelar. | Belum diuji runtime |
| VIS-08 | Laju frame tetap mulus di layar Main saat langit beranimasi dan ketukan cepat (bandingkan dengan FX-02). | Belum diuji runtime |
| COMBO-01 | Ketukan ke-50 dan ke-100 beruntun (jeda ≤ 0,65 detik) menambah saldo sebesar hadiah ketukan + 10× hadiah ketukan, juga saat buff kampus 2× aktif; ketukan lain tidak; KLIK CELENGAN di Rekor hanya bertambah satu per ketukan; jeda lebih dari 0,65 detik mereset kombo. | Build lulus 4 Des 2026; belum diuji runtime |
| COMBO-02 | Dengan Animasi game mati atau "Hapus animasi" aktif, label COMBO tetap tampil dan bonus di ×50 tetap masuk ke saldo. | Belum diuji runtime |

## Navigasi, detail item, Bagikan Statistik, dan notifikasi

Ditambahkan 5 Des 2026 untuk Teori 4/Praktek 4, Teori 9/Praktek 10, dan Teori 11. Semuanya hanya terbukti terkompilasi (`assembleDebug` dan `lintDebug` lulus).

| ID | Skenario | Status |
|---|---|---|
| NAV-01 | Bilah bawah (BottomNavigationView) menampilkan empat tab dengan ikon sprite dan label pixel; tidak ada pil/indikator Material, ripple abu-abu, atau ikon berwarna seragam. Ikon dan label tab terpilih berada utuh di dalam tuts emas, tidak tertimpa tepi atau sisi tuts, dan jarak ikon–label rapat. Tidak ada celah atau padding ganda di atas bilah navigasi sistem (gesture dan tiga tombol). Ukuran font sistem terbesar tetap tidak memotong label. | Belum diperiksa visual; perbaikan 5 Des setelah label tertimpa tuts pada tangkapan layar pengguna |
| NAV-02 | Mengetuk tiap tab membuka layarnya; tuts emas bergeser ke tab itu, label tab terpilih emas, ikon tab lain redup, dan ikon terpilih melompat. Label tidak terpotong di layar 320dp, juga dalam English. | Belum diuji runtime |
| NAV-03 | Dengan Peta Kampus atau detail item terbuka, mengetuk tab yang sama menutup layar itu; mengetuk tab lain langsung membuka tab itu tanpa layar tertinggal saat menekan Back. | Belum diuji runtime |
| NAV-04 | Setelah rotasi atau ganti bahasa, tab yang sama tetap terpilih dan tuts emas berada di posisinya. | Belum diuji runtime |
| NAV-05 | TalkBack mengumumkan nama dan deskripsi tiap tab serta statusnya terpilih. | Belum diuji aksesibilitas |
| DETAIL-01 | Tekan lama kartu usaha atau upgrade, termasuk yang belum terjangkau, membuka DETAIL ITEM dengan ikon besar, nama, dan jenis; tekan lama tidak membeli item. Ketuk biasa tetap membeli. | Belum diuji runtime |
| DETAIL-02 | Detail usaha menampilkan jumlah dimiliki, pendapatan/unit, total pendapatan, bagian dari pendapatan otomatis (persen), dan harga berikutnya; nilainya ikut berubah setiap detik dan sama dengan kartu daftar. Detail upgrade menampilkan efek, harga, dan status. | Belum diuji runtime |
| DETAIL-03 | BELI di detail membeli item yang sama (harga berikutnya naik, saldo HUD turun); tombol redup saat saldo kurang dan aktif sendiri begitu cukup. Upgrade yang dimiliki menampilkan DIMILIKI. KEMBALI dan Back kembali ke daftar Usaha. | Belum diuji runtime |
| DETAIL-04 | Rotasi atau ganti bahasa saat detail terbuka tidak crash. Setelah dibuat ulang aplikasi kembali ke tab Usaha, karena tab dibuka ulang setelah load. | Belum diuji runtime |
| DETAIL-05 | Menekan BELI beruntun dengan cepat: ikon di kepala detail berdenyut tanpa terpotong tepi panel dan kembali ke ukuran normal setelah berhenti. Usaha dengan bagian pendapatan sangat kecil menampilkan "<0,1%", bukan "0%". | Belum diuji; perbaikan 5 Des setelah ikon terpotong pada tangkapan layar pengguna |
| SHARE-01 | Di Rekor, BAGIKAN STATISTIK membuka layar BAGIKAN STATISTIK (Activity kedua). Angka saldo, total, pendapatan/detik, ketukan, dan putaran di pratinjau sama dengan tabel Rekor saat tombol ditekan; nama terisi dari nama Rekor Online terakhir bila ada. | Belum diuji runtime |
| SHARE-02 | Mencabut centang mengubah pratinjau; mencabut semua centang mematikan BAGIKAN dan menampilkan pesan pilih minimal satu data. | Belum diuji runtime |
| SHARE-03 | Spinner Format angka: daftar terbuka terbaca di tema gelap; Ringkas mengubah nominal menjadi Rp…K/Jt/M di pratinjau, Lengkap kembali ke Rp1.234.567. | Belum diuji runtime |
| SHARE-04 | Nama 1–2 karakter atau dengan simbol tidak sah membuat BAGIKAN menampilkan pesan error pada kolom nama dan fokus pindah ke kolom itu; mengetik ulang menghapus error. Nama kosong diperbolehkan. Keyboard tidak menutupi kolom atau tombol. | Belum diuji runtime |
| SHARE-05 | BAGIKAN membuka chooser Android; teks yang diterima aplikasi tujuan hanya berisi statistik yang dicentang, nama opsional, dan catatan saldo virtual, tanpa email atau lokasi. Kembali ke game menampilkan Toast jumlah data. KEMBALI atau Back tidak menampilkan Toast. | Belum diuji runtime |
| SHARE-06 | Selama layar Bagikan terbuka beberapa menit, pemasukan dikejar saat kembali ke game; buff 2× kembali dipantau bila aktif. Rekor menampilkan pilihan bahasa sebagai dua RadioButton; memilih ENGLISH mengganti bahasa seperti LANG-01. | Belum diuji runtime |
| FCM-01 | Build tanpa `app/google-services.json`: sakelar Notifikasi pengumuman nonaktif dengan keterangan "belum disiapkan"; game dan fitur lain berjalan normal. | Build lulus 5 Des 2026; belum diuji runtime |
| FCM-02 | Dengan `google-services.json` asli: sakelar mati secara bawaan. Menyalakannya di Android 13+ memunculkan dialog izin notifikasi; menolak mengembalikan sakelar ke mati dengan Toast. Setelah izin diberikan, token tampil terpotong dan SALIN TOKEN menyalinnya. Status topik tampil "mendaftar…" lalu berubah menjadi "terdaftar"; membuka Rekor lagi tetap menampilkan "terdaftar". | Belum diuji di HP. Build dengan berkas asli lulus 5 Des 2026; status topik ditambahkan 5 Des |
| FCM-03 | Firebase console → Messaging ke topik `pengumuman` saat aplikasi di background: notifikasi tampil dengan ikon lonceng dan warna emas di channel "Pengumuman"; mengetuknya membuka game. | Sebagian 5 Des 2026: pengguna melaporkan pengiriman dari Firebase console berhasil ("dua-duanya"). Belum dirinci apakah itu pesan uji ke token dan pesan topik, atau background dan foreground; perangkat dan versi Android tidak dicatat |
| FCM-04 | Pesan yang sama saat aplikasi di foreground tampil sebagai notifikasi lewat `GameMessagingService`. Data kustom `tab` = `shop` (atau `rekor`/`gacha`/`judi`/`main`) membuka tab itu saat notifikasi diketuk, baik aplikasi berjalan maupun tertutup. | Sebagian 5 Des 2026: pengguna melaporkan pengiriman dari Firebase console berhasil ("dua-duanya"). Belum dirinci apakah itu pesan uji ke token dan pesan topik, atau background dan foreground; perangkat dan versi Android tidak dicatat |
| FCM-05 | "Send test message" ke token yang disalin sampai ke perangkat ini. | Sebagian 5 Des 2026: pengguna melaporkan pengiriman dari Firebase console berhasil ("dua-duanya"). Belum dirinci apakah itu pesan uji ke token dan pesan topik, atau background dan foreground; perangkat dan versi Android tidak dicatat |
| FCM-06 | Mematikan sakelar: pesan berikutnya ke topik tidak lagi tampil. Logcat tidak mencetak nilai token, dan token tidak muncul di permintaan Supabase. | Belum diuji di HP; build dengan berkas asli lulus 5 Des 2026 |
| FCM-07 | Pengumuman dari server: memanggil Edge Function `kirim-pengumuman` dengan isi job (`net.http_post` di SQL Editor) mendapat HTTP 200 dan `name` pesan. Di HP dengan sakelar aktif dan status "terdaftar", notifikasi "Piggy bank merindukanmu! T__T" tampil di background dan foreground; mengetuknya membuka tab Main. | Lulus 6 Des 2026 di Itel P55 5G (Android 13) dengan baterai aplikasi "Tanpa batasan"; semua lewat panggilan `net.http_post` manual dengan HTTP 200 dari FCM. Notifikasi tampil saat aplikasi terbuka (Tes 1), di latar belakang setelah Home (Tes 2), dan setelah diusap dari daftar terbaru (Tes 3). Tidak tampil setelah layar HP mati lama: pesan pertama pukul 00.19 WIB, dan Tes 4 pukul 00.42 WIB setelah layar dikunci ±12 menit. Tes 4 baru tampil ketika pengguna membuka aplikasi: pesan sudah sampai ke HP, tetapi aplikasi baru memprosesnya setelah berjalan. Tes 5 pukul 00.58 WIB, setelah baterai aplikasi diatur "Tanpa batasan" (auto-start tidak diubah) dan layar dikunci ±10 menit: notifikasi tampil tanpa membuka aplikasi. Jadi penyebabnya pembatasan baterai bawaan itel OS. Satu kali uji, ±10 menit. Ketuk notifikasi → tab Main belum dicatat |
| FCM-08 | Jadwal: pukul 12:00 WIB notifikasi yang sama tampil tanpa tindakan apa pun; `net._http_response` atau log fungsi mencatat status 200 sekitar 05:00 UTC. | Belum diuji; job `pengumuman-harian` `0 5 * * *` aktif sejak 6 Des 2026 |
| FCM-09 | Keamanan pengirim: panggilan ke `kirim-pengumuman` tanpa header `x-pengumuman-secret` yang benar (misalnya hanya dengan publishable key dari APK) ditolak 401 dan tidak mengirim apa pun. Kunci service account tidak ada di repo, APK, atau Vault. | Lulus 6 Des 2026 untuk panggilan tanpa secret (401, lewat `net.http_post`) |
| FCM-10 | Rekomendasi baterai di Rekor: dengan sakelar notifikasi aktif dan izin diberikan, di bawah status topik tampil langkah "Tanpa batasan" berwarna emas dan tombol BUKA INFO APLIKASI. Tombol membuka halaman Info aplikasi Tabungan Clicker. Setelah baterai diatur "Tanpa batasan" lalu kembali ke game, keterangan berubah hijau "Baterai: tanpa batasan" dan tombol hilang. Sakelar mati: keduanya tersembunyi. Teks sesuai bahasa. | Build lulus 6 Des 2026; belum diuji di HP. Di Itel P55 5G yang sudah "Tanpa batasan", keterangan seharusnya langsung hijau |

## Kejar Koin

| ID | Skenario | Status |
|---|---|---|
| RUSH-01 | Main tidak lagi punya tombol KEJAR KOIN. Mengetuk koin cyan Hujan Koin (lihat BONUS-05) membuka Kejar Koin dengan overlay MULAI (aturan, nilai koin, rekor). Back, KELUAR, atau berpindah tab kembali tanpa membuka layar itu lagi. | Build lulus 6 Des 2026 (cara buka diubah hari yang sama); belum diuji runtime |
| RUSH-02 | MULAI: hitung mundur 3, 2, 1, MULAI! tampil di tengah dengan bunyi, lalu WAKTU turun dari 30 dan koin tampil di posisi acak di bawah baris HUD ronde dan tidak keluar dari layar. | Belum diuji runtime |
| RUSH-03 | Mengetuk koin menambah KOIN 1, berbunyi, memunculkan "+Rp…", dan memindahkan koin. Saldo HUD naik 10× nilai ketukan per koin; jumlah ketukan di Rekor tidak bertambah. | Belum diuji runtime |
| RUSH-04 | Koin yang tidak diketuk pindah sendiri sekitar 1,5 detik kemudian. Koin mengecil setiap 5 koin, sampai batas yang masih mudah diketuk. | Belum diuji runtime |
| RUSH-05 | JEDA menghentikan waktu dan menyembunyikan koin; LANJUTKAN menjalankan hitung mundur lagi lalu melanjutkan dari sisa waktu yang sama; ULANGI memulai dari 30. Menekan Home saat bermain atau saat hitung mundur lalu kembali menampilkan overlay JEDA. | Belum diuji runtime |
| RUSH-06 | Saat waktu habis: overlay WAKTU HABIS! memudar masuk dan panelnya memantul; jumlah koin dan total "+Rp… masuk ke saldo" bergulir naik, lalu rekor. Skor di atas rekor menampilkan REKOR BARU! dengan sinar, konfeti, dan hujan koin. Rekor tetap setelah aplikasi ditutup dan dibuka lagi. MAIN LAGI memulai ronde baru. | Belum diuji runtime |
| RUSH-07 | Dengan animasi mati: koin tidak berputar atau memantul dan tanpa cincin lampu, langit dan latar diam, tidak ada percikan atau angka bergulir, overlay langsung tampil, dan "+Rp" tampil sesaat lalu hilang. Hitung mundur tetap tampil (tanpa skala). | Belum diuji runtime |
| RUSH-08 | Dengan ENGLISH, semua teks Kejar Koin berbahasa Inggris (COIN RUSH). TalkBack membaca koin Hujan Koin di Main, koin ronde, dan judul overlay saat tampil. | Belum diuji runtime |
| RUSH-09 | Tampilan ronde di GELAP dan TERANG: latar berganti di antara tiga gradasi (tidak sama dengan ronde sebelumnya); bintang berkelip, koin samar jatuh pelan, dan siluet kota di bawah tidak menutupi koin atau teks. HUD berbingkai dengan ikon koin; bilah waktu berkurang, oranye pada ≤10 detik dan merah pada ≤5 detik, saat WAKTU berdenyut dan berdetak tiap detik. | Build lulus 6 Des 2026; belum diuji runtime |
| RUSH-10 | Koin bercahaya dengan cincin 12 lampu yang padam dalam 1,5 detik (emas, oranye, merah) dan pindah saat lampu habis, disertai kepulan abu. Koin muncul memantul; mengetuknya memercikkan koin, bergetar ringan, dan nadanya naik bila beruntun. Tiap 5 koin muncul LEVEL 2 sampai LEVEL 5. Laju frame tetap lancar di HP. | Build lulus 6 Des 2026; belum diuji runtime |
| RUSH-11 | Overlay MULAI menampilkan koin emas berputar, "1 KOIN = Rp…" dengan "nilai ketukan ×10" yang sesuai nilai ketukan saat ini (termasuk buff kampus), aturan, dan rekor. | Build lulus 6 Des 2026; belum diuji runtime |

## Koin bonus dan buff

| ID | Skenario | Status |
|---|---|---|
| BONUS-01 | Di Main, koin muncul sendiri kira-kira setiap 4–5 detik di posisi acak, paling banyak dua sekaligus. Koin tidak menutupi badan celengan, pelat KETUK, panel kampus, atau chip buff, dan hilang sendiri sekitar 4 detik kemudian (berkedip di detik terakhir). | Build lulus 6 Des 2026; belum diuji runtime |
| BONUS-02 | Koin biasa berwarna perak dan semua koin bonus berbingkai gelap, sehingga jelas berbeda dari tumpukan koin emas celengan di GELAP dan TERANG. Mengetuk koin biasa menambah saldo 5× nilai ketukan dengan "+Rp…" dan bunyi. Jumlah ketukan di Rekor tidak bertambah. Ketukan cepat pada celengan tidak tercuri oleh koin. | Belum diuji runtime |
| BONUS-03 | Kira-kira satu dari lima koin adalah koin emas yang lebih besar dengan halo berdenyut. Mengetuknya menampilkan nama buff (LEMBUR!, GAJIAN!, atau REZEKI NOMPLOK!) beserta rinciannya. | Belum diuji runtime |
| BONUS-04 | LEMBUR: pelat KETUK menjadi oranye dan nilainya ×10 selama 15 detik, termasuk "+Rp" dan bonus combo. GAJIAN: laju HUD ×6 selama 30 detik. Chip di pojok kiri atas Main menampilkan buff aktif dengan meter yang mengosong. Setelah waktunya habis, chip hilang dan nilai kembali normal. REZEKI NOMPLOK langsung menambah saldo sebesar 150 detik pemasukan, atau minimal 50× nilai ketukan. | Belum diuji runtime |
| BONUS-05 | Setelah sekitar setengah menit bermain, sesekali muncul koin cyan Hujan Koin (biasanya dalam dua menit pertama). Mengetuknya membuka Kejar Koin (RUSH-01). Setelah itu tidak ada Hujan Koin lagi minimal dua menit. | Belum diuji runtime |
| BONUS-06 | Buff tidak memengaruhi gacha, nilai koin Kejar Koin, harga atau pendapatan di Shop, angka Statistik, maupun pencapaian buff kampus. Meninggalkan aplikasi (Home) menghapus buff; pemasukan saat ditinggal dan pemasukan offline tidak dikali buff. | Belum diuji runtime |
| BONUS-07 | Dengan animasi mati, koin tetap muncul dan dapat diketuk, tetapi diam (tidak berputar, memantul, atau berkedip). Koin emas menampilkan Toast nama buff sebagai pengganti efek. | Belum diuji runtime |
| BONUS-08 | TalkBack membaca jenis koin (bonus, emas, Hujan Koin), membacakan buff yang didapat lewat Toast, dan membaca chip buff beserta sisa detiknya. Dengan ENGLISH, nama dan rincian buff berbahasa Inggris (OVERTIME, PAYDAY, WINDFALL, COIN SHOWER). | Belum diuji runtime |

## Gaya komponen dan transisi

| ID | Skenario | Status |
|---|---|---|
| STYLE-01 | Dialog akun (masuk, daftar, lupa password, password baru), info cek email, tautan gagal, dan konfirmasi hapus tampil sebagai panel pixel bertepi emas dengan judul Silkscreen dan tombol teks pixel. Dialog muncul dengan animasi pop, kecuali bila animasi mati. Tombol dialog tetap bekerja seperti sebelumnya. | Build lulus 6 Des 2026; belum diuji runtime |
| STYLE-02 | Kolom isian (email, password, ulangi password, nama Rekor Online, nama Bagikan Statistik, cari Pencapaian) berbingkai pixel cekung yang menjadi emas saat diketuk. Validasi `error` pada nama Bagikan Statistik tetap tampil. | Belum diuji runtime |
| STYLE-03 | CheckBox (Bagikan Statistik, Ingat saya) dan RadioButton (BAHASA, TEMA) memakai kotak dan lingkaran pixel emas, dengan centang/titik yang jelas, di GELAP dan TERANG. Mengetuk tetap mencentang dan memilih seperti sebelumnya. | Belum diuji runtime |
| STYLE-04 | Spinner format angka di Bagikan Statistik berbingkai pixel dengan panah pixel, dan daftar pilihannya berpanel pixel. Saat papan Rekor Online memuat, ProgressBar menampilkan koin berputar (diam bila animasi mati). Papan kosong menampilkan mahkota. | Belum diuji runtime |
| STYLE-05 | Peta Kampus, detail item Shop, Pencapaian, dan Kejar Koin naik masuk lalu turun saat Back; Bagikan Statistik membuka dan menutup dengan gerak yang sama. Angka Rekor berkedip lalu berhenti saat layar dibuka. Baris Pencapaian naik bergiliran dan lencana terbuka melompat sekali. | Belum diuji runtime |
| STYLE-06 | Dengan sakelar Animasi mati atau "Hapus animasi" Android, semua gerak di STYLE-01 sampai STYLE-05 tidak tampil, dan layar langsung menampilkan isi akhirnya. | Belum diuji runtime |
| STYLE-07 | Tombol yang kini diberi gaya oleh style XML tampil sama seperti sebelumnya di GELAP dan TERANG: KEMBALI Peta Kampus (tuts gelap bertepi dan berlabel cyan), KEMBALI (datar) dan BAGIKAN (tuts cyan) di Bagikan Statistik, JEDA Kejar Koin (datar), MULAI/LANJUTKAN/MAIN LAGI (tuts oranye), ULANG (datar berlabel emas), KELUAR (datar), dan plat KETUK di Main (tuts emas, oranye saat LEMBUR lalu emas lagi). | Build lulus 6 Des 2026; belum diuji runtime |
| STYLE-08 | Dialog akun (ConstraintLayout): MASUK menampilkan email, password + mata, dan Ingat saya. DAFTAR menampilkan catatan, email, password + mata, dan ulangi password. LUPA PASSWORD hanya catatan dan email. Password baru menampilkan catatan, password + mata, dan ulangi password. Tidak ada celah kosong dari kolom tersembunyi, tombol mata sejajar tengah kolom password, dan pesan gagal muncul di bawah kolom terakhir, juga di layar 320dp dan saat keyboard terbuka. | Build lulus 6 Des 2026; belum diuji runtime |

## Pencapaian

| ID | Skenario | Status |
|---|---|---|
| ACH-01 | Rekor menampilkan bagian PENCAPAIAN dengan "terbuka/15". BUKA PENCAPAIAN membuka layar Pencapaian; Back, tombol panah di bilah atas, atau berpindah tab kembali tanpa membuka layar itu lagi. | Build lulus 6 Des 2026; belum diuji runtime |
| ACH-02 | Save lama: pencapaian yang sudah dicapai (mis. usaha pertama, total Rp1 juta) langsung terbuka tanpa efek beruntun, dengan satu Toast berisi jumlahnya. Membuka aplikasi lagi tidak menampilkan Toast itu lagi. | Belum diuji runtime |
| ACH-03 | Butir baru (mis. ketukan ke-100, membeli upgrade pertama) memunculkan Toast "Pencapaian terbuka: …", suara, dan efek PENCAPAIAN!. Dengan animasi mati, Toast dan suara tetap ada tanpa efek. | Belum diuji runtime |
| ACH-04 | Pet Legendaris pertama: perayaan pencapaian baru muncul setelah animasi gacha ditutup. Legendaris berikutnya tidak merayakan lagi. | Belum diuji runtime |
| ACH-05 | Daftar: butir terbuka emas dengan waktu terbuka; butir terkunci redup dengan gembok, progres "x / y", dan meter yang bergerak saat bermain. Butir yang terbuka saat layar dibuka berubah sendiri (Flow). | Belum diuji runtime |
| ACH-06 | Cari: mengetik sebagian judul (huruf besar/kecil bebas) menyaring daftar sambil mengetik; teks tanpa hasil menampilkan pesan tidak cocok; mengosongkan kolom menampilkan semua. Tanda `%` atau `_` dicari sebagai huruf biasa. | Belum diuji runtime |
| ACH-07 | Status tetap setelah aplikasi ditutup dan dibuka lagi. Dengan ENGLISH, judul, deskripsi, Toast, dan pencarian memakai teks Inggris. Pencapaian tidak mengubah saldo atau ekonomi. | Belum diuji runtime |
| ACH-08 | GRID menampilkan lencana dalam 3 kolom (tanggal pendek untuk yang terbuka, progres ringkas dan meter untuk yang terkunci); DAFTAR kembali ke baris lengkap. Ikon pilihan aktif bermuka oranye. Pilihan tetap setelah layar ditutup atau aplikasi dibuka ulang, dan pencarian tetap bekerja di kedua bentuk. | Build lulus 6 Des 2026; belum diuji runtime |
| ACH-09 | Bilah atas Pencapaian: tombol panah (ImageButton) di kiri judul menutup layar. DAFTAR dan GRID berupa ikon daftar dan grid; yang aktif bermuka oranye dengan ikon terang, yang lain datar dengan ikon abu, dan tepinya emas saat ditekan. Tekan lama menampilkan tooltip. TalkBack membaca "Tampilkan sebagai daftar" atau "Tampilkan sebagai grid lencana" beserta status dipilih. Ikon tajam, tidak kabur, di GELAP dan TERANG. | Build lulus 6 Des 2026; belum diuji runtime |

## Tema

| ID | Skenario | Status |
|---|---|---|
| THEME-01 | Pemasangan baru atau save lama dibuka dalam GELAP, sama seperti sebelum fitur tema. Rekor → PENGATURAN menampilkan TEMA dengan GELAP terpilih. | Build lulus 6 Des 2026; belum diuji runtime |
| THEME-02 | Memilih TERANG langsung memuat ulang layar dengan warna siang dan kembali ke Rekor; progres tidak berubah. Pilihan tetap setelah aplikasi ditutup dan dibuka lagi. | Belum diuji runtime |
| THEME-03 | SISTEM: aplikasi gelap saat tema HP gelap dan terang saat tema HP terang, termasuk saat tema HP diganti ketika aplikasi terbuka. | Belum diuji runtime |
| THEME-04 | Di TERANG, keempat tab, Peta Kampus, Kejar Koin, Pencapaian (daftar dan grid), detail item, Bagikan Statistik, dan dialog akun terbaca: teks, label tuts, HUD, tab bar, sakelar, meter, kartu Shop, dan teks pop efek. | Kontras dihitung dari nilai warna (6 Des 2026); belum dilihat di HP |
| THEME-05 | Panggung Main di TERANG menampilkan langit siang, matahari, awan putih, dan gedung tanpa bintang; koin bonus, chip buff, combo, dan panel kampus di atasnya terbaca. | Belum diuji runtime |
| THEME-06 | Kabinet dan mesin gacha serta celengan tampil sama di GELAP dan TERANG. Ikon status bar dan navigation bar gelap di TERANG dan terang di GELAP. | Belum diuji runtime |
| THEME-07 | Kombinasi bahasa dan tema (Indonesia/English × Gelap/Terang) dapat dipilih bebas; mengganti satu pilihan tidak mengubah yang lain. | Belum diuji runtime |

## Peta Kampus

Prasyarat untuk MAP-02 sampai MAP-06: `MAPS_API_KEY` sudah diisi sesuai README Android, dan perangkat/emulator memiliki Google Play services.

| ID | Skenario | Status |
|---|---|---|
| MAP-01 | Tanpa `MAPS_API_KEY`: tombol pin membuka layar PETA KAMPUS berisi "Peta belum aktif", tombol kampus nonaktif, dan game, buff, serta tab lain berjalan normal. | Belum diuji runtime |
| MAP-02 | Dengan kunci valid: peta tampil (tidak abu-abu) dengan dua kotak emas dan marker Indralaya serta Bukit Besar, dan kamera awal memperlihatkan keduanya. Tombol INDRALAYA/BUKIT BESAR memindahkan kamera dan membuka info marker. | Belum diuji; kunci belum ada |
| MAP-03 | Back perangkat dan KEMBALI kembali ke layar Main. Menekan tab lain saat peta terbuka menutup peta, dan Back dari tab itu tidak membuka peta lagi. Saldo terus bertambah selama peta terbuka. Rotasi atau ganti bahasa saat peta terbuka tidak membuat crash. | Belum diuji runtime |
| MAP-04 | Titik biru posisi hanya tampil saat buff 2× dinyalakan dan izin lokasi ada; saat buff mati, muncul petunjuk AKTIFKAN 2× dan peta tidak meminta izin. | Belum diuji runtime |
| MAP-05 | Di area kampus dengan buff aktif, kotak dan marker kampus itu menjadi hijau, snippet menjadi "Buff 2× aktif di sini", dan status menampilkan BUFF 2× AKTIF. Keluar area mengembalikan warna emas. | Belum diuji pada lokasi fisik |
| MAP-06 | English dan layar 320dp: teks PETA KAMPUS/CAMPUS MAP, tombol, dan petunjuk tidak terpotong, dan peta tetap mendapat ruang. Tombol pin 48dp di panel kampus tidak membuat teks status terlalu sempit. | Belum diuji runtime |

## Rekor Online

Prasyarat: proyek Supabase sudah disiapkan sesuai [penyiapan Rekor Online](android-online-leaderboard.md), `local.properties` sudah diisi, dan tersedia dua akun email uji (A dan B).

| ID | Skenario | Status |
|---|---|---|
| ONLINE-01 | Tanpa konfigurasi Supabase, REKOR ONLINE menampilkan "belum aktif" dan semua fitur lain berjalan. | Belum diuji runtime |
| ONLINE-02 | Mode pesawat: game, klik, usaha, gacha, dan save Room berfungsi; papan menampilkan pesan gagal dan COBA LAGI; COBA LAGI berhasil setelah internet kembali. | Belum diuji |
| ONLINE-03 | Tanpa login, papan memuat maksimal 100 baris urut skor tertinggi; tampil 10 baris dan LIHAT SEMUA; hanya nama tampilan dan skor yang terlihat (tanpa email). | Belum diuji |
| ONLINE-04 | DAFTAR akun A mengirim email konfirmasi; membuka tautan di ponsel yang sama membuka game di tab Rekor dan langsung masuk. | Sebagian 5 Des 2026: log server mencatat email konfirmasi terkirim dan penukaran kode PKCE berhasil; tangkapan layar pengguna menunjukkan tab Rekor dalam keadaan masuk. Belum dicatat pengguna sebagai lulus |
| ONLINE-05 | Sebelum email dikonfirmasi, MASUK ditolak dengan pesan "Email belum dikonfirmasi". | Belum diuji |
| ONLINE-06 | KIRIM REKOR dengan nama valid menambah baris bertanda (KAMU). Mengirim lagi memperbarui baris yang sama, tanpa duplikat. Nama tidak valid ditolak sebelum dikirim. | Sebagian 5 Des 2026: log server mencatat insert 201 lalu dua update 200, dan tabel berisi satu baris untuk akun itu. Tanda (KAMU) dan penolakan nama tidak valid belum dicatat |
| ONLINE-07 | Menutup paksa lalu membuka aplikasi memulihkan sesi tanpa login ulang. KELUAR mengembalikan tampilan MASUK/DAFTAR, juga tanpa internet. | Belum diuji |
| ONLINE-08 | LUPA PASSWORD mengirim tautan; membuka tautan di ponsel yang sama menampilkan dialog password baru; password baru dapat dipakai masuk. | Sebagian 5 Des 2026: tautan pertama tidak memunculkan form (penukaran kode tidak sampai ke server); tautan kedua memunculkan form dan password tersimpan (`PUT /user` 200 di log server). Masuk dengan password baru belum dicatat. Perbaikan koneksi belum diuji ulang |
| ONLINE-09 | HAPUS REKOR SAYA (setelah konfirmasi) menghapus baris akun dari papan; progres game tidak berubah. | Belum diuji |
| ONLINE-10 | RLS: tanpa login, POST ditolak; dengan token akun B, menulis baris akun A ditolak (403) dan menghapusnya tidak menghapus apa pun. | Sebagian 4 Des 2026: di SQL sebagai peran anon, baca berhasil dan insert ditolak (42501). Lewat REST/curl dan uji antar-akun belum dilakukan |
| ONLINE-11 | Tautan kedaluwarsa atau dibuka di perangkat lain menampilkan pesan yang menyarankan masuk dengan password; aplikasi tidak crash dan hanya satu instance game yang terbuka. | Belum diuji |
| ONLINE-12 | Bahasa English: semua teks Rekor Online dan dialog akun berbahasa Inggris dan tidak terpotong di layar 320dp. | Belum diuji runtime |
| ONLINE-13 | Kembali ke game lewat tautan konfirmasi setelah beberapa menit di aplikasi email: papan dan baris sendiri termuat tanpa pesan koneksi. Bila baris sendiri gagal, COBA LAGI yang berhasil menghilangkan baris merah "Gagal dimuat". | Belum diuji: perbaikan 5 Des 2026 setelah keduanya gagal pada percobaan pertama pengguna |
| ONLINE-14 | Setelah aplikasi diam beberapa menit: dialog MASUK, DAFTAR, atau LUPA PASSWORD tidak pernah terus "Menghubungi server…". Bila gagal, dialog menampilkan alasan dalam 30 detik dan tombolnya menjadi COBA LAGI. Tautan email menampilkan "Memproses tautan…" lalu hasilnya; tautan yang gagal menampilkan dialog berisi langkah berikutnya. | Belum diuji: perbaikan 5 Des 2026 setelah dialog macet dan tautan reset pertama gagal pada percobaan pengguna |
| ONLINE-15 | Papan RecyclerView: tampil 10 baris; LIHAT SEMUA memperlihatkan sampai 100 baris dan halaman Rekor tetap bisa digulir sampai bawah; RINGKAS kembali ke 10. Garis selang-seling rapi, dan hanya baris sendiri yang bertanda (KAMU) berwarna cyan, juga setelah LIHAT SEMUA/RINGKAS, KIRIM REKOR, dan KELUAR. ProgressBar emas hanya tampil selama papan dimuat. | Belum diuji runtime |
| SESSION-01 | MASUK dengan **Ingat saya** tercentang (bawaan), tutup aplikasi dari daftar terbaru, lalu buka lagi: masih masuk dan kartu PROFIL tampil. | Build lulus 6 Des 2026; belum diuji runtime |
| SESSION-02 | MASUK dengan Ingat saya **tidak** dicentang: selama aplikasi terbuka tetap masuk. Setelah aplikasi ditutup dari daftar terbaru lalu dibuka lagi, Rekor Online kembali menampilkan MASUK/DAFTAR tanpa sempat mengizinkan KIRIM REKOR. | Belum diuji runtime |
| SESSION-03 | Kartu PROFIL menampilkan sapaan sesuai jam HP (pagi/siang/sore/malam), NAMA (nama terkirim, atau bagian depan email bila belum pernah mengirim), EMAIL akun sendiri, MASUK TERAKHIR (tanggal dan jam lokal), dan INGAT SAYA YA/TIDAK. Akun yang sudah masuk sebelum pembaruan ini tetap menampilkan waktu (dari server). | Belum diuji runtime |
| SESSION-04 | KELUAR menghapus sesi: tampilan kembali ke MASUK/DAFTAR, membuka ulang aplikasi tidak memulihkan akun, dan centang Ingat saya kembali ke bawaan. | Belum diuji runtime |
| SESSION-05 | Tombol mata di dialog MASUK/DAFTAR/password baru menampilkan lalu menyembunyikan isi kedua kolom password; ikon dan label TalkBack ("Tampilkan/Sembunyikan password") ikut berganti. Ingat saya hanya muncul di MASUK. | Belum diuji runtime |
| SESSION-06 | Setelah login tanpa Ingat saya, tutup aplikasi lalu buka tautan email (konfirmasi atau reset): akun masuk lewat tautan dan tidak ikut terhapus oleh pemeriksaan saat start. | Belum diuji runtime |
| ONLINE-16 | Build debug: Logcat dengan filter `OkHttp` menampilkan `--> GET .../rest/v1/leaderboard_entries` lalu `<-- 200`, dan header `apikey`/`Authorization` tampil sebagai `██`. Build rilis tidak mencetak baris OkHttp. | Belum diuji |
| ONLINE-17 | ViewModel papan: buka Rekor sampai papan termuat, buka LIHAT SEMUA, lalu dalam 30 detik putar HP, ganti BAHASA, atau ganti TEMA. Papan langsung tampil lagi tanpa ProgressBar atau teks memuat, dan LIHAT SEMUA tetap terbuka. Pindah tab lalu kembali dalam 30 detik juga tidak memuat ulang; setelah lebih dari 30 detik papan dimuat ulang. Meninggalkan Rekor saat papan sedang dimuat lalu kembali menampilkan papan terisi (atau masih memuat), tanpa pesan gagal. Setelah KIRIM REKOR atau HAPUS, papan dimuat ulang dan menunjukkan perubahan. | Build lulus 6 Des 2026; belum diuji runtime |

## Bukti

Uji loop inti lama pernah dilaporkan lulus oleh pengguna, tetapi perangkat, versi Android, dan langkahnya tidak tercatat. Jangan gunakan laporan tersebut sebagai bukti bagi katalog atau upgrade yang baru.
