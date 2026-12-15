# Tabungan Pintar Android

Game incremental native Kotlin dengan Android Views/XML untuk UAS Pemrograman Bergerak. APK memakai Rupiah virtual, gacha pet, dan progres lokal di Room. Tersedia efek suara 8-bit (SoundPool) dan bahasa Indonesia/English. Proyek Android berada di folder ini dan terpisah dari game browser di root repo; APK tidak memakai WebView. Sejak 5 Desember 2026, nama yang tampil di launcher, teks yang dibagikan, dan deskripsi kanal notifikasi adalah **Tabungan Clicker**, agar berbeda dari game browser. Nama paket tetap `com.example.tabunganpintar`. Fitur online hanya dua dan keduanya opsional: **Rekor Online** (Supabase) dan **notifikasi pengumuman** (Firebase Cloud Messaging). Permainan dan save tetap berjalan tanpa internet.

## Cara cepat mencoba (untuk dosen/penguji)

**Pilihan 1: pasang APK (fitur paling lengkap).** Unduh `TabunganClicker.apk` dari halaman [Releases](https://github.com/Keuhuhu/TabunganClicker/releases), pasang di HP Android 7.0 ke atas (izinkan pemasangan dari sumber tidak dikenal), lalu main. APK itu dibuild tim dengan konfigurasi online dan musik, jadi Rekor Online, Peta Kampus, notifikasi pengumuman, dan musik latar ikut aktif.

Di emulator Android Studio:

1. Buka Device Manager, lalu buat atau jalankan emulator dengan image **Google Play** (ber-ikon Play Store). Lokasi, peta, dan notifikasi membutuhkan Google Play services.
2. Seret `TabunganClicker.apk` ke jendela emulator. Aplikasi terpasang tanpa build. Bila emulator sudah berisi versi hasil Run dari kode, uninstall dulu, karena tanda tangan yang berbeda membuat pemasangan ditolak.
3. Untuk mencoba buff GPS kampus, buka Extended Controls (⋯) → Location, isi koordinat, lalu tekan **Set Location**:
   - Indralaya: `-3.2257, 104.6503`
   - Bukit Besar: `-2.98542, 104.73236`

   Setelah itu tekan tombol buff kampus di layar Main dan izinkan lokasi. Pemasukan menjadi 2×, dan Peta Kampus menandai area yang aktif.
4. Emulator memakai internet laptop untuk Rekor Online, tile peta, dan notifikasi.

Kode dibaca dan dibuild dari clone (Pilihan 2), sedangkan fitur lengkap dicoba dari APK. Keduanya bisa memakai emulator yang sama.

**Pilihan 2: build sendiri di Android Studio.**

1. Clone repo: `git clone https://github.com/Keuhuhu/TabunganClicker.git`
2. Di Android Studio, pilih File → Open, lalu buka folder `TabunganClicker` hasil clone (folder yang berisi `settings.gradle.kts`). Tidak ada subfolder `android/` di repo ini.
3. Tunggu Gradle Sync selesai. Sync pertama perlu internet untuk mengunduh Gradle dan dependensi. Bila diminta, pasang SDK Platform Android API 37. Android Studio membuat `local.properties` (lokasi SDK) sendiri.
4. Pilih emulator atau HP, lalu tekan Run.

Syarat: Android Studio versi baru yang mendukung Android Gradle Plugin 9.5.3 dan Gradle 9.6 (proyek dikembangkan dengan Android Studio 2026.2.2). Versi lama akan menolak proyek dengan pesan versi AGP tidak didukung; perbarui lewat Help → Check for Updates. JDK bawaan Android Studio sudah cukup. Untuk lokasi dan peta, pakai emulator dengan image **Google Play** atau **Google APIs**. Lokasi emulator bisa diatur di Extended Controls → Location.

Build sendiri tidak perlu kunci apa pun dan sudah memuat seluruh game: ketuk celengan dan COMBO, Usaha, Gacha Pet, koin bonus dan Kejar Koin, Pencapaian, Rekor dan Bagikan Statistik, save Room, buff GPS kampus, efek suara, bahasa, serta tema. Empat bagian memakai konfigurasi milik tim yang sengaja tidak disimpan di Git, sehingga pada build sendiri hanya menampilkan pesan "belum aktif":

| Bagian | Tanpa konfigurasi | Yang dibutuhkan |
|---|---|---|
| Rekor Online | "Rekor online belum aktif di build ini" | `SUPABASE_URL` dan `SUPABASE_PUBLISHABLE_KEY` di `local.properties` |
| Peta Kampus | "Peta belum aktif" (buff kampus tetap berjalan) | `MAPS_API_KEY` di `local.properties`, terdaftar untuk SHA-1 perangkat build |
| Notifikasi pengumuman | Sakelar menampilkan "Belum disiapkan" | `app/google-services.json` dari Firebase |
| Musik latar | Game berjalan tanpa musik | Berkas lagu di `app/src/main/assets/music/` (tidak dibagikan karena izin lagu) |

Penyiapan lengkap tiap bagian ada di [Mulai](#mulai). Untuk mencoba semuanya tanpa menyiapkan kunci, pakai Pilihan 1.

## Tampilan

Tampilan bawaan bergaya "arcade malam" pixel retro (versi siang tersedia lewat pilihan TEMA): warna datar (navy, slate, emas, cyan, hijau) yang disambung dengan dithering papan catur, bukan gradien halus. Panel memakai bingkai pixel dengan sudut bertangga dua langkah dan bevel (tepi terang di kiri-atas, gelap di kanan-bawah). Tombol adalah "tuts arcade" dengan sisi tebal yang benar-benar turun saat ditekan; label ikut turun. Teks pixel punya bayangan keras setebal satu pixel font. Satu unit pixel = 3dp; semua garis, langkah sudut, sisi tuts, dan bayangan memakai unit ini.

- **HUD uang** di atas setiap layar: saldo dalam layar tersembunyi (inset) dengan koin pixel yang berputar, chip hijau pendapatan per detik, dan badge 2X saat buff kampus aktif, di atas rel emas berpaku.
- **Tab bar** di bawah adalah `BottomNavigationView` dengan menu `res/menu/bottom_nav_menu.xml` berisi Main, Usaha, Rekor, dan Gacha. Gayanya disesuaikan dengan arcade: ikon sprite berwarna (celengan, toko, piala, kapsul), label font pixel, dan tuts emas yang bergeser ke tab terpilih, sementara ikon tab lain memudar.
- **Main**: celengan pixel baru (30×21) berdiri di atas tumpukan koin di panggung malam: langit berpita dengan dithering, bulan berkawah dengan halo, awan yang melayang, dua lapis siluet kota, lampu antena, lantai ubin, dan sorotan di belakang celengan. Celengan bernapas, berkedip, dan tersenyum saat diketuk; koin di atas celahnya berputar. Pelat "KETUK" adalah tuts emas yang sesekali berkilau. Meter combo menunjukkan jarak ke bonus berikutnya. Panel buff kampus punya ikon pin.
- **Usaha**: tab USAHA/UPGRADE berupa tuts emas dan segmen datar. Setiap kartu adalah tombol beli berwarna aksen item yang ikut turun saat ditekan, berisi ikon dalam slot bercahaya, harga dengan koin, jumlah unit usaha yang dimiliki "×N" dalam kotak gelap (tampil juga saat ×0), dan panah beli. Kartu yang belum terjangkau berwarna abu-abu dengan ikon pudar dan bilah tabungan bersegmen. Upgrade yang dimiliki berwarna hijau dengan lencana centang dan pindah ke bawah. Baris masuk bergiliran saat tab diganti. Tekan lama sebuah kartu, termasuk yang belum terjangkau, untuk membuka **detail item**: jumlah dimiliki, pendapatan per unit dan total, bagian dari pendapatan otomatis, harga berikutnya, serta tombol BELI dan KEMBALI.
- **Gacha**: mesin kapsul dengan kubah kaca, engkol emas, dan lampu berjalan; tombol tarik 1× dan 10×; peluang dan sisa tarikan menuju Legendaris yang pasti; lalu koleksi lima pet dengan foto wujud manusianya. Pet pendamping berdiri di samping celengan di Main.
- **Rekor**: tabel bergaya high score dengan pita judul berwarna dan ikon per bagian, baris berselang-seling, titik penuntun, dan nilai Rupiah penuh. Bagian DATA TERSIMPAN membaca saldo, jumlah unit usaha, dan waktu simpan langsung dari Room lewat Flow, sehingga ikut berubah setiap kali game menyimpan. Bagian REKOR ONLINE (pita merah muda bermahkota) menampilkan papan peringkat online serta tombol akun. Pengaturan berisi sakelar pixel Animasi game, Suara game, dan Notifikasi pengumuman, serta pilihan bahasa INDONESIA/ENGLISH berupa RadioButton. Tombol bagikan (tuts cyan) membuka layar **Bagikan Statistik**.
- **Koin bonus** di Main: koin muncul sendiri setiap 4–5 detik.
  - Koin biasa membayar 5× nilai ketukan.
  - Koin emas memberi buff LEMBUR (ketukan ×10, 15 detik), GAJIAN (pemasukan otomatis ×6, 30 detik), atau REZEKI NOMPLOK (150 detik pemasukan, minimal 50× ketukan).
  - Koin langka Hujan Koin membuka Kejar Koin.

  Buff tidak berlaku untuk gacha atau pemasukan offline.
- **Kejar Koin** (dari koin Hujan Koin di Main): mini-game 30 detik. Koin muncul di posisi acak; ketuk sebanyak mungkin sebelum pindah sendiri (1,5 detik). Koin mengecil setiap 5 koin (LEVEL naik), dan tiap koin langsung menambah saldo sebesar 10× nilai ketukan. Ronde dibuka dengan hitung mundur 3-2-1, latarnya berganti acak tiap ronde, dan cincin lampu di sekitar koin menunjukkan kapan koin akan pindah. Ada tombol JEDA (permainan juga berhenti saat aplikasi ditinggal), layar WAKTU HABIS! dengan angka yang bergulir dan perayaan rekor, serta MAIN LAGI.
- **Pencapaian** (dari Rekor → BUKA PENCAPAIAN): 15 tonggak, misalnya 100 ketukan, usaha pertama, total Rp1 miliar, pet Legendaris, atau buff kampus. Pencapaian terbuka otomatis saat tercapai, dengan Toast, suara, dan efek; progres save lama terbuka diam-diam. Layar menampilkan yang sudah terbuka beserta waktunya dan progres yang belum, dibaca dari Room lewat Flow, dengan kolom cari judul (`LIKE`) dan dua tombol ikon (ImageButton) DAFTAR/GRID di bilah atas untuk melihatnya sebagai daftar atau grid lencana 3 kolom. Pencapaian hanya kenang-kenangan: tanpa hadiah, tidak mengubah permainan, dan tidak dikirim ke server.
- **Ikon aplikasi**: celengan pixel di atas tumpukan koin dengan langit malam (adaptive icon vektor, plus bitmap untuk Android 7).

Judul, angka besar, tombol, dan tab memakai font pixel Silkscreen Bold yang dibundel di `res/font/`; nama item, deskripsi, dan statistik memakai monospace biasa minimal 11sp agar tetap terbaca. Tombol minimal 48dp dan bingkainya terlihat tertekan saat disentuh.

Nominal besar disingkat dengan format Indonesia: K (ribu), Jt (juta), M (miliar), T (triliun), dengan koma desimal, misalnya Rp945K, Rp2,3Jt, atau Rp1,1M. Dalam bahasa English singkatannya K, M (million), B (billion), T (trillion) dengan titik desimal, misalnya Rp2.3M; nilai penuh tetap memakai format Rupiah Rp1.234.567. Nilai penuh tetap ditampilkan di layar Rekor dan pada deskripsi pembaca layar. Perhitungan tetap memakai nilai Rupiah penuh.

Efek visual digambar di satu lapisan Canvas di atas aplikasi (`FxLayer`), tanpa pustaka tambahan:
- **Main:** celengan memantul dan tersenyum saat diketuk, koin sprite berputar berhamburan dari celah, angka hadiah muncul dengan garis tepi gelap, dan penghitung COMBO serta meternya naik selama ketukan beruntun. Celengan bernapas dan berkedip; langit punya bintang berkelip, bintang empat sudut, awan yang bergeser, lampu antena, dan bintang jatuh; koin jatuh ke tumpukan sesuai pemasukan.
- **HUD:** saldo bergulir ke nilai baru dan koin HUD berputar cepat saat pemasukan besar; perayaan dengan sinar matahari berputar muncul saat saldo pertama kali menembus Rp1Jt, Rp10Jt, dan seterusnya dalam satu sesi.
- **Usaha:** kilau melintas saat kartu menjadi terjangkau dan setelah membeli; pembelian memancarkan koin; upgrade memicu sinar dan konfeti.
- **Gacha:** engkol diputar dan kapsul di kubah bergejolak, lalu kapsul jatuh ke layar penuh, berdetak, dan warnanya dapat naik dari Biasa sampai Legendaris sebelum pecah. Epik menahan napas lebih dulu dan Legendaris menggelapkan layar, lalu sinar pelangi, konfeti, dan hujan koin. Tarikan 10× menjatuhkan sepuluh kapsul, dan salinan ke-3 mengubah pet menjadi wujud manusia. Ketuk untuk melewati.

Selain bonus COMBO, efek tidak mengubah hadiah atau aturan. Efek berhenti jika sakelar Animasi game dimatikan atau opsi "Hapus animasi" di pengaturan Android aktif. Getaran singkat memakai umpan balik sentuh sistem dan mengikuti pengaturan getar perangkat.

Setiap usaha dan upgrade memiliki ikon pixel art 12×12 multi-warna yang unik, digambar langsung di Android Canvas dengan bayangan keras. Bagian utama ikon mengikuti warna aksen kartu. Ikon tidak memakai aset eksternal; nama, efek, harga, dan jumlah tetap ditampilkan sebagai teks. Semua sprite (ikon toko, ikon tab, celengan, koin, ikon kecil) disimpan sebagai baris kunci palet di `PixelSprites.kt` dan `PixelShopIconView.kt`.

## Fitur

- Ketuk celengan untuk mendapat saldo; 15 usaha dan 10 peningkatan menambah laju permainan. Koin Keberuntungan menambah Rp10.000 per ketukan, Celengan Baja memperbesar hasil ketukan 50%, dan beberapa peningkatan lain menambah pemasukan, diskon, atau perlindungan.
- **Bonus COMBO:** ketukan beruntun dengan jeda maksimal 0,65 detik membentuk kombo. Setiap kombo ke-50, 100, 150, dan seterusnya memberi bonus 10× hadiah ketukan, termasuk upgrade dan buff kampus. Bonus tetap didapat walau animasi dimatikan; jumlah klik tetap bertambah satu per ketukan. Kombo tidak disimpan.
- Pendapatan offline dihitung paling lama delapan jam.
- Harga dasar usaha 20% lebih rendah dari rancangan awal. Dengan saldo awal Rp500.000, pemain dapat langsung membeli dua Uang Jajan. Harga pembelian usaha sejenis berikutnya naik 10% secara majemuk.
- Gacha memakai saldo virtual saja: Rp5 juta per tarikan (pertama gratis), peluang 60/27/10/3, dan Legendaris pasti paling lambat tarikan ke-40. Pengembalian duplikat tidak menaikkan skor Rekor Online.
- Buff GPS opsional menggandakan pemasukan aktif menjadi 2× di area UNSRI Indralaya atau Bukit Besar. Buff berlaku untuk hasil ketukan dan pemasukan produsen, bukan gacha. Saat di luar kampus, panel menampilkan jarak ke area terdekat, misalnya "3,2 km ke Indralaya".
- Pemain menyalakan pemantauan lewat tombol layar Main. Izin lokasi baru diminta saat tombol ditekan. Lokasi hanya diperiksa selama aplikasi terbuka; fix harus berusia maksimal 30 detik dan akurat hingga 100 meter. Saat berada di luar area atau lokasi tidak valid, pemasukan kembali 1×. Pemasukan offline tidak memakai pengali lokasi.
- Koordinat hanya dipakai lokal untuk memeriksa area; tidak disimpan, dicatat, atau dikirim. Menolak izin tidak membatasi fitur lain.
- **Bagikan Statistik** adalah Activity kedua yang dibuka dari Rekor. Statistik dikirim lewat extras Intent. Di layar itu pemain:
  - mencentang data yang ingin dibagikan (CheckBox),
  - memilih format angka lengkap atau ringkas (Spinner),
  - boleh menulis nama di kartu (EditText yang divalidasi),
  - melihat pratinjau.

  BAGIKAN membuka menu share Android, lalu Rekor menampilkan jumlah data yang diteruskan. Teks hanya berisi ringkasan statistik dan nama opsional, tanpa akun, email, atau lokasi.
- **Notifikasi pengumuman (Firebase Cloud Messaging):** mati secara bawaan. Setelah dinyalakan di Rekor → PENGATURAN (Android 13+ meminta izin notifikasi), perangkat masuk topik `pengumuman`, sehingga pesan dari Firebase console sampai sebagai notifikasi. Data `tab` pada pesan (`main`, `shop`, `rekor`, `gacha`; `judi` dari versi lama tetap membuka Gacha) membuka tab itu saat notifikasi diketuk. Setiap hari pukul 12:00 WIB, server Supabase mengirim pengumuman otomatis "Piggy bank merindukanmu! T__T" ke topik itu lewat FCM HTTP v1 (Edge Function `kirim-pengumuman` yang dipanggil `pg_cron`). Token FCM ditampilkan dengan tombol SALIN TOKEN untuk pesan uji. Di bawahnya, Rekor merekomendasikan agar baterai aplikasi diatur ke "Tanpa batasan", dengan tombol BUKA INFO APLIKASI, dan berubah hijau setelah diatur. Token tidak dikirim ke server mana pun, karena server hanya mengirim ke topik. Fitur ini hanya aktif bila APK dibuild dengan `app/google-services.json`.
- Animasi ketukan, koin, kombo, hadiah, pembelian, mesin gacha, langit malam, dan perpindahan layar dapat dimatikan melalui layar Rekor; opsi "Hapus animasi" di Android juga dihormati.
- **Efek suara (SoundPool):** ketukan celengan (nadanya naik bersama combo), bonus combo, beli usaha, upgrade, engkol, detak, dan pembukaan kapsul gacha, dan tonggak saldo. Bunyi disintesis oleh kode lalu dimuat ke SoundPool; tidak ada berkas audio. Ketukan cepat tidak menumpuk: paling banyak satu bunyi ketukan berbunyi dan ketukan yang berjarak kurang dari 45 ms dilewati. Sakelar Suara game di Rekor disimpan di SharedPreferences.
- **Musik latar (MediaPlayer):** satu lagu berulang selama game terbuka. Slider volume di Rekor → Pengaturan (0–100%, bawaan 40%; 0% mematikan). Berkas `app/src/main/assets/music/bgm.m4a` tidak ada di Git; build tanpa berkas itu tidak memutar musik. PLAYLIST SPESIAL di bawah slider memutar acak lagu dari `app/src/main/assets/music/playlist/` (juga di luar Git) dan hanya tampil bila folder itu berisi lagu. Satu lagu rahasia (`assets/music/secret/`) dibuka lewat pencapaian rahasia.
- **Bahasa:** INDONESIA (bawaan) atau ENGLISH dari layar Rekor. Semua teks keempat layar, HUD, tab bar, toast, dan deskripsi pembaca layar berasal dari `res/values/strings.xml` dan `res/values-en/strings.xml`. Pilihan disimpan lokal; Android 13+ juga menampilkannya di pengaturan bahasa per-aplikasi.
- Lokasi buff kampus dibaca dengan Fused Location Provider (Google Play services). Perangkat tanpa Google Play services memakai `LocationManager` GPS sebagai cadangan. Aturan buff tidak berubah.
- **Rekor Online (Supabase):**
  - Siapa pun dapat melihat 100 skor teratas (total terkumpul) tanpa login.
  - Untuk mengirim rekor, pemain mendaftar atau masuk dengan email dan password lewat Supabase Auth, mengonfirmasi email melalui tautan yang membuka aplikasi, memilih nama tampilan, lalu menekan KIRIM REKOR. Satu akun memiliki satu baris yang diperbarui setiap kali dikirim.
  - Tersedia hapus rekor, lupa password (tautan email), pemulihan sesi, dan keluar. Dialog MASUK punya **Ingat saya** (tanpa centang, akun keluar saat aplikasi dibuka lagi) dan tombol mata untuk melihat password. Saat masuk, kartu PROFIL menampilkan sapaan, nama, email, dan waktu masuk terakhir.
  - Papan diambil dan dikirim lewat Retrofit ke Supabase REST API, dengan RLS di database, lalu ditampilkan dalam RecyclerView. Isi papan disimpan di ViewModel, sehingga langsung tampil lagi saat pindah tab, HP diputar, atau bahasa/tema diganti, dan baru dimuat ulang bila sudah lebih dari 30 detik. Build debug mencatat permintaan papan di Logcat (tag `OkHttp`) dengan header kunci/token disamarkan.
  - Email tidak pernah tampil di papan. Gangguan jaringan menampilkan COBA LAGI tanpa mengganggu permainan. Save Room tidak disinkronkan ke cloud.
  - Skor bersifat kasual: tanpa hadiah dan tanpa anti-cheat.
  - Fitur ini hanya aktif bila `local.properties` berisi konfigurasi Supabase; lihat [penyiapan Rekor Online](docs/android-online-leaderboard.md).
- **Peta Kampus (Google Maps):** tombol pin di panel kampus layar Main membuka peta berisi dua kotak area buff UNSRI (Indralaya dan Bukit Besar). Kotak dan marker berubah hijau saat buff aktif di kampus itu, dan tombol INDRALAYA/BUKIT BESAR memindahkan kamera. Titik posisimu hanya tampil saat buff 2× dinyalakan. Back atau KEMBALI menutup peta, sementara game tetap berjalan. Tanpa `MAPS_API_KEY`, layar ini hanya menampilkan petunjuk penyiapan.
- **Tema:** Rekor → PENGATURAN → TEMA berisi GELAP (bawaan, arcade malam), TERANG (panel krem dan panggung siang), dan SISTEM (mengikuti tema HP). Pilihan disimpan di perangkat dan diterapkan saat aplikasi dibuka. Mesin gacha dan celengan tampil sama di kedua tema.

## Mulai

Syarat alat dan langkah dasar sama dengan [Cara cepat mencoba](#cara-cepat-mencoba-untuk-dosenpenguji). Langkah 3–6 di bawah opsional dan hanya diperlukan untuk menyalakan fitur online di build sendiri.

1. Buka folder hasil clone (root repo, berisi `settings.gradle.kts`) melalui File → Open di Android Studio. Di workspace proyek induk Tabungan Pintar, folder ini adalah `android/`.
2. Pilih Android SDK yang sudah terpasang dan setujui pemasangan SDK Platform API 37/Build Tools yang diminta Gradle. Android Studio menulis lokasi SDK ke `local.properties`; jangan masukkan berkas itu ke version control.
3. Opsional, untuk Rekor Online: isi `SUPABASE_URL` dan `SUPABASE_PUBLISHABLE_KEY` di `local.properties` sesuai [penyiapan Rekor Online](docs/android-online-leaderboard.md). Jangan pernah memakai secret/service_role key; build sengaja gagal bila kunci seperti itu ditemukan. Tanpa kedua nilai, game tetap dibuild dan dimainkan seperti biasa.
4. Opsional, untuk Peta Kampus:
   1. Di console.cloud.google.com, buat atau pilih proyek dan aktifkan billing (syarat Google Maps Platform).
   2. Buka APIs & Services → Library, lalu Enable **Maps SDK for Android**.
   3. Buka Credentials → Create credentials → API key. Batasi kunci ke **Android apps** dengan paket `com.example.tabunganpintar` dan SHA-1 sertifikat penandatangan. SHA-1 debug terlihat di `./gradlew signingReport` (varian debug). Batasi API-nya hanya ke Maps SDK for Android.
   4. Tambahkan `MAPS_API_KEY=AIza...` ke `local.properties`, Sync, lalu build ulang.

   Tanpa kunci, game tetap dibuild dan dimainkan; Peta Kampus hanya menampilkan "Peta belum aktif". Peta abu-abu atau "Authorization failure" di Logcat berarti API belum diaktifkan atau pembatasan paket/SHA-1 tidak cocok. Peta butuh perangkat/emulator dengan Google Play services.
5. Opsional, untuk notifikasi pengumuman (FCM):
   1. Di console.firebase.google.com, buat proyek, lalu tambahkan aplikasi Android dengan paket `com.example.tabunganpintar`.
   2. Unduh `google-services.json` dan letakkan di `app/`. Berkas ini diabaikan Git; jangan di-commit.
   3. Sync lalu build ulang. Plugin Google Services hanya dipasang bila berkas itu ada.
   4. Di aplikasi, nyalakan Notifikasi pengumuman di Rekor dan tunggu status "Topik pengumuman: terdaftar"; pesan ke topik bisa belum sampai sebelum itu.
   5. Kirim pesan dari Firebase console → Messaging ke topik `pengumuman`, atau ke satu perangkat dengan "Send test message" memakai token dari SALIN TOKEN. Tambahkan data kustom `tab` = `shop` bila ingin notifikasi membuka tab Usaha.

   Pemain lain tidak perlu menyiapkan apa pun atau memberikan token: cukup pasang APK dan nyalakan sakelar, lalu pesan ke topik `pengumuman` sampai ke semua perangkat itu.

   Pada sebagian HP dengan penghemat baterai ketat, notifikasi tidak muncul setelah layar lama terkunci dan baru tampil saat aplikasi dibuka. Di Itel P55 5G (Android 13), mengatur Pengaturan → Aplikasi → Tabungan Clicker → Baterai ke "Tanpa batasan" mengatasinya. Rekor menampilkan langkah ini beserta tombol BUKA INFO APLIKASI.

   Tanpa berkas itu, game tetap dibuild dan dimainkan; sakelar notifikasi hanya menampilkan "Belum disiapkan".
6. Opsional, untuk pengumuman harian otomatis (sekali per proyek Supabase; tidak mengubah APK):
   1. Deploy `supabase/functions/kirim-pengumuman` dengan verifikasi JWT mati (`supabase functions deploy kirim-pengumuman --no-verify-jwt`). Fungsi memeriksa secret-nya sendiri, karena publishable key di APK bersifat publik.
   2. Di SQL Editor, buat dua secret Vault: `select vault.create_secret('<URL proyek>', 'project_url');` dan `select vault.create_secret(encode(extensions.gen_random_bytes(32), 'hex'), 'pengumuman_secret');`.
   3. Jalankan migrasi `supabase/migrations/20261205171156_pengumuman_harian.sql`. Migrasi ini mengaktifkan `pg_net` dan `pg_cron` serta menjadwalkan job `pengumuman-harian` pada `0 5 * * *` (05:00 UTC = 12:00 WIB).
   4. Di Firebase console → Project settings → Service accounts, tekan **Generate new private key**. Simpan seluruh isi JSON-nya sebagai secret Edge Function `FCM_SERVICE_ACCOUNT` (Supabase Dashboard → Edge Functions → Secrets), lalu hapus berkas JSON itu dari komputer. Kunci ini tidak boleh masuk Git, APK, atau chat.
   5. Tambahkan secret Edge Function `PENGUMUMAN_SECRET` dengan nilai `pengumuman_secret` dari Vault.
   6. Pastikan Firebase → Project settings → Cloud Messaging menampilkan **Firebase Cloud Messaging API (V1)** dalam keadaan Enabled.

   Untuk menguji tanpa menunggu jam 12, jalankan perintah di dalam `cron.schedule` migrasi itu di SQL Editor, lalu baca `select status_code, content from net._http_response order by id desc limit 1;`. Status 200 dengan `name` pesan berarti FCM menerimanya. Untuk mengubah teks atau jam, buat migrasi baru yang memanggil `cron.schedule('pengumuman-harian', ...)` lagi; untuk menghentikannya, `select cron.unschedule('pengumuman-harian');`.
7. Tunggu Gradle Sync, pilih emulator/perangkat, lalu tekan Run.
8. Build debug dari terminal pada folder ini:

   ./gradlew assembleDebug

Jika build berhasil, APK berada di app/build/outputs/apk/debug/app-debug.apk.

## Membagikan APK

- APK uji untuk dosen/penguji dilampirkan di [GitHub Releases](https://github.com/Keuhuhu/TabunganClicker/releases). Build APK itu dari mesin pengembang yang memiliki `local.properties` lengkap, agar fitur online ikut aktif.
- Bagikan `app/build/outputs/apk/debug/app-debug.apk` dari mesin yang SHA-1 debug keystore-nya terdaftar pada Maps API key. Kunci Maps, URL dan publishable key Supabase, serta konfigurasi Firebase dari `google-services.json` (bila ada) ikut tertanam di APK, jadi penerima mendapat Peta Kampus, Rekor Online, dan notifikasi pengumuman tanpa menyiapkan apa pun. Build release belum memiliki `signingConfig`, sehingga yang dibagikan adalah APK debug.
- Syarat di ponsel penerima:
  - Google Play services, untuk peta dan lokasi Fused.
  - Internet, untuk tile peta, Rekor Online, dan notifikasi.
  - Izin memasang aplikasi dari sumber tidak dikenal.

  Game tetap dapat dimainkan tanpa semua itu.
- Build ulang di laptop lain atau dengan keystore release menghasilkan SHA-1 berbeda. Peta baru tampil setelah SHA-1 itu (`./gradlew signingReport`) ditambahkan ke kunci yang sama di Google Cloud.
- Siapa pun yang membuka APK dapat membaca kuncinya. `local.properties` hanya menjauhkan kunci dari Git. Perlindungannya ada di pembatasan kunci: paket + SHA-1, dan hanya Maps SDK for Android. Pasang juga budget alert di Google Cloud. Pemakaian peta oleh semua penerima tercatat di proyek Google Cloud pemilik kunci.

## Peta kerja

- [Rencana UAS](docs/android-uas-plan.md) — scope, jadwal, dan matriks cakupan materi kuliah.
- [Status proyek](docs/android-project-status.md) — progres, bukti, batas, dan langkah berikutnya.
- [Arsitektur](docs/android-architecture.md) — aliran state, Room, GPS, dan layar.
- [Checklist penerimaan](docs/android-acceptance.md) — pemeriksaan manual yang masih harus dilakukan.
- [Penyiapan Rekor Online](docs/android-online-leaderboard.md) — proyek Supabase, migrasi SQL, Auth, SMTP, redirect URL, dan uji akun.
- [Instruksi kerja Android](AGENTS.md) — batas scope dan dokumentasi sesi berikutnya.

## Lisensi aset

- Pixel art celengan, koin, ikon, mesin gacha, latar, dan ikon aplikasi dibuat khusus untuk proyek ini dan digambar oleh kode. Animasi lima pet (`res/drawable-nodpi/pet_*.png`) dihasilkan skrip buatan Claude.
- Foto wujud manusia (`portrait_*.png`) berasal dari gambar yang diberikan pengguna. Asal dan catatan izinnya dicatat di `LICENSES.md` proyek induk Tabungan Pintar, yang tidak ikut di repo GitHub ini.
- Semua efek suara disintesis oleh `GameSounds.kt` (gelombang kotak, segitiga, dan noise) saat aplikasi berjalan, ditulis sebagai WAV di folder cache, lalu dimuat ke SoundPool.
- Musik latar: "Fair N Square" oleh William Benckert, berkas dari pengguna. Izin pemakaian belum dikonfirmasi, jadi lagunya tidak ikut ke Git.

- Font Silkscreen Bold (`app/src/main/res/font/silkscreen_bold.ttf`) © 2001 The Silkscreen Project Authors, dilisensikan di bawah SIL Open Font License 1.1. Teks lisensi lengkap ada di [licenses/Silkscreen-OFL.txt](licenses/Silkscreen-OFL.txt); file font juga memuat pemberitahuan hak cipta dan lisensinya. Sumber: repository resmi Google Fonts (`ofl/silkscreen`).

Repository ini hanya memuat port Android. Scope game web dikelola terpisah di proyek induk.
