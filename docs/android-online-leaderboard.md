# Rekor Online: penyiapan Supabase dan pemeriksaan manual

Rekor Online adalah papan peringkat kasual di layar Rekor. Siapa pun dapat melihat 100 skor teratas. Pemain yang masuk dengan email terkonfirmasi dapat mengirim snapshot **total terkumpul** dengan nama tampilan, memperbaruinya, atau menghapusnya. Game, klik, usaha, gacha, dan save Room tetap berjalan tanpa internet. Save Room tidak disinkronkan ke cloud.

Status implementasi dan bukti pemeriksaan dicatat di [status proyek Android](android-project-status.md). Dokumen ini berisi langkah yang harus dikerjakan sendiri di dashboard Supabase, karena repository tidak menyimpan kunci atau kredensial apa pun.

## Komponen

| Bagian | Isi |
|---|---|
| Supabase Auth (supabase-kt 3.6.0, modul `auth-kt`) | Daftar/masuk dengan email dan password, tautan konfirmasi email, tautan reset password, penyimpanan dan pemulihan sesi, logout. Alur PKCE. |
| Retrofit 3.0.0 + Gson | `GET`/`POST`/`DELETE` ke `/rest/v1/leaderboard_entries` (Supabase REST API/PostgREST). Papan ditampilkan dengan RecyclerView (`LeaderboardAdapter`). Build debug mencatat setiap permintaan di Logcat dengan `HttpLoggingInterceptor`. |
| Tabel `public.leaderboard_entries` | `user_id` (kunci utama, relasi ke `auth.users`), `nickname`, `total_earned`, `updated_at`. Migrasi: [`supabase/migrations/20261204114045_leaderboard_entries.sql`](../supabase/migrations/20261204114045_leaderboard_entries.sql). |
| RLS | Baca publik. Tambah dan ubah hanya untuk pemilik baris dengan email terkonfirmasi. Hapus hanya untuk pemilik. |
| Deep link | `tabunganpintar://auth/confirm` (konfirmasi daftar) dan `tabunganpintar://auth/reset` (reset password) membuka `MainActivity`. |

## 1. Buat proyek Supabase baru

Buat proyek baru di dashboard Supabase yang **terpisah dari FinderCampus**. Catat Project URL (`https://<ref>.supabase.co`).

## 2. Jalankan migrasi SQL

Buka **SQL Editor**, tempel seluruh isi berkas migrasi, lalu jalankan. Cara lain: gunakan Supabase CLI (`supabase init`, `supabase link --project-ref <ref>`, `supabase db push`) dari folder `android/`.

Periksa hasilnya di SQL Editor:

```sql
select policyname, cmd, roles from pg_policies where tablename = 'leaderboard_entries';
select relrowsecurity from pg_class where relname = 'leaderboard_entries';  -- harus true
```

Harus ada empat policy: select (anon, authenticated), insert, update, dan delete (authenticated).

## 3. Atur Authentication

1. **Sign In / Providers → Email**: aktifkan, dan pastikan **Confirm email** menyala. RLS juga memeriksa konfirmasi email, tetapi tanpa opsi ini akun dapat langsung masuk sebelum konfirmasi.
2. **URL Configuration → Redirect URLs**: tambahkan tepat dua URL berikut:
   - `tabunganpintar://auth/confirm`
   - `tabunganpintar://auth/reset`

   Jika redirect URL tidak terdaftar, Supabase memakai Site URL dan tautan tidak membuka aplikasi. Email tetap terkonfirmasi, lalu pemain dapat masuk dengan password.
3. **URL Configuration → Site URL**: aplikasi selalu mengirim salah satu redirect URL di atas, sehingga nilai bawaan `http://localhost:3000` tidak dipakai pada alur normal. Disarankan mengganti Site URL menjadi `tabunganpintar://auth/confirm`: bila redirect tidak cocok, tautan tetap membuka aplikasi, bukan halaman localhost yang gagal di ponsel. Bila dashboard menolak skema itu, nilai bawaan boleh dibiarkan.
4. **Emails → SMTP Settings**: atur SMTP sendiri bila akun uji berada di luar tim proyek atau perlu mengirim banyak email. Layanan email bawaan Supabase dibatasi ketat. Kredensial SMTP hanya diisi di dashboard dan **tidak pernah** masuk ke APK atau Git.
5. Opsional: sesuaikan panjang minimum password. Aplikasi memeriksa minimal 6 karakter, dan pesan server dipakai bila aturan proyek lebih ketat.

## 4. Isi konfigurasi aplikasi

Buka **Project Settings → API Keys**. Salin **publishable key** (`sb_publishable_...`), atau legacy **anon** key jika proyek masih memakainya. Isi `android/local.properties` (diabaikan Git):

```properties
SUPABASE_URL=https://<ref>.supabase.co
SUPABASE_PUBLISHABLE_KEY=sb_publishable_...
```

Jangan pernah memakai **secret key** (`sb_secret_...`) atau **service_role** key. Kunci seperti itu melewati RLS. `app/build.gradle.kts` sengaja menggagalkan build bila menemukan salah satunya. Bila kedua nilai kosong, aplikasi tetap dibuild dan bagian Rekor Online hanya menampilkan "belum aktif".

Setelah itu lakukan Gradle Sync dan `./gradlew assembleDebug`.

## 5. Pemeriksaan manual dengan akun uji

Gunakan minimal dua akun email uji (A dan B) yang dapat menerima email. Catat hasilnya pada ONLINE-01 sampai ONLINE-14 di [checklist](android-acceptance.md).

1. Tanpa internet: buka game, ketuk, beli usaha, tutup, lalu buka lagi. Semua harus berjalan dan Rekor Online menampilkan pesan gagal dengan COBA LAGI.
2. Dengan internet tanpa login: Rekor → REKOR ONLINE menampilkan papan (atau "Belum ada rekor").
3. DAFTAR dengan akun A, lalu buka email di ponsel yang sama dan ketuk tautannya. Aplikasi terbuka di tab Rekor dan menampilkan kartu PROFIL dengan email akun A.
4. Isi nama tampilan, lalu KIRIM REKOR. Baris muncul di papan dengan tanda (KAMU), dan email tidak terlihat.
5. Main sebentar, lalu kirim lagi. Baris yang sama diperbarui; tidak ada baris kedua.
6. KELUAR lalu MASUK lagi dengan password. Tutup paksa aplikasi lalu buka lagi; dengan Ingat saya tercentang (bawaan) sesi pulih tanpa login ulang, sedangkan tanpa centang akun keluar.
7. LUPA PASSWORD, lalu buka tautan email di ponsel ini. Dialog "Password baru" muncul. Simpan, keluar, lalu masuk dengan password baru.
8. HAPUS REKOR SAYA: baris hilang dari papan.
9. Akun B mengirim rekor. Papan terurut dari skor tertinggi.

## 6. Pemeriksaan RLS dengan curl (opsional)

Ganti `$URL` dan `$KEY` dengan nilai dari langkah 4.

```bash
# Baca publik: berhasil tanpa login.
curl "$URL/rest/v1/leaderboard_entries?select=nickname,total_earned&order=total_earned.desc&limit=5" \
  -H "apikey: $KEY"

# Tulis tanpa login: harus ditolak (401/403, permission denied).
curl -i -X POST "$URL/rest/v1/leaderboard_entries" -H "apikey: $KEY" -H "Content-Type: application/json" \
  -d '{"user_id":"00000000-0000-0000-0000-000000000000","nickname":"Tes","total_earned":1}'

# Token akun B.
curl -X POST "$URL/auth/v1/token?grant_type=password" -H "apikey: $KEY" -H "Content-Type: application/json" \
  -d '{"email":"akun-b@example.com","password":"..."}'

# Dengan token B, menulis baris milik A harus ditolak (403, row-level security).
curl -i -X POST "$URL/rest/v1/leaderboard_entries" -H "apikey: $KEY" -H "Authorization: Bearer $TOKEN_B" \
  -H "Content-Type: application/json" -d '{"user_id":"<id akun A>","nickname":"Bukan A","total_earned":9}'

# Dengan token B, menghapus baris A tidak menghapus apa pun (hasil []).
curl -X DELETE "$URL/rest/v1/leaderboard_entries?user_id=eq.<id akun A>" -H "apikey: $KEY" \
  -H "Authorization: Bearer $TOKEN_B" -H "Prefer: return=representation"
```

ID akun terlihat di dashboard Authentication → Users.

## Arti pesan di REKOR ONLINE

| Pesan | Arti |
|---|---|
| Belum ada rekor. Jadilah yang pertama! | Papan berhasil dimuat, tetapi tabel masih kosong. |
| Tidak ada koneksi ke server | Permintaan tidak sampai ke server, misalnya mode pesawat, DNS gagal, atau koneksi ditolak. |
| Server terlalu lama menjawab | Tidak ada jawaban sebelum batas waktu, misalnya jaringan lambat atau koneksi lama yang sudah mati. |
| Server sedang bermasalah | Server menjawab dengan error yang tidak dikenali, misalnya SMTP salah saat mendaftar. Lihat log Auth di dashboard Supabase. |
| Tombol dialog berubah menjadi COBA LAGI | Masalahnya ada di koneksi atau server, bukan di isian. Tekan lagi tanpa mengubah isian. Setiap percobaan dibatasi 30 detik. |
| Memproses tautan… | Tautan email sudah diterima aplikasi dan kodenya sedang ditukar. Bila gagal, dialog "Tautan belum berhasil" menjelaskan langkah berikutnya. Tautan konfirmasi yang gagal tetap sudah mengonfirmasi email (cukup masuk dengan password); tautan reset yang gagal perlu diminta ulang. |

Untuk melacak kegagalan, buka Logcat di Android Studio dan saring tag `RekorOnline`. Isinya hanya nama kelas exception, tanpa token. Pada build debug, saring juga tag `OkHttp`: setiap permintaan papan tampil sebagai `--> GET .../rest/v1/leaderboard_entries` dan jawabannya `<-- 200` (atau kode error), lengkap dengan body JSON. Header `apikey` dan `Authorization` tampil sebagai `██`. Build rilis tidak mencatat apa pun di tag ini. Permintaan akun (daftar, masuk, tautan email) lewat Supabase Auth, bukan Retrofit, sehingga tidak muncul di tag `OkHttp`. Permintaan yang benar-benar sampai ke Supabase terlihat di dashboard → Logs (API Gateway). Bila permintaan tidak muncul di sana, berarti masalahnya ada di jaringan ponsel, bukan di database.

## Privasi dan batasan

- Email hanya ada di Supabase Auth. Tabel papan tidak memiliki kolom email, dan aplikasi hanya menampilkan email akun yang sedang masuk kepada pemiliknya sendiri.
- Sesi Supabase (access dan refresh token) disimpan oleh library di SharedPreferences bawaan aplikasi (`com.example.tabunganpintar_preferences.xml`). Berkas itu dikecualikan dari Auto Backup dan transfer perangkat.
- Skor dikirim oleh klien, sehingga aplikasi yang dimodifikasi dapat memalsukannya. Tidak ada hadiah dan tidak ada anti-cheat.
- Kode PKCE di tautan email hanya dapat ditukar oleh instalasi yang meminta email tersebut. Tautan yang dibuka di perangkat lain tetap mengonfirmasi email, tetapi pemain perlu masuk dengan password.
- Tidak ada sinkronisasi save Room atau backend lain. Proyek Supabase yang sama juga menjalankan Edge Function `kirim-pengumuman` dan job `pg_cron` `pengumuman-harian` untuk notifikasi FCM harian; keduanya tidak membaca atau mengubah tabel papan, dan token perangkat tidak disimpan. Peta Kampus memakai Google Maps SDK secara terpisah dan tidak menyentuh Rekor Online.
