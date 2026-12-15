# Arsitektur Android Tabungan Pintar Incremental

Dokumen ini menjelaskan struktur port Android. Status bukti kompilasi dan pemeriksaan runtime ada di [status proyek Android](android-project-status.md). Web di root repo tetap terpisah.

## Struktur aplikasi

- MainActivity menjadi host untuk empat Fragment: Main, Usaha, Statistik, dan Gacha. Di atasnya dapat terbuka Peta Kampus atau detail item Shop lewat back stack. Activity kedua, `ShareStatsActivity`, hanya untuk Bagikan Statistik.
- UI menggunakan Kotlin dan Android Views/XML dengan komponen pixel buatan sendiri. Material Components dipakai untuk tema dasar dan `BottomNavigationView` (navigasi empat tab), yang digambar ulang bergaya arcade.
- Layar Main menampilkan saldo, laju pendapatan, celengan yang bisa diketuk, dan kontrol buff kampus.
- Shop memakai RecyclerView vertikal sebagai pemilik area gulirnya sendiri. ListAdapter dan DiffUtil memperbarui saldo, harga, status mampu beli, dan jumlah usaha.
- Ikon Shop digambar oleh `PixelShopIconView` sebagai pixel art Canvas 12×12 multi-warna, dipetakan berdasarkan ID item (`ShopPixelSymbol`). Kunci `#`/`h`/`s` mengikuti warna aksen kartu. Nama item tetap menjadi deskripsi aksesibilitas.
- SharedPreferences (`GamePreferences.kt`) menyimpan sakelar animasi dan suara (keduanya aktif secara default), notifikasi pengumuman (nonaktif secara default), bahasa (`id` bawaan atau `en`), serta opt-in pemantauan buff kampus (nonaktif secara default).
- `TabunganPintarApp` (kelas `Application`) menerapkan bahasa tersimpan saat aplikasi mulai. `MainActivity.onCreate` memanggil `GamePreferences.syncLanguage`: bila belum ada bahasa per-aplikasi (mulai pertama di Android 13+), bahasa tersimpan diterapkan; bila sudah ada, termasuk yang dipilih dari pengaturan Android, pilihan itu disalin ke SharedPreferences.
- Semua teks UI berasal dari string resource: `res/values/strings.xml` (Indonesia) dan `res/values-en/strings.xml` (English), dengan kunci yang sama (325 entri per 5 Des, termasuk `string-array` dan `plurals`). `AppCompatDelegate.setApplicationLocales` mengganti bahasa dan membuat ulang Activity. `MainActivity` menyimpan tab aktif di `onSaveInstanceState` lalu kembali ke tab itu setelah dibuat ulang. Toast pendapatan offline hanya tampil pada mulai baru atau jeda minimal 60 detik, sehingga ganti bahasa tidak memunculkannya.
- `CatalogText.kt` memetakan ID usaha/upgrade serta pet dan kelangkaannya ke string resource. `IncrementalGame` dan `Pets` tidak bergantung pada teks.
- `MoneyText` di `MoneyFormat.kt` membaca singkatan nominal dan tanda desimal dari resource (Indonesia K/Jt/M/T dengan koma, English K/M/B/T dengan titik). Nilai penuh selalu memakai format Rupiah `Rp1.234.567`.
- `GameSounds.kt` memegang efek suara SoundPool (lihat bagian Suara).
- Paket `online/` berisi Rekor Online tanpa UI: `OnlineServices` (klien Supabase dan Retrofit), `LeaderboardApi`, `OnlineLeaderboard` (repository), `LeaderboardViewModel` (status papan), `OnlineAccount`, dan `OnlineResult`. UI-nya ada di `OnlineRecordSection.kt`, `LeaderboardAdapter.kt`, dan `AccountDialogs.kt` (lihat bagian Rekor Online).
- Stats membuka `ShareStatsActivity` dengan Intent eksplisit dan extras statistik; layar itu yang membuat Intent ACTION_SEND bertipe text/plain lalu membuka chooser sistem (lihat bagian Bagikan Statistik). Teks hanya mencakup statistik game, nominal virtual, dan nama opsional; tidak memuat akun, email, atau koordinat.
- `GameMessagingService` dan `GameNotifications` menangani notifikasi pengumuman FCM opsional (lihat bagian Notifikasi FCM).
- IncrementalGame menjadi engine domain untuk klik, pendapatan, harga, upgrade, dan penerapan pengali pendapatan.
- CampusLocation.kt memeriksa kualitas fix GPS dan area kampus. CampusLocationMonitor hidup hanya selama Activity foreground dan pemantauan opt-in.
- CampusMapScreen.kt (`CampusMapFragment`) menampilkan Peta Kampus dengan Google Maps SDK. Fragment ini dibuka di atas tab Main lewat back stack (lihat bagian Peta Kampus).
- GameRepository dan GameDatabase menghubungkan model ke Room.

## Sistem tampilan

- **Grid pixel.** `pixel_unit` = 3dp (dibulatkan ke piksel layar utuh). Garis bingkai 1 unit; sudut dipotong bertangga 1 atau 2 langkah; sisi tuts 1–2 unit; bayangan keras 1 unit.
- **Palet datar** di `colors.xml`, dengan nilai siang di `values/` dan nilai malam di `values-night/` (lihat Tema di bawah): `page_background`, `stage`, `panel`, `panel_light`, `panel_inset`, `page_pattern`, `outline`, `frame`, `pixel_shadow`, `sky_*`, `ink`, `muted`, `gold`, `gold_light`, `gold_dark`, `gold_deep`, `cyan`, `green`, `green_dark`, `orange`, `violet`, `red`, `pink`, `key_ink`, serta `disabled_*`. Tidak ada gradien halus; perpindahan warna memakai baris dithering papan catur. `PixelPalette` (di `PixelSprites.kt`) menyediakan palet sprite serta `mix`, `lighten`, `darken`, dan `dim`.
- **Sprite.** `PixelSprite` adalah gambar berupa baris kunci palet (`.` transparan) yang digambar dengan sel piksel layar utuh dan bayangan keras opsional. `Sprites` berisi celengan (badan, kaki, tumpukan koin, tiga ekspresi mata), empat frame koin berputar, ikon tab, dan ikon kecil (centang, panah, gembok, mahkota, pin, panah naik, bintang, petir). Sprite dibuat dengan skrip pratinjau di luar repo, lalu disalin sebagai kode.
- **Peran teks.** Silkscreen Bold (`PixelTextView`, `res/font/silkscreen_bold.ttf`, SIL OFL 1.1) untuk judul, angka besar, tombol, tab, dan header bagian. Monospace untuk nama item, deskripsi, statistik, dan petunjuk. Ukuran teks dari token 28/20/16/14/12/11sp.
- **`PixelUi.kt`** berisi kit UI:
  - `PixelFrameDrawable`: kotak pixel dengan isi, garis, sudut 1–2 langkah (`corner`), bevel timbul/cekung (`bevel`), kilap ber-dither (`gloss`), bayangan keras, dan sisi tuts (`depth`, `depthColor`). Bila `reactsToState` aktif, muka tuts turun ke sisinya saat ditekan (`pushOffsetX/Y`) dan memakai warna nonaktif saat disabled. Ruang sisi dan bayangan selalu dicadangkan (`reservedBottom/Right`) agar tata letak tidak melompat.
  - `panelFrame` (bevel timbul, sudut 2 langkah), `insetFrame` (bevel cekung), dan `buttonFrame` (kartu tuts 1 unit).
  - `PixelButton` (pengganti MaterialButton) punya tiga gaya: `setPrimary` (muka berwarna aksen, label gelap berukir), `setAccent` (muka gelap, tepi dan label aksen), dan `setGhost` (datar). Labelnya ikut turun bersama muka tuts dan berbayangan satu pixel font.
    - Jenis tuts juga dapat dipilih dari XML (Praktek 2): atribut `app:pixelKey` (`accent`/`primary`/`ghost`), `app:pixelAccent`, dan `app:pixelLabel` dari `res/values/attrs.xml`, dibaca dengan `withStyledAttributes` di konstruktor.
    - Biasanya atribut itu datang dari style di `res/values/styles.xml`: `Widget.TabunganPintar.PixelButton` (dasar), `.Primary`, `.Ghost`, serta `RushPanelButton.Primary`/`.Ghost`. Tag layout dapat menimpa nilai style, misalnya `app:pixelAccent="@color/cyan"`.
    - Tombol bertampilan tetap memakai style ini: KEMBALI Peta Kampus, KEMBALI/BAGIKAN Bagikan Statistik, tombol Kejar Koin, dan plat ketuk Main. Tombol yang berubah mengikuti game (tab Shop, plat ketuk saat LEMBUR, tombol kampus) diatur di kode.
    - `styles.xml` menampung style untuk satu View; `themes.xml` hanya berisi tema, overlay dialog, dan style yang dipakai overlay itu.
  - `PixelFrameDrawable` juga dapat menggambar bilah tabungan bersegmen di tepi bawah (`progress`) dan kilau yang melintas (`playGlint`).
  - Helper `makeText`, `makePixelText`, `makePanel`, `makeButton`, `addTitle` (dengan sprite dan garis emas ber-dither), `staggerIn`, `host()`, `collectSnapshot`, `motionEnabled`, dan `popView`.
- **`FitTextView.kt`**: kelas dasar `PixelTextView` dan `PixelButton`. Dengan `app:pixelFitWidth="true"` (atau `fitWidth` di kode), baris yang terlalu lebar dikecilkan sampai minimal 11dp, bukan dipotong. Dipakai untuk plat KETUK, combo, baris HUD Kejar Koin, dan tombol hasil gacha.
- **`PixelWidgets.kt`**: `PixelSpriteView`, `PixelRuleView`, `CoinSpinView` (koin HUD), `PixelMeterView` (meter combo), `PixelSwitchRow` (sakelar pixel dengan semantik Switch untuk pembaca layar), `PixelPatternDrawable` (pola latar halaman), `HudDrawable`, `TabBarDrawable` (tuts emas yang bergeser), `PressableRow` (kartu toko yang isinya ikut turun), dan `hop`.
- **`PixelControls.kt`** memberi komponen bawaan Android gaya arcade. Kelas widgetnya tetap milik platform; yang berubah hanya latar, font, dan warna:
  - `pixelDialogBuilder(context)`: `MaterialAlertDialogBuilder` dengan overlay `ThemeOverlay.TabunganPintar.Dialog` dan latar `PixelFrameDrawable` bertepi emas. Overlay itu memberi:
    - judul Silkscreen emas dan isi monospace;
    - tombol teks Silkscreen dengan ripple persegi;
    - redup latar 0,62 dan animasi jendela `res/anim/dialog_enter`/`dialog_exit`.

    Bila `motionEnabled` salah, varian `.Still` dipakai, tanpa animasi jendela. Keempat dialog di `AccountDialogs` memakai builder ini. `materialAlertDialogTheme` di tema dasar memberi gaya yang sama untuk dialog Material lain.
  - `EditText.stylePixelField()`: `StateListDrawable` dua `insetFrame` (tepi emas saat fokus), padding pixel, monospace tebal, dan warna `ink`/`muted`. Dipakai kolom akun, nama Rekor Online, nama Bagikan Statistik, dan pencarian Pencapaian.
  - `Spinner.stylePixelSpinner()`: `LayerDrawable` berisi `insetFrame` dan panah pixel emas, plus popup `panelFrame` bertepi emas. Adapter `createFromResource` dan layout item tidak berubah.
  - `ImageButton.stylePixelIconButton()`: latar `StateListDrawable` dari tiga `PixelFrameDrawable` datar: tepi `outline` biasa, tepi emas saat ditekan, dan muka oranye saat `isSelected`. Ikon diwarnai `color/pixel_icon_ink` lewat style `Widget.TabunganPintar.IconButton` (48dp, ikon 24dp tanpa penskalaan), dan `TooltipCompat` menampilkan deskripsinya saat ditekan lama. Dipakai toolbar Pencapaian.
  - `PixelCoinSpinnerDrawable`: Drawable + `Animatable` berupa koin berputar, dipasang sebagai `indeterminateDrawable` ProgressBar papan Rekor Online. Koin diam bila gerak mati.
  - CheckBox dan RadioButton: gaya `Widget.TabunganPintar.CheckBox`/`RadioButton` memasang selector vektor `drawable/pixel_checkbox` dan `pixel_radio` (12×12, sudut bertangga, bayangan keras).
    - Selector dipasang di `android:button` dan `buttonCompat`, karena `MaterialCheckBox` hanya mengganti kotaknya dengan kotak M3 bila keduanya masih bawaan.
    - `buttonTint` null dan `useMaterialThemeColors` false. Warna berasal dari `@color/*` dan `color/pixel_toggle_ink` (abu saat nonaktif), jadi ikut tema.
- **`PixelTextView`** memberi teks Silkscreen bayangan keras setebal satu pixel font (seperdelapan ukuran teks) melalui shadow layer berradius hampir nol.
  - `Haptics` memetakan tingkat getar (TAP, CONFIRM, REJECT, HEAVY) ke `performHapticFeedback`. Getaran ini mengikuti pengaturan sentuh sistem dan tidak memerlukan izin.
- **Kerangka aplikasi.** `activity_main.xml` menyusun HUD (`view_hud.xml`), `FragmentContainerView` `fragmentContainer`, dan `BottomNavigationView` `bottomNav` (menu `res/menu/bottom_nav_menu.xml`). MainActivity mengumpulkan `gameSnapshots` sekali untuk memperbarui HUD.
  - `setUpBottomNavigation()` mematikan indikator aktif Material dan pewarnaan ikon (`itemIconTintList = null`), lalu memasang latar `TabBarDrawable`. Ikon tiap item berupa `StateListDrawable` berisi dua `PixelSpriteDrawable` (penuh saat `state_checked`, redup 0,6 saat tidak). Label memakai `TextAppearance.TabunganPintar.Tab`, warna `res/color/nav_item_text.xml`, dan typeface Silkscreen di view label Material.
  - Listener inset bawaan BottomNavigationView diganti dengan listener kosong karena `#main` sudah memberi padding bilah sistem.
  - Tuts emas menutupi satu item penuh. `fitTabsInKey()` mengatur `itemPaddingTop` (bingkai atas tuts + 4dp) dan `itemPaddingBottom` (bingkai bawah + sisi tuts + 3dp). Tinggi minimum bilah = kedua padding + ikon + 3dp + tinggi baris label sebenarnya, sehingga ikon dan label selalu berada di muka tuts, juga dengan ukuran font sistem yang besar.
  - `setOnItemSelectedListener` memanggil `showGame/showShop/showStats/showGacha`. `setOnItemReselectedListener` menutup peta/detail bila back stack berisi. `showFragment` menandai item lewat `menu.findItem(id).isChecked`, sehingga pemanggilan dari kode (pemulihan tab, tautan auth, notifikasi) tidak memicu listener.
  - `placeTabKey` menghitung posisi item view (`findViewById(itemId)` + `offsetDescendantRectToMyCoords`) lalu menggeser tuts emas `TabBarDrawable.moveTo`. Ikon item terpilih melompat (`hop`).
- **Lapisan efek.** `FxLayer` adalah View penuh di atas kolom konten (`activity_main.xml`). Ia tidak menerima sentuhan dan disembunyikan dari pembaca layar. Efeknya: koin pixel berputar dan memantul, kilau, konfeti, teks pop, gelombang kejut persegi, kilatan layar, dan getar layar (menggeser kolom `R.id.main`).
  - Satu loop Choreographer berjalan hanya selama ada efek aktif.
  - Partikel didaur ulang dari pool dan dibatasi 260; teks dan gelombang tetap ditampilkan walau batas tercapai.
  - Setiap efek tidak melakukan apa pun bila `motionEnabled` salah.
- **HUD.** Saldo, laju, dan badge 2X sejajar dalam `HudBarLayout`. Bila baris penuh, teks saldo dan laju mengecil bersama dengan perbandingan yang sama sampai muat, lalu kembali normal bila ada ruang. MainActivity menggulirkan saldo dengan ValueAnimator. Kenaikan di atas dua kali pemasukan per detik membuat koin HUD (`CoinSpinView`) berputar cepat; penurunan mewarnai saldo oranye sesaat. Badge 2× melompat saat muncul.
  - Kenaikan ke pangkat sepuluh baru mulai Rp1Jt dirayakan sekali per sesi. Snapshot pertama hanya menjadi patokan, jadi membuka aplikasi tidak memicu perayaan.
  - `holdHud`/`releaseHud` menahan HUD selama tarikan gacha agar hasilnya tidak terlihat lebih awal.
- **Main.**
  - `ArcadeBackdropView` menggambar langit empat pita ber-dither, bintang (sebagian bintang empat sudut), bulan berkawah dengan halo, dua awan yang melayang, sorotan di belakang celengan (`setFocus`), siluet kota jauh dan dekat dengan jendela serta lampu antena, dan lantai ubin. Lapisan diam (langit, bulan, sorotan, kota jauh, lantai) digambar sekali ke bitmap dan dipakai ulang; hanya bintang, awan, jendela, antena, dan bintang jatuh yang digambar ulang sekitar 5 kali per detik (setiap frame saat bintang jatuh melintas).
  - `PiggyBankView` menggambar sprite berlapis: tumpukan koin, kaki, badan yang bernapas 1 sel, mata (terbuka/kedip/senang lewat `react()`), koin berputar di atas celah, dan kilau. `floorY()` menyelaraskan cakrawala, `slotPoint()` memberi titik asal koin ketukan, dan `bodyCenter()` memberi pusat sorotan.
  - Pelat KETUK adalah tuts emas primer yang berkilau setiap 4,5 detik bila tidak diketuk; meter combo (`PixelMeterView`) menunjukkan progres ke kelipatan 50.
  - Ketukan menghasilkan squash-and-stretch, semburan koin, dan angka hadiah. Efek ini membesar seiring kombo; setiap kelipatan 10 menambah gelombang, konfeti, dan getar layar.
  - **Bonus COMBO (aturan game).** `MainScreen.tapPiggy()` menghitung kombo terlepas dari pengaturan animasi; kombo berlanjut bila jeda antar-ketukan ≤ `IncrementalGame.COMBO_WINDOW_MS` (650 ms). Saat `IncrementalGame.isComboBonus` benar (kelipatan 50), `tapWork(comboBonus = true)` meneruskan flag ke `IncrementalGame.click`, yang menambahkan `comboBonusReward` (10 × `clickReward`, sudah termasuk pengali kampus) ke saldo dan `totalEarned`. `manualClicks` tetap +1. Kombo tidak disimpan dan tidak ada perubahan Room.
  - Label COMBO dan petunjuk "BONUS 10× DI ×50" tampil mulai ketukan ke-3, juga saat animasi mati. Saat bonus dibayar, label menampilkan "BONUS +Rp…" selama 1,5 detik dan HP bergetar kuat; dengan gerak aktif ditambah kilatan emas, gelombang, konfeti, dan teks "BONUS COMBO!".
  - Setiap detik saat ada pemasukan pasif, 1–3 koin jatuh ke tumpukan.
  - Koin bonus, chip buff LEMBUR/GAJIAN di pojok kiri atas, dan pelat KETUK yang menjadi oranye selama LEMBUR: lihat Koin bonus dan buff.
- **Usaha.** Satu RecyclerView menampilkan daftar USAHA atau UPGRADE sesuai tab; seluruh kartu adalah tombol beli `PressableRow` dengan `buttonFrame` berwarna aksen item. Kartu usaha selalu menampilkan jumlah unit "×N" dalam kotak inset, termasuk ×0; upgrade tidak memilikinya. Teks jumlah ditambahkan ke kolom kanan dengan lebar WRAP_CONTENT; dengan bawaan MATCH_PARENT, kolom yang membungkus isinya memaksanya selebar panah (14dp). Denyut setelah membeli dibatasi 1,2× dan kolom serta kartu memakai `clipChildren = false`, sehingga kelebihan sekitar 7dp per sisi jatuh di celah label dan padding kartu, bukan terpotong. Change animation dimatikan karena baris diperbarui setiap detik; saat tab diganti, baris masuk bergiliran melalui layout animation (`res/anim/row_enter.xml`).
  - Baris yang belum terjangkau menampilkan bilah tabungan dengan langkah 1/20. Langkah ini mencegah rebind yang tidak terlihat.
  - Saat baris menjadi terjangkau, kilau melintas.
  - Jumlah yang bertambah melompat.
  - Pembelian memancarkan koin dari ikon. Titik asalnya dibaca sebelum pembelian disimpan, karena upgrade yang dimiliki langsung pindah ke bawah. Setiap usaha ke-10 dan setiap upgrade menambah konfeti dan getar layar.
- **Gacha.** `GachaMachineView` menggambar mesin pada bitmap 128×108 yang diperbesar tanpa penghalusan; kapsul di kubah disimulasikan dan engkol berputar tiga hentakan. `GachaRevealView` ditambahkan di atas seluruh aplikasi, di bawah `FxLayer`, dan memainkan jadwal cue untuk tarikan 1×, 10×, dan wujud manusia.
  - Hasil sudah dibayar, diundi, dan disimpan oleh `MainActivity.pullGacha` sebelum animasi; animasi hanya menampilkannya.
  - Warna kapsul naik per detak sampai kelangkaan sebenarnya dan tidak pernah melebihinya, sehingga tidak ada near-miss palsu.
  - Ketukan atau tombol Kembali melewati bagian yang sedang berjalan. Tombol TARIK LAGI baru menerima sentuhan setelah 450 ms.
  - Dengan gerak mati, hasil akhir langsung tampil.
- **Rekor.** Setiap bagian punya pita judul berwarna dengan sprite dan panel bertepi warna yang sama; baris berselang-seling. Bagian-bagian naik masuk bergiliran saat layar dibuka. Bagian DATA TERSIMPAN diisi dari Room Flow (lihat Room). PENGATURAN berisi:
  - sakelar Animasi game, Suara game, dan Notifikasi pengumuman (lihat Notifikasi FCM);
  - RadioGroup bahasa (`view_language_choice.xml`). Tombol yang tercentang mengikuti bahasa yang sedang tampil; `check()` dipanggil sebelum listener dipasang, sehingga membuka layar tidak memicu ganti bahasa.
  - Saat layar dibuat, digit setiap statistik berkedip lalu berhenti dari kiri ke kanan selama 650 ms (`rollInNumbers`). Selama itu snapshot ditahan, lalu baris kembali mengikuti game. Langkah ini dilewati bila gerak mati.
  - Papan Rekor Online yang kosong menampilkan sprite mahkota di samping "Belum ada rekor".
- **Format uang.** `MoneyFormat.kt`: `formatCompactMoney` (K/Jt/M/T, koma desimal) untuk HUD, Main, Shop, dan tombol gacha; `formatMoney` (nilai penuh) untuk Rekor, teks share, toast offline, dan contentDescription.
- **Gerak.** `motionEnabled(context)` bernilai benar hanya jika preferensi animasi aktif dan skala durasi animator sistem tidak 0. Semua animasi dan efek memeriksanya.
  - Perpindahan tab bergeser dari arah tab tujuan (`res/anim/tab_*`).
  - Layar back stack (Peta Kampus, Kejar Koin, detail Shop, Pencapaian) naik masuk sementara tab di bawahnya sedikit mengecil, lalu turun saat Back (`res/anim/screen_*` di `push`).
  - Bagikan Statistik dibuka dan ditutup dengan animasi yang sama:
    - buka: `ActivityOptionsCompat.makeCustomAnimation` lewat `launch(intent, options)`;
    - tutup di API 34+: `overrideActivityTransition`;
    - tutup di bawah API 34: `overridePendingTransition` di `finish()`.

## Tema (Praktik 7)

- **Pilihan.** Rekor → PENGATURAN → TEMA berisi RadioGroup GELAP (bawaan), TERANG, dan SISTEM (`view_theme_choice.xml`). `GamePreferences` menyimpan kunci `theme` (`dark`/`light`/`system`) dan `applyTheme` memetakan ke `MODE_NIGHT_YES`/`NO`/`FOLLOW_SYSTEM` di `AppCompatDelegate.setDefaultNightMode`.
- **Penerapan.** `TabunganPintarApp.onCreate` memanggil `applyTheme` sebelum layar pertama. Saat pemain memilih, `applyTheme` langsung dipanggil; AppCompat membuat ulang Activity dan Rekor dipulihkan seperti saat ganti bahasa. Perbandingan memakai nilai tersimpan, karena SISTEM bisa sama dengan warna di layar sehingga Activity tidak dibuat ulang.
- **Warna.** Tema dasar `Theme.Material3.DayNight.NoActionBar`. Semua nama warna bertema ada di `values/colors.xml` (siang) dan `values-night/colors.xml` (malam, nilai lama). Ikon status bar dan navigation bar memakai `@bool/light_system_bars`.
- **Dua peran aksen.** Di siang, aksen dibuat gelap-jenuh dan `key_ink` menjadi putih, sehingga satu nilai aksen terbaca sebagai teks di panel krem sekaligus sebagai muka tuts berlabel putih. `PixelPalette.engrave` memilih bayangan label tuts lebih terang (label gelap) atau lebih gelap (label terang). `fx_outline` adalah garis teks efek dengan nada berlawanan (gelap di malam, krem di siang), dan `bright_text` untuk kilat saldo dan bonus combo (putih di malam, hitam di siang).
- **Panggung Main.** `ArcadeBackdropView` membaca warna `sky_*` dan `stage_*`. Di siang, cakram bulan menjadi matahari kuning, awan putih, gedung biru keabuan, dan lantai batu pasir. Bintang dan bintang jatuh hanya digambar bila `@bool/stage_stars` bernilai true (malam).
- **Benda seni tetap.** Kabinet dan mesin gacha, animasi pembukaannya, celengan, dan sprite memakai `PixelPalette` dan konstanta `PixelPalette.ART_*`, sehingga tampil sama di kedua tema. Layar hasil di dalam kabinet tetap mengikuti tema.

## Loop dan aliran data

State aktif memuat saldo, pemasukan/pengeluaran kumulatif, jumlah klik, statistik gacha, peningkatan, dan waktu checkpoint. Jumlah produsen disimpan terpisah berdasarkan ID katalog. Pendapatan produsen berjalan saat aplikasi foreground; pendapatan offline saat aplikasi kembali dibatasi delapan jam (sepuluh jam setelah Mesin Waktu DIY) dan menggunakan pengali GPS 1×.

Buff koin emas (LEMBUR, GAJIAN) adalah pengali terpisah dari pengali kampus dan hanya dipakai untuk ketukan celengan serta pemasukan pasif foreground (lihat Koin bonus dan buff).

Katalog memuat 15 usaha dan 10 upgrade. Harga dasar usaha ditetapkan 20% lebih rendah dari rancangan awal untuk membuat awal permainan lebih ringan; saldo baru Rp500.000 dapat membeli dua usaha Uang Jajan masing-masing Rp200.000. Harga produsen berikutnya dihitung sebagai ceil(hargaDasar × 1,10^jumlahDimiliki), dengan diskon 15% bila Kartu Diskon Grosir dimiliki. Save lama memakai ID empat usaha pertama yang sama sehingga jumlah kepemilikan tetap terbaca; harga berikutnya mengikuti angka baru tanpa migrasi jumlah usaha. IncrementalGame menghitung klik, dan accrual produsen; `Pets` menghitung gacha. MainActivity meneruskan pengali 2 jika CampusLocationCheck.OnCampus aktif; di semua status lain pengali adalah 1. Saat status lokasi berubah, MainActivity terlebih dahulu mengakru pemasukan yang berlalu dengan pengali sebelumnya, lalu menerapkan status baru. Dengan demikian, waktu sebelum dan sesudah masuk/keluar geofence memakai multiplier yang sesuai. Semua nominal dihitung sebagai Long Rupiah.

## Suara

- `GameSounds` membuat satu `SoundPool` (maksimal 6 stream) dengan `AudioAttributes` USAGE_GAME / CONTENT_TYPE_SONIFICATION. Volume mengikuti volume media; `MainActivity` mengarahkan tombol volume ke `STREAM_MUSIC`.
- Tidak ada berkas audio. `SfxSynth` menyintesis 17 efek (TAP, COMBO, BUY, UPGRADE, REEL_STOP, WIN, LOSE, MILESTONE, dan sembilan efek gacha: CRANK, HEARTBEAT, CHARGE, TIER_UP, POP, STAR, EPIC, LEGENDARY, EVOLVE) dari gelombang kotak, pulsa, segitiga, dan noise LFSR, lalu menulisnya sebagai WAV 16-bit mono 22,05 kHz di `cacheDir/sfx` dengan nama berversi. Sintesis berjalan di `Dispatchers.IO`; `SoundPool.load` dipanggil di main thread, dan efek baru diputar setelah `OnLoadCompleteListener` melapor berhasil. Berkas cache dipakai ulang pada pembukaan berikutnya.
- Siklus hidup: dibuat di `onCreate`, `autoPause` di `onStop`, `autoResume` di `onStart`, `release` di `onDestroy`. Setelah dilepas, `play` diabaikan.
- Ketukan cepat: ketukan berjarak kurang dari 45 ms dilewati, dan ketukan baru menghentikan stream ketukan sebelumnya, sehingga paling banyak satu bunyi ketukan yang berbunyi. Nada ketukan naik bersama combo lewat parameter rate SoundPool (1,0–1,5).
- Pemicu: ketukan celengan dan bonus combo (Main), beli usaha dan upgrade (Usaha), engkol, detak, kenaikan warna, dan pembukaan kapsul (Gacha), serta tonggak saldo (HUD). Suara tidak bergantung pada sakelar animasi dan tidak mengubah hadiah atau peluang.
- Musik latar: `GameMusic` memutar `assets/music/bgm.m4a` (opsional, diabaikan Git) berulang dengan `MediaPlayer` dan `prepareAsync`. Dibuat di `onCreate`, diputar di `onResume`, dijeda di `onStop`, dilepas di `onDestroy`; posisi lagu diingat selama proses hidup. Musik meminta audio focus, sehingga berhenti saat ada telepon atau aplikasi musik lain. Volume (`music_volume`, 0–100, bawaan 40) diatur lewat `PixelSeekBar` di Rekor; pada 0% musik berhenti dan audio focus dilepas. Sakelar Suara game hanya untuk efek.
- Playlist spesial: `GameMusic` membaca nama file di `assets/music/playlist/`. Semua lagu diputar sekali sebelum diacak ulang; `OnCompletionListener` pindah ke lagu berikutnya dan lagu rusak dilewati. Sumber musik (`MusicSource`: GAME, PLAYLIST, SECRET) disimpan sebagai `music_source`; antrean dan posisi hanya di memori proses.
- Pencapaian rahasia: `MainActivity.countSecretPress` menghitung ketukan tab Rekor (7 kali, jeda maksimal 2 detik, minimal 100 `gachaPulls`), dengan Toast hitung mundur pada 3 ketukan terakhir. Status `secret_unlocked` ada di SharedPreferences, di luar katalog dan tabel `achievements`. Hadiahnya lagu dari `assets/music/secret/`, tanpa efek pada ekonomi game.

## Buff kampus berdasarkan lokasi

1. Fitur nonaktif pada instalasi baru. Pengguna menekan tombol aktifkan pada layar Main; Android meminta FINE dan COARSE bersama jika izin presisi belum diberikan.
2. Bila pemain setuju dan GPS menyala, `CampusLocationMonitor` meminta pembaruan dari `FusedLocationProviderClient` (Google Play services) dengan `LocationRequest` PRIORITY_HIGH_ACCURACY dan interval 10 detik; `LocationCallback` menerima fix. Tidak ada syarat jarak minimal: fix hanya segar selama 30 detik, jadi pemain yang diam pun harus terus menerima pembaruan. Bila Google Play services tidak tersedia atau gagal memulai pembaruan, monitor memakai `LocationManager` GPS_PROVIDER dengan interval yang sama dan tanpa syarat jarak. Fused dapat memberi fix dari GPS, Wi-Fi, atau seluler; semuanya melewati pemeriksaan yang sama. Saat pemantauan dimulai, `lastLocation` (Fused) atau `getLastKnownLocation` (LocationManager) langsung diperiksa, tetapi hanya dipakai bila masih segar menurut aturan 30 detik, karena lokasi terakhir bisa sudah lama. Pemantauan berhenti pada Activity.onStop; pilihan opt-in tetap tersimpan dan monitoring lanjut saat aplikasi kembali foreground.
3. Fix yang lebih tua dari 30 detik, tanpa akurasi, atau akurasi di atas 100 meter tidak memenuhi syarat. Tidak ada fix segar selama 30 detik, izin tidak tersedia, GPS mati, atau lokasi di luar batas membuat multiplier 1×.
4. Fix valid di dalam kotak area Indralaya atau Bukit Besar membuat multiplier aktif 2×. UI menampilkan area yang terdeteksi dan status buff. Fix valid di luar semua kotak menghasilkan `OutsideCampus(nearestCampus, distanceMeters)`: `CampusArea.distanceFrom()` memakai `Location.distanceTo` ke titik terdekat kotak (bukan pusatnya, karena kotak Indralaya ±3 km), lalu jaraknya dibulatkan ke atas per 100 m agar status (dan penyimpanan di `onCampusLocationStatusChanged`) tidak berubah pada setiap goyangan GPS. Panel kampus dan Peta Kampus menampilkannya lewat `campusHintText`/`formatDistance` ("800 m" atau "3,2 km" sesuai bahasa).
5. Pengali berlaku pada klik celengan dan pemasukan pasif produsen yang berjalan saat aplikasi foreground. Harga dan pengembalian gacha serta pemasukan offline tidak digandakan. Jika pemantauan dimatikan atau app ke background, multiplier kembali 1×.
6. Pengali tidak memberi bonus saldo terpisah dan tidak memiliki cooldown. totalEarned mencatat nilai setelah pengali.

Koordinat dan jarak hanya diproses lokal di memori; tidak ditulis ke database, log, atau jaringan. Pemeriksaan buff tidak memakai izin background location, backend, atau API key; Fused Location Provider tidak memerlukan API key. Geofence lokal bukan perlindungan anti-cheat.

## Peta Kampus

Materi Praktek 11 (Google Maps + GPS), dibangun di atas buff kampus.

1. **Kunci.** `app/build.gradle.kts` membaca `MAPS_API_KEY` dari `local.properties`. Nilainya disalin ke `manifestPlaceholders["MAPS_API_KEY"]` (meta-data `com.google.android.geo.API_KEY` di manifest) dan ke `BuildConfig.MAPS_CONFIGURED`. Gradle memberi peringatan bila kunci tidak berawalan `AIza`. Kunci ini memang tertanam di APK, jadi pembatasannya diatur di Google Cloud: paket `com.example.tabunganpintar` + SHA-1, dan hanya Maps SDK for Android.
2. **Navigasi.**
   - Tombol pin 48dp di panel kampus layar Main memanggil `MainActivity.showCampusMap()`. Fungsi ini mengganti isi `fragmentContainer` dengan `CampusMapFragment` dan `addToBackStack("campus_map")`, memakai animasi geser bila motion aktif. Panggilan kedua saat peta sudah terbuka diabaikan.
   - Back perangkat atau KEMBALI (`popBackStack()`) mengembalikan tab Main. Tab Main tetap tersorot selama peta terbuka.
   - `showFragment()` selalu menjalankan `popBackStack(null, POP_BACK_STACK_INCLUSIVE)` sebelum mengganti tab, sehingga peta dan detail item Shop sama-sama tertutup. Dengan begitu tab menjadi tujuan, bukan riwayat (pola Praktik 10). Ini juga menutup layar yang dipulihkan setelah rotasi atau ganti bahasa, karena `onCreate` selalu membuka tab setelah load.
   - Peta tetap berada di `MainActivity`, jadi tick, pemantauan lokasi, dan pengali 2× tidak berhenti saat peta terbuka.
3. **Peta.**
   - Bila `MAPS_CONFIGURED`, `SupportMapFragment.newInstance()` dipasang di `childFragmentManager` (dipakai ulang bila view dibuat ulang), lalu `getMapAsync`.
   - `onMapReady` menggambar satu `Polygon` dan satu marker per `UnsriCampusGeofence.areas`, sama dengan kotak yang dipakai `check()`. Kamera diatur ke `LatLngBounds` kedua kampus setelah wadah peta selesai layout (`doOnLayout`). Padding dibatasi seperempat sisi terpendek karena `newLatLngBounds` gagal bila padding melebihi ukuran peta.
   - Tombol kampus memindahkan kamera ke kotak masing-masing (`animateCamera`, atau `moveCamera` bila motion mati) dan membuka info window marker.
   - Tanpa kunci, peta tidak dibuat, tombol kampus nonaktif, dan layar menampilkan `campus_map_not_configured`.
4. **Status.** `collectSnapshot` memberi snapshot setiap detik. Teks status memakai kalimat lengkap `campusHintText()`; panel kampus di Main menampilkan versi dua baris (`campusStatusText()`) dan memakai kalimat lengkap itu untuk pembaca layar. Kotak dan marker berwarna emas (`HUE_YELLOW`) dan berubah hijau (`HUE_GREEN`, snippet "Buff 2× aktif di sini") di kampus pada `OnCampus`. Peta hanya diubah bila status, kampus aktif, atau titik posisi berubah.
5. **Privasi.**
   - Titik posisi memakai lapisan My Location dari Maps SDK. Lapisan ini hanya aktif bila buff kampus dinyalakan (opt-in yang sama) dan izin FINE atau COARSE ada; `SecurityException` ditangkap. Peta tidak pernah meminta izin, dan bila titik tidak tampil, petunjuk mengarahkan ke AKTIFKAN 2×.
   - Aplikasi tidak membaca, menampilkan, menyimpan, atau mengirim koordinat untuk peta. Tile peta diunduh Maps SDK dari Google untuk area yang tampil, termasuk sekitar posisi pemain bila tombol lokasi peta ditekan.

## Detail item Shop

Materi Praktek 10 (`newInstance` + `arguments`).

1. **Membuka.** Tekan lama sebuah baris di tab Usaha dideteksi oleh `GestureDetector` yang dipasang di RecyclerView (`addOnItemTouchListener`). Baris yang belum terjangkau disetel disabled, dan View disabled tidak menerima long click. Baris sendiri mengonsumsi long click (`setOnLongClickListener { true }`) agar tekan lama tidak ikut membeli. Pembaca layar mendapat aksi "Lihat detail" (`ViewCompat.addAccessibilityAction`).
2. **Arguments.** `MainActivity.showShopItemDetail(itemId, isUpgrade)` memasang `ShopItemDetailFragment.newInstance(itemId, isUpgrade)`. Fungsi ini mengisi `arguments` dengan `putString("item_id")` dan `putBoolean("is_upgrade")`, lalu `replace` + `addToBackStack("shop_detail")` dengan animasi yang sama seperti peta. Fragment membaca kembali `arguments` di `onViewCreated`; Bundle ini juga yang bertahan setelah rotasi atau ganti bahasa. Id yang tidak ada di katalog, atau game yang belum dimuat, langsung `popBackStack()`.
3. **Isi.** Disusun di atas `fragment_dynamic.xml` dengan helper `PixelUi`.
   - Usaha: jumlah dimiliki, pendapatan per unit dan total (sudah dengan pengali), bagian dari pendapatan otomatis (`NumberFormat.getPercentInstance` sesuai bahasa), harga berikutnya.
   - Upgrade: efek, harga, status.
   - `collectSnapshot` memperbarui nilai setiap detik; tombol BELI hanya diubah bila label, status aktif, atau warna aksennya berubah.
   - Ikon berdenyut 1,12× setiap pembelian. Panel kepala memakai `clipToPadding=false`, sehingga denyut (sekitar 4dp per sisi) tampil di padding 12dp dan tidak terpotong. Bagian pendapatan di bawah 0,1% tetapi lebih dari 0 ditulis "<0,1%".
   - BELI memanggil `buyProducer`/`buyUpgrade` yang sama dengan baris daftar; KEMBALI memanggil `popBackStack()`.
   - Warna aksen dibagi dengan baris lewat `producerAccent`/`upgradeAccent`.

## Bagikan Statistik (Activity kedua)

Materi Teori 4/Praktek 4.

1. **Intent eksplisit.** Tombol BAGIKAN STATISTIK di Rekor membuat `Intent(requireContext(), ShareStatsActivity::class.java)` dengan extras `EXTRA_BALANCE`, `EXTRA_TOTAL_EARNED`, `EXTRA_INCOME`, `EXTRA_TAPS`, `EXTRA_SPINS` (Long) dan `EXTRA_PLAYER_NAME` (nama Rekor Online terakhir, boleh kosong). Intent dijalankan lewat `shareLauncher`, yaitu `registerForActivityResult(StartActivityForResult())`.
2. **Kontrol input.**
   - Lima `CheckBox` (semua tercentang) menentukan baris yang dibagikan; bila tidak ada yang tercentang, BAGIKAN mati dan pesan tampil.
   - `Spinner` format angka diisi `ArrayAdapter.createFromResource(R.array.share_number_formats)` dengan layout item `item_spinner.xml` dan `item_spinner_dropdown.xml`. Posisi 0 memakai `formatMoney`, posisi 1 `formatCompactMoney`.
   - `EditText` nama opsional (maks 16) divalidasi `formValid()` dengan `OnlineRecordSection.NICKNAME_PATTERN`; pesan lewat `error` + `requestFocus()`.
   - Pratinjau diperbarui saat CheckBox, Spinner, atau teks berubah.
3. **Hasil.** BAGIKAN membuka chooser `ACTION_SEND` (`ActivityNotFoundException` ditangkap), lalu `setResult(RESULT_OK, Intent().putExtra(EXTRA_SHARED_LINES, n))` dan `finish()`. KEMBALI atau Back memberi `RESULT_CANCELED`. Rekor menampilkan Toast `plurals share_result_lines` saat `RESULT_OK`.
4. **Siklus hidup.** Selama layar ini terbuka, `MainActivity` berada di onStop: tick satu detik dan pemantauan lokasi berhenti (pengali 1×). Saat kembali, `accrue()` mengejar selisih waktu seperti pemasukan offline. Angka di layar adalah snapshot saat dibuka.

## Notifikasi FCM

Materi Teori 11, bersifat opsional.

1. **Build.** `app/build.gradle.kts` memasang plugin `com.google.gms.google-services` hanya bila `app/google-services.json` ada (berkas diabaikan Git), dan `BuildConfig.FCM_CONFIGURED` mengikuti keberadaannya. Dependensi `firebase-bom` 34.18.0 + `firebase-messaging` selalu ikut, tetapi tanpa berkas itu `FirebaseApp` tidak terinisialisasi. `GameNotifications.isAvailable` memeriksa kedua hal itu sebelum memanggil API Firebase.
2. **Opt-in.**
   - Manifest mematikan auto-init (`firebase_messaging_auto_init_enabled=false`), sehingga token tidak dibuat sebelum pemain menyalakan sakelar.
   - Menyalakan sakelar di Rekor meminta `POST_NOTIFICATIONS` (Android 13+, launcher `RequestPermission`; bila ditolak, sakelar kembali mati), lalu `GameNotifications.enable`: auto-init aktif, `subscribeToTopic("pengumuman")`, dan `getToken`.
   - Mematikan sakelar memanggil `disable`: auto-init mati, `unsubscribeFromTopic`, lalu `deleteToken`.
   - Token ditampilkan terpotong dengan tombol SALIN TOKEN (ClipboardManager) untuk "Send test message" ke satu perangkat di Firebase console. Pemain tidak perlu memberikan token ke siapa pun; pesan ke topik sampai ke semua perangkat yang menyalakan sakelar.
   - Di bawah token tampil status topik dari hasil Task `subscribeToTopic` (`GameNotifications.checkTopic`): "mendaftar…", "terdaftar", atau "gagal".
     - Saat Rekor dibuka lagi dengan sakelar aktif, `subscribeToTopic` dipanggil ulang; panggilan ini idempoten, karena FCM tidak menyediakan API untuk membaca status langganan.
     - Pesan ke topik bisa belum sampai sebelum status "terdaftar".
     - Saat offline, status bisa tetap "mendaftar…" sampai internet kembali.
   - Di bawahnya tampil rekomendasi baterai. Sebagian HP (teramati di itel OS) membekukan aplikasi setelah layar lama terkunci, sehingga pengumuman baru tampil saat game dibuka.
     - Bila `PowerManager.isIgnoringBatteryOptimizations(packageName)` bernilai false, keterangan emas menjelaskan langkah Info aplikasi → Baterai → Tanpa batasan, dengan tombol BUKA INFO APLIKASI (Intent implisit `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` dengan URI `package:`; `ActivityNotFoundException` menampilkan Toast berisi jalur manual).
     - Bila true (Android memasukkan aplikasi "Tanpa batasan" ke daftar pengecualian optimasi baterai), keterangan hijau menggantikan rekomendasi dan tombol disembunyikan.
     - Status dibaca ulang di `onResume`, jadi berubah setelah pemain kembali dari pengaturan. Aplikasi tidak meminta izin `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`; pemain mengubahnya sendiri.
3. **Menerima.**
   - `GameMessagingService.onMessageReceived` mengabaikan pesan bila sakelar mati. Judul diambil dari data `judul` atau `notification.title`; isi dari data `isi` atau `notification.body`.
   - `GameNotifications.show` membuat `NotificationCompat` di channel `pengumuman` (dibuat di `TabunganPintarApp`) dengan ikon `ic_notifikasi`. Sebelumnya izin dan `areNotificationsEnabled` diperiksa.
   - `PendingIntent` (`FLAG_IMMUTABLE`) membawa Intent eksplisit ke `MainActivity` dengan extra `tab`. `MainActivity` membacanya di `onCreate` (setelah game dimuat) atau `onNewIntent` (`singleTask`), lalu membuka tab `main`/`shop`/`rekor`/`gacha` (`judi` tetap diterima).
   - Notification message yang tiba saat aplikasi di background ditampilkan oleh SDK sendiri memakai meta-data ikon, warna, dan channel bawaan; data `tab` tetap terbawa sebagai extra Intent peluncur.
4. **Privasi.**
   - `onNewToken` hanya mencatat bahwa token baru diterima (debug), tanpa nilainya.
   - Token tidak dikirim ke Supabase atau server lain dan tidak disimpan di mana pun; server hanya mengirim ke topik.
   - Kunci service account tidak ada di repo atau APK (lihat Pengumuman harian).
   - Backup mengecualikan `com.google.android.gms.appid.xml`.
   - Notifikasi hanya berisi judul, isi, dan nama tab.
5. **API materi.** `getToken`, `deleteToken`, dan `onNewToken` ditandai deprecated di firebase-messaging 25.x (pengganti: `register()`, `unregister()`, `onRegistered()`). API materi dipertahankan dengan `@Suppress` dan komentar.
6. **Pengumuman harian (server, Teori 11 "Cara 2").** Aplikasi tidak berubah; pesan ditangani jalur data message di langkah 3.
   - `pg_cron` di proyek Supabase Rekor Online menjalankan job `pengumuman-harian` pada `0 5 * * *` (05:00 UTC = 12:00 WIB), dari migrasi `supabase/migrations/20261205171156_pengumuman_harian.sql`.
   - Job memanggil `net.http_post` (`pg_net`) ke Edge Function `kirim-pengumuman` dengan body `judul` "Piggy bank merindukanmu! T__T", `isi`, dan `tab` = `main`. URL proyek dan header `x-pengumuman-secret` dibaca dari Vault (`project_url`, `pengumuman_secret`), jadi migrasi tidak memuat rahasia.
   - Fungsi (`supabase/functions/kirim-pengumuman/index.ts`, dideploy dengan verifikasi JWT mati) menolak pemanggil tanpa secret yang cocok dengan `PENGUMUMAN_SECRET` (401). Ia lalu memvalidasi judul ≤ 60, isi ≤ 200, dan tab dari daftar empat tab.
   - Fungsi membaca kunci service account dari secret `FCM_SERVICE_ACCOUNT`, menandatangani JWT RS256 dengan Web Crypto, dan menukarnya di `oauth2.googleapis.com/token` (scope `firebase.messaging`).
   - Fungsi lalu mengirim `POST https://fcm.googleapis.com/v1/projects/<project_id>/messages:send` ke topik `pengumuman` dengan `data` saja, `android.priority` HIGH, dan TTL 6 jam agar pengumuman tidak tampil terlambat. Respons hanya memuat `name` pesan; log tidak mencetak token atau kunci.
   - Hasil panggilan `pg_net` tersimpan 6 jam di `net._http_response` untuk diperiksa.

## Koin bonus dan buff (Main)

Atas permintaan pengguna (6 Des 2026), tombol KEJAR KOIN di Main diganti dengan koin bonus yang muncul sendiri, mirip "koin langka" di game clicker. Nama dan angka buff milik game sendiri.

1. **Kemunculan.** `GameFragment` memasang Runnable `spawnCoin` di `onResume` dan melepasnya di `onPause`/`onDestroyView`. Runnable itu tetap jalan saat gerak mati, karena koin adalah bagian permainan.
   - Koin muncul setiap 4–5 detik acak, maksimal 2 koin sekaligus. Tiap koin hilang setelah 4 detik dan berkedip pada detik terakhir.
   - Koin ditambahkan ke `bonusCoinLayer`, FrameLayout penuh di atas `piggyStage` dan di atas pelat KETUK. Lapisan itu sendiri tidak menerima sentuhan.
   - Posisi acak (8 percobaan) menghindari badan dan kepala celengan, chip buff, label combo yang sedang tampil, dan koin lain.
2. **Jenis** (`BonusCoinKind`, digambar oleh `BonusCoinView`: sprite `COIN0`–`COIN3` berputar dan memantul; diam bila gerak mati). Setiap koin memiliki garis luar gelap satu sel dan bayangan keras berwarna seni tetap, sehingga terlihat jelas di atas tumpukan koin emas celengan dan di kedua tema.
   - **Biasa** (44dp, perak): membayar `bonusCoinReward` (5× nilai ketukan, termasuk buff kampus) lewat `MainActivity.collectBonusCoin()`.
   - **Emas** (60dp, kira-kira 1 dari 5): koin lebih terang dengan halo emas ber-dither yang berdenyut dan kilau mengorbit. `MainActivity.collectGoldenCoin()` mengundi rata satu dari tiga buff (`GoldenBuff`):
     - **LEMBUR**: nilai ketukan celengan ×10 selama 15 detik, termasuk bonus combo;
     - **GAJIAN**: pemasukan otomatis ×6 selama 30 detik;
     - **REZEKI NOMPLOK**: langsung `windfallReward`, yaitu 150 detik pemasukan otomatis atau minimal 50× nilai ketukan (buff kampus ikut).
   - **Hujan Koin** (60dp, cyan): membuka Kejar Koin (`showCoinRush()`). Syarat muncul: peluang 1/20, sudah ≥30 detik sejak Activity dibuat, ≥2 menit sejak Hujan Koin terakhir, dan `canOpenCoinRush()` benar. Waktu sesi dan waktu Hujan Koin terakhir disimpan di `MainActivity`, karena fragment Main dibuat ulang setiap kembali dari back stack.
3. **Pengali.** `incomeMultiplier` tetap hanya pengali kampus. Karena itu gacha, Kejar Koin, Shop, Statistik, Bagikan Statistik, dan pencapaian buff kampus tidak ikut naik. `MainActivity` menyimpan `tapBoostUntil`/`passiveBoostUntil` dan menurunkan dua pengali:
   - `tapMultiplier` (kampus × LEMBUR) untuk `tapWork` → `IncrementalGame.click`, label pelat KETUK, dan angka "+Rp";
   - `passiveMultiplier` (kampus × GAJIAN) untuk `tick`, `accrueBeforeAction`, akrual saat status kampus berubah, dan laju HUD (`GameSnapshot.currentIncomePerSecond`; `passiveIncomePerSecond` di snapshot tetap tanpa buff).
4. **Batas waktu.** `expireBoosts(now)` dipanggil sebelum setiap akrual. GAJIAN yang baru habis dibayar dulu sampai tepat `passiveBoostUntil` dengan ×6, baru dihapus. Ambil koin emas yang sama lagi mengulang durasinya dari awal.
5. **Background dan offline.** `onStop` mengakru sampai saat itu dengan pengali aktif, lalu menghapus kedua buff. Jeda saat aplikasi di background dan pemasukan offline (load awal ×1) tidak pernah dikali buff.
6. **Penyimpanan.** Buff tidak disimpan ke Room atau SharedPreferences dan tidak dikirim ke mana pun. Koin bonus menambah saldo dan `totalEarned` tanpa menambah `manualClicks`.
7. **Umpan balik.**
   - Koin biasa: semburan koin, kilau, "+Rp", `Sfx.BUY`.
   - Koin emas: kilatan emas, sinar, gelombang, konfeti, nama buff dan rinciannya, dan `Sfx.WIN`. Bila gerak mati, Toast menggantikan efek. Bila TalkBack aktif (`isTouchExplorationEnabled`), Toast juga tampil agar dibacakan; `announceForAccessibility` tidak dipakai karena sudah deprecated.
   - Hujan Koin: gelombang cyan, hujan koin, "HUJAN KOIN!", `Sfx.MILESTONE`.
   - Chip LEMBUR (oranye, petir) dan GAJIAN (hijau, panah naik) memakai `view_buff_chip.xml` dengan `PixelMeterView` sisa waktu. Chip diperbarui setiap 250 ms selama buff berjalan.

## Kejar Koin (Praktek 5)

Studi kasus "Tap the Target" sebagai mini-game. Sejak 6 Des 2026 tidak ada lagi tombol: pemain membukanya dengan mengetuk koin langka Hujan Koin di Main (lihat Koin bonus dan buff). `GameFragment` memanggil `MainActivity.showCoinRush()` (`canOpenCoinRush`/`push`, entri back stack `coin_rush`). Kesepuluh ketentuan materi tidak berubah; sejak 6 Des nilai koin dinaikkan ke 10× ketukan dan tampilannya dipoles. Back, KELUAR, atau berpindah tab menutupnya.

1. **Layout.** `fragment_coin_rush.xml` adalah satu FrameLayout. Urutan anaknya sama dengan urutan lapisan:
   1. `ImageView` latar (`centerCrop`). Tiap ronde memilih acak dari `bg_coin_rush`, `bg_coin_rush_dusk`, dan `bg_coin_rush_aurora` (gradien bertema siang/malam), tidak sama dengan ronde sebelumnya. Ini opsional materi "pola latar berbeda", tetap satu ImageView, dan latar baru memudar masuk;
   2. `RushSkyView`: bintang pixel berkelip, tujuh koin samar yang jatuh pelan, dan siluet kota berjendela di bawah;
   3. baris HUD ronde (KOIN dengan ikon koin, WAKTU, JEDA) di atas bilah pixel `rush_hud`;
   4. bilah waktu (`PixelMeterView`, 15 segmen): emas, oranye pada ≤10 detik, merah pada ≤5 detik;
   5. area main (`rushPlayArea`) berisi koin dan teks "+Rp". Koinnya `PixelSpriteView` dengan `RushHaloView` di belakangnya, dalam `FrameLayout` yang dapat diklik;
   6. angka hitung mundur (`tvRushCountdown`, live region);
   7. overlay MULAI, JEDA, dan WAKTU HABIS! (panel berbingkai di atas scrim `rush_scrim`).
2. **Ronde.** `CoinRushFragment` memakai fase `READY`/`COUNTDOWN`/`PLAYING`/`PAUSED`/`OVER`:
   - `startGame()` (seperti `mulaiPermainan()`) mengatur ulang skor, ukuran koin 72dp, dan waktu 30 detik, memilih latar, menyembunyikan overlay, lalu memulai hitung mundur;
   - hitung mundur 3, 2, 1 (600 ms per angka, `Sfx.REEL_STOP`), lalu MULAI! (`Sfx.COMBO`, gelombang hijau). Saat MULAI!, `play()` menempatkan koin setelah area main terukur (`post`) dan memulai `CountDownTimer(…, 100)`;
   - `placeTarget()` mengisi `target.x`/`target.y` secara acak di area main, menghindari posisi lama. Koin muncul dengan skala memantul, dan cincin 12 lampu `RushHaloView` mulai padam selama 1,5 detik (emas → oranye → merah);
   - koin yang diketuk menambah skor, berbunyi `Sfx.BUY` dengan nada yang naik tiap koin beruntun (sampai 15), bergetar ringan, memercikkan koin dan kilau (FxLayer), lalu pindah. `moveUntapped` memindahkannya bila tidak diketuk dalam 1,5 detik, dengan kepulan abu dan beruntun kembali nol;
   - tiap 5 koin koin mengecil 8dp (min. 40dp), dan LEVEL n muncul dengan gelombang oranye dan `Sfx.COMBO`. Dengan animasi aktif koin berputar empat frame (`COIN0`–`COIN3`);
   - pada 5 detik terakhir WAKTU merah, berdenyut, dan berdetak tiap detik;
   - JEDA dan `onPause` (juga selama hitung mundur) membatalkan timer, menyimpan sisa waktu, dan menyembunyikan koin. LANJUTKAN menjalankan hitung mundur lagi lalu timer baru dari sisa waktu; ULANGI memulai ronde baru;
   - `onFinish` menampilkan overlay WAKTU HABIS! (animasi alpha dan panel memantul), menonaktifkan JEDA, dan menyimpan rekor bila skor lebih tinggi. Jumlah koin dan Rupiah bergulir naik selama 0,7 detik. Bunyinya `Sfx.WIN` untuk rekor, `Sfx.UPGRADE` bila ada koin, dan `Sfx.LOSE` bila nol. REKOR BARU! tampil setelah angka selesai, dengan sinar, konfeti, dan hujan koin.
3. **Hadiah.** Setiap koin memanggil `MainActivity.collectRushCoin()` di `lifecycleScope` Activity, sehingga koin tetap dibayar dan disimpan bila pemain keluar seketika. Hadiahnya `IncrementalGame.coinRushReward` = 10× `clickReward` (`COIN_RUSH_CLICKS`; upgrade ketukan dan buff kampus ikut), ditambahkan ke saldo dan total terkumpul tanpa menambah `manualClicks`. Koin biasa di Main memakai `bonusCoinReward` (5×). Teks "+Rp…" muncul di posisi koin: memantul naik lalu memudar, atau tampil sesaat bila animasi mati.
4. **Rekor dan aturan.** Rekor koin per ronde ada di `GamePreferences.coinRushBest()` (SharedPreferences). Overlay MULAI menampilkan koin emas berputar (`BonusCoinView`, hiasan), aturan, "1 KOIN = Rp…" dengan "nilai ketukan ×10", dan rekor. Nilainya diperbarui dari `gameSnapshots` selama belum mulai.
5. **Gerak mati.** Langit, cahaya koin, dan bilah waktu tampil diam. Cincin lampu, putaran koin, efek FX, denyut, dan angka bergulir tidak tampil, dan overlay langsung muncul. Hitung mundur dan bunyi tetap ada.
6. **Aksesibilitas.** Koin memiliki `contentDescription`; lapisan hias disembunyikan dari pembaca layar. Hitung mundur dibacakan lewat live region. Judul overlay ditandai sebagai heading, dan tiap overlay memiliki pane title yang diumumkan pembaca layar saat tampil.

Rotasi atau ganti bahasa menutup layar ini (back stack dibersihkan saat Activity dibuat ulang), jadi ronde tidak dipulihkan; koin yang sudah diambil tetap tersimpan.

## Pencapaian (Praktek 13)

Studi kasus Kamus diterapkan pada pencapaian. Layar dibuka dari Rekor → BUKA PENCAPAIAN lewat `MainActivity.showAchievements()` (`canPush`/`push`, entri back stack `achievements`); Back, KEMBALI, atau berpindah tab menutupnya.

1. **Katalog.** `Achievements.kt` berisi 15 `AchievementSpec` (id tetap, judul/deskripsi di string resource, sprite, target, dan fungsi progres dari `GameSnapshot`):
   - ketukan 100/1.000/10.000 (`manualClicks`);
   - unit usaha 1/25/100 dan satu dari setiap jenis (`producerCounts`);
   - upgrade pertama dan semua upgrade (`IncrementalGame.isUpgradeOwned`);
   - total terkumpul Rp1 juta/miliar/triliun (`totalEarned`) dan saldo Rp100 juta sekaligus;
   - pet Legendaris (id `jackpot`, event, `eventOnly`);
   - buff kampus (`incomeMultiplier ≥ 2`).
2. **Data.** `AchievementEntity` (tabel `achievements`: `id` teks dari katalog, `sortOrder`, `title` dalam bahasa aktif, `unlockedAtMillis` null saat terkunci) dan `AchievementDao`:
   - `insertMissing` (`@Insert(onConflict = IGNORE)`) + `updateText` (`@Query UPDATE`) dalam `@Transaction sync()`: menambah butir baru dan mengganti judul ke bahasa aktif tanpa menyentuh waktu terbuka;
   - `unlock(id, at)` — `UPDATE … WHERE unlockedAtMillis IS NULL`, mengembalikan 1 hanya untuk panggilan yang benar-benar membuka;
   - `observeAll(): Flow<List<…>>` diurutkan `sortOrder`;
   - `search(pattern)` `suspend` dengan `title LIKE :pattern ESCAPE '\'`; `AchievementRepository.search` meng-escape `\`, `%`, dan `_` lalu membungkusnya `%…%`.
3. **Membuka.** `MainActivity`:
   - setelah layar pertama tampil, `syncAchievements()` menulis katalog (judul dari `getString`, sehingga pergantian bahasa ikut menyinkronkan), memuat id yang terbuka, lalu membuka diam-diam butir yang sudah dicapai save lama dengan satu Toast (plurals);
   - `checkAchievements()` berjalan di `updateHud`, sesudah tahanan HUD gacha, sehingga pencapaian tidak membocorkan hasil tarikan. Butir baru langsung ditandai di memori, ditulis ke Room, lalu `celebrateAchievements()` menampilkan Toast, `Sfx.MILESTONE`, dan (bila animasi aktif) cincin, konfeti, serta teks PENCAPAIAN!;
   - pencapaian pet Legendaris (id `jackpot`) dibuka di `pullGacha` (`unlockEventAchievement`), tetapi perayaannya ditahan sampai animasi gacha ditutup.
4. **Layar.** `AchievementsFragment` memakai `fragment_achievements.xml`:
   - **Ringkasan:** "N dari 15 terbuka" dari Flow.
   - **Cari:** `doAfterTextChanged` menjalankan `search()` di `viewLifecycleOwner.lifecycleScope`; kolom kosong menampilkan semua.
   - **Toolbar (Praktek 2):** baris pertama adalah LinearLayout dengan `ImageButton` kembali (`ic_back_pixel`) dan judul ber-`layout_weight="1"`. Baris kedua berisi ringkasan ber-`layout_weight="1"` dan `ImageButton` DAFTAR/GRID (`ic_list_pixel`, `ic_grid_pixel`). Pilihan aktif ditandai `isSelected`, yang juga dibacakan TalkBack.
   - **Daftar/grid (Teori 8):** tombol DAFTAR/GRID mengganti `LinearLayoutManager` dengan `GridLayoutManager(context, 3)` dan memasang ulang adapter yang sama (`AchievementAdapter.grid` memilih tipe view), sehingga semua holder dibuat ulang tanpa `notifyDataSetChanged`. Sel grid (`item_achievement_grid.xml`) adalah kartu vertikal tanpa deskripsi, dengan tanggal pendek atau progres ringkas. Pilihan disimpan di `GamePreferences.achievementsGrid()`.
   - **Masuk:** dengan gerak aktif, baris naik bergiliran (`row_enter`, seperti Shop), juga setelah ganti daftar/grid. Lencana yang terbuka melompat sekali per layar. Hasil cari kosong menampilkan bintang redup di atas pesannya.
   - **Daftar:** RecyclerView + `AchievementAdapter` (`ListAdapter` + `DiffUtil`, baris `item_achievement.xml`). `observeAll()` di-collect dengan `repeatOnLifecycle(STARTED)`, dan setiap emisi menjalankan ulang pencarian aktif. Baris terbuka menampilkan sprite pencapaian, TERBUKA emas, dan waktu terbuka (`DateFormat` sesuai bahasa). Baris terkunci menampilkan gembok redup dan progres "x / y" dengan `PixelMeterView`, diperbarui lewat payload dari `gameSnapshots`.
5. **Rekor.** Bagian PENCAPAIAN (oranye) menampilkan "terbuka/total" dari `observeAll()` dan tombol BUKA PENCAPAIAN.

Pencapaian tidak memberi hadiah, tidak mengubah ekonomi atau `incremental_state`, dan tidak dikirim ke Supabase.

## Aturan incremental dan gacha

- Saldo awal Rp500.000; klik memberi Rp15.000. Kerja Ganda menggandakan klik, Celengan Baja meningkatkan hasil 50%, Koin Keberuntungan menambah Rp10.000 per klik.
- Lima belas produsen memiliki biaya dasar yang dipangkas 20% dari rancangan awal; harga usaha sejenis naik 10% majemuk. Kasir 24 Jam menambah pendapatan produsen 25%, Kartu Diskon Grosir mengurangi harga 15%, dan Autotap Kucing menambah pemasukan setara klik dasar setiap 10 detik.
- Pendapatan offline dihitung paling lama delapan jam (sepuluh jam dengan Mesin Waktu DIY) pada pengali lokasi 1×.
- Gacha Pet (pengganti meja judi sejak 8 Desember 2026, aturan di `Pets.kt`):
  - Rp5 juta per tarikan dari saldo virtual; tarikan 1× pertama gratis. Tiket Gacha 10× membuka tarikan 10× (Rp50 juta).
  - Peluang Biasa/Langka/Epik/Legendaris 60/27/10/3; Jimat Keberuntungan mengubahnya menjadi 57/27/10/6. Legendaris pasti keluar paling lambat pada tarikan ke-40 sejak Legendaris terakhir. Peluang dan sisa tarikan tampil di layar.
  - Lima pet: Kapas (kelinci, Biasa), Mizu (ubur-ubur, Langka), Lili (ngengat bulan, Langka), Sora (burung hantu, Epik), Zamrud (naga, Legendaris). Bonus pendamping: Kapas ketukan +10%; Mizu usaha +5%; Lili keduanya +5%; Sora keduanya +10%; Zamrud keduanya +25%. Bonus juga berlaku untuk pemasukan offline.
  - Salinan ke-3 membuka wujud manusia (foto profil 1:1) dan menggandakan bonus. Mulai salinan ke-4, 25% harga tarikan dikembalikan (50% dengan Asuransi Duplikat). Pengembalian tidak menambah `totalEarned`.
  - Hasil dibayar, diundi, dan disimpan (`saveGacha`, satu `@Transaction`) sebelum animasi. Warna kapsul tidak pernah melebihi kelangkaan hasil sebenarnya, jadi tidak ada near-miss palsu.
- Koin bonus biasa di Main membayar 5× nilai ketukan. Koin emas memberi LEMBUR (ketukan ×10, 15 detik), GAJIAN (pemasukan otomatis ×6, 30 detik), atau REZEKI NOMPLOK (150 detik pemasukan, minimal 50× ketukan). Buff tidak berlaku untuk gacha, Kejar Koin, atau pemasukan offline, dan tidak disimpan.
- Tidak ada pembayaran atau transaksi uang sungguhan. Akun dan backend hanya dipakai untuk Rekor Online.

## Room dan migrasi

Database versi 1 menyimpan sesi/bulan prototipe edukatif. Migrasi 1→2 mempertahankan tabel tersebut dan membuat incremental_state serta producer_counts. Migrasi 2→3 menambahkan kolom lastLocationBonusAtMillis. Migrasi 3→4 menambahkan tujuh flag boolean untuk upgrade baru dengan nilai default false. Migrasi 4→6 hanya menjalankan `CREATE TABLE IF NOT EXISTS achievements (…)` untuk Pencapaian. Versi 5 hanya ada di build uji Target Tabungan yang tidak dirilis; migrasi 5→6 menghapus tabel `savings_goals`-nya lalu membuat `achievements`. Migrasi 6→7 menambah kolom `gachaPulls`, `gachaSpent`, `pullsSinceLegendary`, dan `activePet` pada `incremental_state` serta tabel `pets(petId, copies)`; kolom `gamble*` lama tetap ada tanpa dipakai. SQL `CREATE TABLE` sama persis dengan SQL yang dibuat Room di `GameDatabase_Impl` (hasil KSP), karena Room memvalidasi skema saat database dibuka. Kolom bonus lama tetap dipertahankan demi kompatibilitas. Katalog tidak mengubah ID empat usaha pertama; item baru disimpan memakai ID masing-masing. Rantai migrasi sudah terdaftar di Room, tetapi belum diuji dengan database lama berisi data.

**Flow.** Simpan dan muat tetap memakai fungsi `suspend`. Untuk pengamatan, `GameDao` punya dua query yang mengembalikan `Flow`: `observeIncrementalState()` (baris `incremental_state` id 1) dan `observeProducerUnitTotal()` (`SUM(count)` dari `producer_counts`). `GameRepository.observeSavedProgress()` menggabungkan keduanya dengan `combine` dan `distinctUntilChanged` menjadi `SavedProgress` (saldo, total unit, waktu simpan). Room memancarkan nilai baru setelah setiap transaksi tulis ke tabel itu. `StatsFragment` mengumpulkannya dengan `viewLifecycleOwner.lifecycleScope` + `repeatOnLifecycle(STARTED)`, sehingga DATA TERSIMPAN berubah sendiri setiap kali `MainActivity` menyimpan (setiap aksi dan setiap 5 detik saat ada pemasukan pasif). Nilai ini sengaja berbeda dari HUD, yang membaca state di memori. Pengamatan ini tidak mengubah skema.

**Loop tick.** Loop tick satu detik diluncurkan sekali di `MainActivity.onCreate` dengan `repeatOnLifecycle(STARTED)`. Sebelumnya loop diluncurkan di `onStart`, sehingga setiap siklus stop/start menambah loop baru (lint `RepeatOnLifecycleWrongUsage`).

## Rekor Online

Papan peringkat kasual yang opsional. Langkah penyiapan dan pemeriksaan manual ada di [Rekor Online](android-online-leaderboard.md).

1. **Konfigurasi.** `app/build.gradle.kts` membaca `SUPABASE_URL` dan `SUPABASE_PUBLISHABLE_KEY` dari `local.properties` ke `BuildConfig`. Build gagal bila kunci diawali `sb_secret_` atau berupa JWT ber-role `service_role`. Bila salah satu kosong, `OnlineServices.isConfigured` bernilai false: bagian REKOR ONLINE hanya menampilkan "belum aktif", dan tidak ada klien jaringan yang dibuat.
2. **Klien.** Keduanya dibuat lazily saat layar Rekor pertama kali dibuka:
   - `supabase` memasang plugin Auth saja: PKCE, scheme `tabunganpintar`, host `auth`, log level WARNING. Engine Ktor Android diatur sendiri: connect timeout 10 detik, read timeout 15 detik (bawaan 100 detik), dan header `Connection: close` agar permintaan Auth tidak memakai koneksi lama yang mungkin sudah mati. Request timeout supabase-kt dinaikkan ke 20 detik karena daftar dan reset menunggu server mengirim email.
   - `leaderboardApi` adalah Retrofit dengan `GsonConverterFactory`. Interceptor OkHttp menambahkan header `apikey`. Publishable key hanya dikirim di `apikey`; legacy anon key (JWT) juga dikirim sebagai `Authorization` untuk permintaan anonim. Permintaan milik akun memakai `Authorization: Bearer <access token>`. Interceptor yang sama membuang koneksi menganggur di pool bila permintaan terakhir lebih dari 15 detik yang lalu. Tujuannya mencegah koneksi HTTP/2 yang mati saat aplikasi di background dipakai ulang sampai read timeout (gejala yang terlihat pada percobaan 5 Des).
   - Khusus build debug (`BuildConfig.DEBUG`), `HttpLoggingInterceptor` (`logging-interceptor` 4.12.0, sama dengan OkHttp milik Retrofit 3.0.0) dipasang setelah interceptor `apikey` dengan level BODY. Logcat bertag `OkHttp` lalu menampilkan `--> GET .../rest/v1/leaderboard_entries` dan `<-- 200`, sesuai cara pemeriksaan di Praktek 8–9. Header `apikey` dan `Authorization` diredaksi menjadi `██`. Body papan hanya berisi `user_id`, `nickname`, dan `total_earned`. Build rilis tidak memasang logging.
3. **Papan.** `OnlineLeaderboard.top()` menjalankan `GET /rest/v1/leaderboard_entries?select=user_id,nickname,total_earned&order=total_earned.desc,updated_at.asc&limit=100`. UI menampilkan 10 baris dan tombol LIHAT SEMUA. Baris milik akun yang masuk diberi tanda (KAMU). `user_id` hanya dipakai untuk penanda itu dan tidak ditampilkan.
   - Baris ditampilkan dengan `RecyclerView` + `LinearLayoutManager` dan `LeaderboardAdapter` (`ListAdapter` + `DiffUtil`; item sama bila `user_id` sama). `LeaderboardAdapter.RowHolder` memakai baris tabel yang sama dengan Statistik (`makeTableRow()` di `StatsScreen.kt`), lalu mengatur ulang label, nilai, warna (cyan untuk baris sendiri), dan garis selang-seling setiap kali bind.
   - Layar Rekor adalah satu `ScrollView`, jadi RecyclerView ini tidak menggulir sendiri (`isNestedScrollingEnabled = false`). Tingginya mengikuti jumlah baris (10, atau sampai 100 setelah LIHAT SEMUA) dan ikut tergulir bersama halaman. Akibatnya semua baris yang tampil dibuat sekaligus; untuk paling banyak 100 baris hal ini dapat diterima. Change animation dimatikan, dan item animator dilepas bila animasi game mati.
   - Selama papan dimuat, `ProgressBar` kecil berwarna emas tampil di samping teks status.
   - **ViewModel (langkah lanjutan Praktek 10, pola Repository + ViewModel Praktek 8).**
     - `online/LeaderboardViewModel.kt` menyimpan `BoardState` dalam `StateFlow`: baris, sedang memuat, pesan gagal (id string, sehingga ganti bahasa membaca ulang teksnya), dan LIHAT SEMUA.
     - `StatsFragment` mengambilnya dengan `activityViewModels()`. ViewModel milik Fragment akan ikut hilang karena tab berganti lewat `replace`.
     - `OnlineRecordSection` hanya menggambar state itu (di-collect dengan `repeatOnLifecycle(STARTED)`) dan meneruskan aksi: `refreshIfStale`, `refresh`, `toggleExpanded`.
     - Pemuatan berjalan di `viewModelScope`, jadi tetap selesai bila pemain meninggalkan Rekor. Papan dimuat ulang saat Rekor dibuka bila lebih tua dari 30 detik, saat MUAT ULANG/COBA LAGI, dan setelah KIRIM REKOR/HAPUS; pemuatan yang sedang berjalan dibatalkan dulu.
     - Rotasi, ganti bahasa, dan ganti tema membuat ulang Activity tanpa memuat ulang papan. `OnlineLeaderboard` kini repository tanpa state; cache 30 detiknya dipindah ke ViewModel.
4. **Kirim, baca, dan hapus baris sendiri.**
   - Kirim: `POST` dengan `Prefer: resolution=merge-duplicates` dan `on_conflict=user_id`. Isinya `user_id`, `nickname`, dan snapshot `totalEarned` dari state game di memori.
   - Baca baris sendiri: `GET ...&user_id=eq.<id>`.
   - Hapus: `DELETE ...?user_id=eq.<id>` dengan `Prefer: return=representation`, sehingga baris kosong berarti tidak ada yang terhapus.
   - Jawaban 401 memicu satu kali `refreshCurrentSession()` lalu permintaan diulang.
   - Sebelum mengirim, klien juga memeriksa `emailConfirmedAt`.
5. **Akun.** `OnlineAccount` memanggil Supabase Auth:
   - `signUpWith(Email)` dengan redirect `tabunganpintar://auth/confirm`.
   - `signInWith(Email)`.
   - `resetPasswordForEmail` dengan redirect `tabunganpintar://auth/reset`.
   - `updateUser { password }`.
   - `signOut()`; tanpa koneksi, `clearSession()` tetap mengeluarkan akun secara lokal.

   **Sesi (Praktik 6).** `online/SessionManager.kt` adalah satu-satunya tempat baca-tulis sesi.
   - Berkas `tabungan_pintar_session` menyimpan `ingat_saya` (CheckBox di dialog MASUK, bawaan tercentang) dan `waktu_login`. `saveLogin` dipanggil hanya setelah login berhasil, baik dari dialog maupun tautan konfirmasi/pemulihan. Tautan memakai pilihan Ingat saya terakhir.
   - Kartu PROFIL (`OnlineRecordSection.addProfile`) membaca `SessionManager.profile`: sapaan pagi/siang/sore/malam dari jam HP, nama (nama terkirim → nama terakhir → bagian depan email), email dari sesi Supabase, waktu masuk (lokal, atau `lastSignInAt` untuk login lama), dan Ingat saya.
   - KELUAR menjalankan `OnlineAccount.signOut()` lalu `SessionManager.clear` (logout penuh).
   - `TabunganPintarApp` memanggil `forgetUnlessRemembered`. Bila login terakhir tanpa Ingat saya, fungsi ini menunggu `auth.awaitInitialization()` lalu `auth.clearSession()` (lokal, tanpa jaringan). Selama itu `SessionManager.status()` menahan status di `Initializing` (layar menampilkan "memeriksa sesi"), dan penukaran kode tautan email menunggu `awaitReady()` agar login baru tidak ikut terhapus. Pemain yang tidak login atau mencentang Ingat saya tidak membuat klien Supabase saat start.
   - Sandi tidak disimpan, dan email tidak disalin ke berkas sesi.
   - Dialog akun memakai `ImageButton` bermata pixel (`ic_eye_pixel`/`ic_eye_off_pixel`) untuk menukar `transformationMethod` kedua kolom password.
   - Tata letak dialog akun adalah ConstraintLayout, mengikuti studi kasus login Praktek 2. Tiap kolom memakai `layout_constraintTop_toBottomOf` kolom di atasnya dengan lebar `0dp`, dan tombol mata diratakan ke atas/bawah kolom password. `Group` `accountPasswordRow` menyembunyikan kolom password dan tombol mata sekaligus pada mode lupa password. Kolom yang `GONE` menyusut menjadi titik, sehingga kolom berikutnya naik tanpa celah.

   Sesi Supabase (token) disimpan library di `com.example.tabunganpintar_preferences.xml`, dimuat saat klien dibuat, dan disegarkan otomatis selama aplikasi di foreground. Berkas itu dikecualikan di `backup_rules.xml` dan `data_extraction_rules.xml`.
6. **Deep link.**
   - `MainActivity` (`singleTask`) menerima `tabunganpintar://auth/...` di `onCreate` (bukan saat dibuat ulang atau dibuka dari Recents) dan di `onNewIntent`.
   - `OnlineAccount.handleAuthLink` memeriksa parameter error, lalu menukar kode PKCE sendiri dengan `auth.exchangeCodeForSession` di scope miliknya (tidak terikat Activity). Bila penukaran gagal karena `IOException`, kode dikirim sekali lagi. Ini aman karena code verifier baru dihapus library setelah penukaran berhasil.
   - Semua hasil dikirim ke main thread secara asinkron. "Memproses tautan…" tampil sebagai toast saat kode dikirim. Tautan konfirmasi menampilkan toast; tautan reset membuka dialog password baru. Tautan kedaluwarsa atau gagal menampilkan dialog: kegagalan jaringan dan penolakan dibedakan, begitu pula tautan konfirmasi (email sudah terkonfirmasi, cukup masuk dengan password) dan tautan reset (minta tautan baru).
   - Tab Rekor dibuka setelah save selesai dimuat.
7. **UI dan kegagalan.**
   - `OnlineRecordSection` mengamati `auth.sessionStatus`. Tampilannya mengikuti status: memeriksa sesi, belum masuk, sesi gagal disegarkan, atau masuk. Area akun hanya dibangun ulang bila jenis status atau akun berubah.
   - Semua panggilan berjalan di `viewLifecycleOwner.lifecycleScope` lewat `runOnline`, yang mengubah setiap exception menjadi string resource. Pesan itu tampil bersama tombol COBA LAGI. Timeout (`SocketTimeoutException`, `HttpRequestTimeoutException`) dibedakan dari tidak ada koneksi. Logcat (tag `RekorOnline`) hanya mencatat nama kelas exception, karena pesan exception Supabase dapat memuat header permintaan yang berisi token.
   - Pesan gagal memuat baris sendiri disembunyikan lagi begitu baris itu dimuat ulang atau berhasil.
   - Satu aksi akun berjalan pada satu waktu, dengan tombol dinonaktifkan selama proses.
   - `runOnline` membatasi setiap panggilan 30 detik dengan `withTimeout`. Batas ini berlaku apa pun yang terjadi di library atau DNS, sehingga teks memuat tidak pernah tampil terus.
   - `AccountDialogs` memakai `dialog_account.xml` (EditText email/password). Input divalidasi lebih dulu, dan dialog tetap terbuka saat server menolak. Pada kegagalan koneksi, timeout, error server, atau batas permintaan (`OnlineResult.Failure.retryable`), tombol utama berubah menjadi COBA LAGI.
8. **Database.** `supabase/migrations/20261204114045_leaderboard_entries.sql`:
   - Tabel `leaderboard_entries`: `user_id` sebagai PK yang merujuk `auth.users` (`on delete cascade`), `nickname` 3–16 karakter, `total_earned` ≥ 0, dan `updated_at` yang diisi trigger dari jam server.
   - Indeks urutan papan.
   - RLS aktif dengan grant eksplisit. Baca untuk `anon` dan `authenticated`. Insert dan update hanya bila `auth.uid() = user_id` dan `private.is_email_confirmed()` (SECURITY DEFINER di skema `private`). Delete hanya bila `auth.uid() = user_id`.

Rekor Online tidak menyentuh Room. Skor berasal dari klien, sehingga tidak ada anti-cheat.

## Bentuk kode

- IncrementalGame.kt — aturan domain, multiplier pemasukan, dan model state.
- MainActivity.kt — pemuatan, navigasi BottomNavigationView dan back stack (peta, detail item), aksi, persistensi Room, multiplier dari status GPS, siklus hidup SoundPool, pemulihan tab setelah dibuat ulang, dan tab dari notifikasi.
- TabunganPintarApp.kt — kelas Application yang menerapkan bahasa tersimpan dan membuat channel notifikasi.
- ShareStatsActivity.kt — Activity kedua Bagikan Statistik (extras, CheckBox, Spinner, validasi EditText, chooser, `setResult`).
- ShopDetailScreen.kt — `ShopItemDetailFragment` dengan `newInstance`/`arguments`.
- GameNotifications.kt, GameMessagingService.kt — channel, topik, token, dan tampilan notifikasi FCM; `FirebaseMessagingService`.
- GameSounds.kt — SoundPool dan synthesizer efek suara.
- GameMusic.kt — musik latar MediaPlayer dan audio focus.
- CatalogText.kt — nama/deskripsi katalog dan teks pet dari string resource.
- PixelUi.kt — kit UI pixel (bingkai, tombol, helper teks/panel, aturan gerak) dan plumbing fragment.
- PixelSprites.kt — palet sprite, `PixelSprite`, dan katalog `Sprites`.
- PixelWidgets.kt — widget dan drawable pixel bersama (sprite view, `PixelSpriteDrawable` untuk ikon tab, koin HUD, meter, sakelar, pola, HUD, latar tab bar, kartu tekan).
- Pets.kt — katalog pet, peluang, jaminan, bonus, dan undian gacha.
- PixelControls.kt — gaya arcade untuk AlertDialog, EditText, Spinner, ImageButton, dan ProgressBar (`pixelDialogBuilder`, `stylePixelField`, `stylePixelSpinner`, `stylePixelIconButton`, `PixelCoinSpinnerDrawable`).
- BonusCoinView.kt — `BonusCoinView` dan `BonusCoinKind`: koin bonus biasa, emas, dan Hujan Koin di Main.
- MoneyFormat.kt — format Rupiah penuh dan ringkas; singkatan mengikuti bahasa (`MoneyText`).
- MainScreen.kt, ShopScreen.kt, GachaScreen.kt, StatsScreen.kt — empat layar (GameFragment, ShopFragment, GachaFragment, StatsFragment), termasuk koin bonus dan chip buff, UI izin/buff kampus, adapter toko dengan tekan lama, Intent ke Bagikan Statistik, sakelar notifikasi, dan RadioGroup bahasa.
- ArcadeBackdropView.kt, PiggyBankView.kt, PixelShopIconView.kt, PixelTextView.kt — gambar dan teks pixel.
- FxLayer.kt — lapisan efek partikel (koin sprite, kilau bintang, konfeti), teks pop beroutline, gelombang, sinar matahari berputar (`rays`), kilatan, dan getar layar.
- GachaMachineView.kt, GachaRevealView.kt — mesin kapsul dan animasi pembukaan (presentasi saja).
- PetViews.kt — lembar animasi pet, foto wujud manusia, dan panggung celengan + pendamping di Main.
- CampusLocation.kt — batas area kampus (`CampusArea`, `UnsriCampusGeofence.areas`), pemeriksaan fix, dan monitoring lokasi foreground (Fused Location Provider, cadangan LocationManager).
- CampusMapScreen.kt — `CampusMapFragment`: Peta Kampus dengan Google Maps SDK (poligon area, marker, kamera, titik My Location).
- OnlineRecordSection.kt — bagian REKOR ONLINE di layar Rekor (papan, akun, kirim/hapus rekor, COBA LAGI).
- LeaderboardAdapter.kt — `ListAdapter` + ViewHolder untuk RecyclerView papan Rekor Online.
- AccountDialogs.kt — dialog masuk, daftar, lupa password, password baru, dan konfirmasi hapus.
- online/LeaderboardViewModel.kt — ViewModel status papan Rekor Online (`StateFlow`).
- online/OnlineServices.kt, online/LeaderboardApi.kt, online/OnlineLeaderboard.kt, online/OnlineAccount.kt, online/OnlineResult.kt — klien Supabase Auth dan Retrofit, panggilan papan, aksi akun dan deep link, serta pemetaan error.
- GamePreferences.kt — SharedPreferences untuk animasi, suara, notifikasi, bahasa, nama tampilan terakhir, dan opt-in buff kampus; menerapkan bahasa lewat AppCompatDelegate.
- KejarKoinScreen.kt — `CoinRushFragment` (mini-game Kejar Koin, Praktek 5).
- CoinRushViews.kt — `RushSkyView` (langit Kejar Koin) dan `RushHaloView` (cahaya dan cincin waktu koin).
- Achievements.kt — katalog 15 pencapaian (`AchievementSpec`).
- AchievementsScreen.kt — `AchievementsFragment` (Pencapaian) dan `AchievementAdapter`.
- data/ — entity, DAO (`GameDao`, `AchievementDao`), database, migrasi, dan repository (`GameRepository`, `AchievementRepository`).
- supabase/ (di luar `app/`) — `migrations/` untuk tabel Rekor Online dan job `pengumuman-harian`, serta `functions/kirim-pengumuman/` (Edge Function Deno pengirim FCM HTTP v1).

## Materi Android yang digunakan

| Materi | Pemakaian |
|---|---|
| Kotlin, Activity, Fragment, Views/XML | UI dan logika lokal; `MainActivity` dengan empat Fragment dan `ShareStatsActivity` sebagai Activity kedua |
| Layout dan style XML | ConstraintLayout (Main, dialog akun), LinearLayout + `layout_weight` (Bagikan Statistik, toolbar Pencapaian dengan ImageButton), style View di `styles.xml` dengan atribut kustom `PixelButton` (`attrs.xml`), tema di `themes.xml` |
| ViewModel | Status papan Rekor Online: `LeaderboardViewModel` + `StateFlow`, `activityViewModels()`, `viewModelScope` |
| BottomNavigationView + menu XML | Navigasi empat tab, bergaya arcade (ikon sprite, tuts emas bergeser) |
| Kontrol input | CheckBox, Spinner, EditText + `error` (Bagikan Statistik), CheckBox Ingat saya dan ImageButton mata password (dialog akun), ImageButton toolbar Pencapaian, RadioGroup bahasa dan tema, sakelar pixel |
| Room | Progres game dengan DAO `suspend`; DATA TERSIMPAN diamati lewat `Flow`; Pencapaian dengan `@Insert`/`@Query UPDATE`/`@Transaction`, daftar `Flow`, dan pencarian `LIKE` (migrasi 4→6) |
| RecyclerView | Daftar toko dengan scroll mandiri; papan Rekor Online dari REST API (`LeaderboardAdapter`); Pencapaian dari Room dengan payload progres, sebagai daftar (`LinearLayoutManager`) atau grid lencana (`GridLayoutManager`) |
| FrameLayout dan CountDownTimer | Kejar Koin: semua lapisan dalam satu FrameLayout, latar ImageView, koin di posisi acak (`x`/`y`), `CountDownTimer` 30 detik dengan jeda/lanjut, dan overlay Game Over |
| SharedPreferences | Animasi, suara, notifikasi, bahasa, tema, pilihan monitoring buff kampus, rekor Kejar Koin, dan tampilan daftar/grid Pencapaian; kunci sesi `ingat_saya`/`waktu_login` di berkas terpisah milik `SessionManager` |
| String resource dan locale | Indonesia (`values/`) dan English (`values-en/`) lewat `AppCompatDelegate.setApplicationLocales` |
| SoundPool | Efek suara 8-bit yang disintesis kode |
| MediaPlayer | Musik latar berulang |
| Intent | Intent eksplisit + extras ke `ShareStatsActivity`, hasil lewat `registerForActivityResult`; chooser `ACTION_SEND`; `PendingIntent` notifikasi |
| Runtime permissions dan lokasi | Fused Location Provider (cadangan LocationManager) untuk buff pendapatan opsional di foreground; `lastLocation` segar untuk status awal; `distanceTo` untuk jarak ke area kampus terdekat |
| Tema terang/gelap | Pilihan GELAP/TERANG/SISTEM di Rekor: `AppCompatDelegate.setDefaultNightMode` dari SharedPreferences saat app dibuka, `Theme.Material3.DayNight`, warna bernama sama di `values/` dan `values-night/` |
| Retrofit dan REST API | Papan Rekor Online ke Supabase REST API (Retrofit + Gson + OkHttp; logging OkHttp hanya di debug) |
| Autentikasi dan sesi | Supabase Auth (email, konfirmasi lewat deep link, reset password, sesi tersimpan); `SessionManager` dengan Ingat saya, waktu login, kartu PROFIL, dan logout penuh |
| Google Maps SDK | Peta Kampus: `SupportMapFragment`, `Polygon`, marker berwarna, kamera `LatLngBounds`, dan lapisan My Location; kunci dari `local.properties` lewat `manifestPlaceholders` |
| Fragment back stack dan arguments | Peta Kampus, Kejar Koin, Pencapaian, dan detail item Shop (`newInstance` + `arguments`) dibuka dengan `addToBackStack` dan ditutup saat tab berganti |
| FCM | Notifikasi pengumuman opsional: topik `pengumuman`, `FirebaseMessagingService`, `NotificationChannel`, izin `POST_NOTIFICATIONS`; aktif hanya dengan `google-services.json`. Pengumuman harian dikirim server lewat FCM HTTP v1 (Edge Function Supabase + `pg_cron`) |

Matriks per pertemuan ada di [rencana UAS](android-uas-plan.md#cakupan-materi-pemrograman-bergerak).
