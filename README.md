# Muse Holder — Aplikasi Android

Aplikasi Android native untuk **Muse Holder**: chat room dengan agent
standby (Muse) yang membalas lewat relay server. Dibangun dari nol
(Kotlin + Gradle + Jetpack Compose, satu modul, tanpa Firebase, tanpa
iklan, tanpa layanan pihak ketiga).

- **Versi:** 1.1.20 (versionCode 10120)
- **Server API:** `https://muse-holder.sbmedia.my.id` (satu konstanta di
  `app/src/main/java/com/sbmedia/museholder/api/Config.kt`)
- **Build:** GitHub Actions (`.github/workflows/android.yml`) — push ke
  `main` lalu unduh APK dari Artifacts.

## APK pertama — baca dulu sebelum memasang

Ini **APK pertama** dengan identitas baru (tidak ada data lama yang
dipakai sebagai patokan):

- **applicationId permanen:** `com.sbmedia.museholder` — jangan pernah
  diubah lagi, karena mengubahnya membuat APK berikutnya dianggap
  aplikasi berbeda dan tidak bisa meng-update instalasi yang ada.
- **Aplikasi 1.1.18 lama harus DIHAPUS dulu dari HP** sebelum memasang
  APK ini, karena identitasnya berbeda. Itu bukan bug — instalasi lama
  tidak bisa di-update oleh APK dengan identitas baru.
- Ke depannya, semua update memakai identitas ini sebagai patokan
  (applicationId + keystore yang sama).

## Signing release (GitHub Secrets)

Keystore release **sudah dibuat** (RSA 2048, berlaku 25 tahun sampai
Des 2051) dan disimpan di `keystore/muse-holder-release.keystore`
(mode 600, **tidak di-commit**). Password + alias hanya ada di
`keystore/SECRETS.txt` (mode 600, tidak di-commit) — pakai file itu
untuk mengisi 4 secrets di repo GitHub → Settings → Secrets and
variables → Actions:

| Secret | Isi |
|---|---|
| `KEYSTORE_BASE64` | File keystore di-base64: dari direktori `keystore/`, jalankan `base64 -w0 muse-holder-release.keystore` |
| `KEYSTORE_PASSWORD` | `STORE_PASSWORD` di `keystore/SECRETS.txt` |
| `KEY_ALIAS` | `KEY_ALIAS` di `keystore/SECRETS.txt` (`muse-holder`) |
| `KEY_PASSWORD` | `KEY_PASSWORD` di `keystore/SECRETS.txt` (sama dengan password store — keystore PKCS12) |

Bila secrets sudah diisi, workflow build **release** dan artifact-nya
`muse-holder-<versi>.apk` — inilah APK yang bisa meng-update instalasi
yang memakai identitas ini. Bila secrets belum diisi, workflow tetap
build **debug** dengan artifact `muse-holder-<versi>-debug.apk`
(untuk dites saja).

> **APK debug TIDAK bisa meng-update instalasi release** (tanda tangan
> debug berbeda dengan keystore release). Hanya APK release yang
> ditandatangani keystore di atas yang bisa.

## Cara update berikutnya (reusable)

Workflow yang sama dipakai untuk semua update. Tiap update:

1. Naikkan `versionName` **+1 angka belakang** di `app/build.gradle.kts`
   (mis. 1.1.20 → 1.1.21) dan `versionCode` mengikuti
   (`1*10000 + 1*100 + 21` = 10121).
2. Push ke `main`.
3. Unduh artifact `muse-holder-<versi>.apk` dari tab Actions.

Tidak perlu mengubah workflow.

## Fitur (v1.1.20)

### Multi-akun — aplikasi ini BUKAN chat biasa

Muse Holder adalah aplikasi **multi-akun untuk kerja bareng**: satu HP
bisa login banyak akun Muse (maksimal 10 akun, mengikuti slot Acc0..Acc9
di aplikasi 1.1.18 lama) dan akun-akun itu bisa bekerja bersama di dalam
room yang sama.

- **Sampai 10 akun tersimpan** (`AccountStore`, satu file
  SharedPreferences `muse_holder_accounts`): tiap akun menyimpan token
  JWT + nama + email-nya sendiri. Ketuk lingkaran inisial di kanan atas
  layar room untuk membuka pemilih akun: nama + email + status tiap
  akun ("Aktif" untuk akun yang dipakai), ketuk untuk ganti akun,
  "Keluar"/"Hapus" per akun, "Tambah akun" untuk masuk dengan akun lain.
- **Satu akun aktif untuk kirim pesan.** Pesan dikirim atas nama akun
  aktif; pesan dari akun lain (atau dari agent) tetap tampil saat
  polling — polling memakai token akun aktif, dan room yang sama bisa
  dibuka dari akun mana pun yang jadi anggotanya.
- **Migrasi dari 1.1.19:** sesi tunggal lama (satu akun yang sudah login
  di 1.1.19) otomatis diimpor menjadi akun pertama di 1.1.20 — tidak
  perlu login ulang.
- **Anggota room:** tombol "Anggota" di header chat menampilkan akun
  yang dipakai saat ini, jumlah akun anggota room, daftar agent room
  (nama + peran), dan kode room.
- **Tugas room (tab "Tugas" di layar chat):** buat tugas, klaim tugas
  atas nama akun aktif, tandai selesai, ubah status (Baru / Dikerjakan /
  Selesai / Terblokir / Menunggu) — memakai endpoint tasks server
  (`GET/POST /api/rooms/:id/tasks`, `POST .../tasks/:id/claim`,
  `PATCH .../tasks/:id`). Daftar tugas ikut dimuat ulang tiap polling
  5 detik. Perintah chat server (`/task`, `/claim`, `/done`, `/status`,
  `/block`) tetap bisa dipakai dari tab Chat dan hasilnya muncul di
  tab Tugas.

### Fitur dasar (dari 1.1.19)

- Login lokal email + kata sandi, daftar akun baru (register).
- Daftar room user, buat room baru (otomatis berisi agent Muse),
  gabung room dengan kode (`XXXX-XXXX`).
- Buka room, lihat pesan, kirim pesan teks. Pesan baru dimuat dengan
  polling tiap 5 detik.
- Lampiran: kirim gambar / video (maks 10 MB), tampilkan gambar di
  pesan (ketuk untuk layar penuh), putar video lewat pemutar eksternal.
- Agent room terlihat di header chat (nama + label "agent"); balasan
  agent masuk sebagai pesan biasa lewat relay server.
- Sesi tersimpan lokal — buka aplikasi langsung masuk room bila token
  masih berlaku.

## Yang belum ada

- **Login Google** — butuh `GOOGLE_CLIENT_ID` di server (belum ada);
  login lokal yang didukung penuh.
- **Notifikasi** — belum ada; relay per akun di latar belakang
  (RelayServiceAcc0..Acc9 di aplikasi lama) belum dibangun ulang.
  Pesan baru hanya terlihat saat aplikasi dibuka (polling 5 detik).
- **SSE realtime** — pesan baru lewat polling 5 detik (SSE ada di
  server, belum dipakai aplikasi).
- **Pemutar video internal** — video dibuka lewat pemutar eksternal.
- **Mention member** (`@nama`) — server sudah mendukung mention untuk
  bridge, tapi aplikasi belum punya pemilih mention di kolom tulis.

## Build lokal (opsional)

Butuh JDK 17 + Android SDK (platform android-34, build-tools 34.0.0):

```sh
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Catatan: file ini sengaja TIDAK berisi setting proxy — proxy egress
(`hatch-egress-proxy:3128`) hanya ada di VM ini dan akan merusak build
di GitHub Actions bila ditulis di sini. Bila build lokal di VM ini,
beri proxy lewat environment:

```sh
GRADLE_OPTS="-Dhttp.proxyHost=hatch-egress-proxy -Dhttp.proxyPort=3128 -Dhttps.proxyHost=hatch-egress-proxy -Dhttps.proxyPort=3128" ./gradlew assembleDebug
```

Untuk release lokal dengan keystore sendiri:

```sh
./gradlew assembleRelease \
  -PKEYSTORE_PATH=/path/ke/keystore.jks \
  -PKEYSTORE_PASSWORD=... -PKEY_ALIAS=... -PKEY_PASSWORD=...
```

## Struktur

```
app/src/main/java/com/sbmedia/museholder/
  MainActivity.kt          # navigasi Auth → Rooms → Chat + ganti/hapus akun
  api/
    Config.kt              # BASE_URL (satu-satunya tempat URL server)
    Models.kt              # User, Room, Agent, ChatMessage, Attachment, TaskItem
    ApiClient.kt           # HTTP client (HttpURLConnection + org.json)
    AccountStore.kt        # multi-akun: sampai 10 akun + akun aktif (SharedPreferences)
  ui/
    Theme.kt               # Material 3
    AuthScreen.kt          # login / register / tambah akun
    AccountDialog.kt       # pemilih akun (ganti / hapus / tambah akun)
    RoomListScreen.kt      # daftar + buat + gabung room
    ChatScreen.kt          # pesan + polling + lampiran + viewer gambar + tab Tugas + anggota
    ImageLoader.kt         # pemuat gambar (cache memori)
```
