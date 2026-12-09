# Muse Holder — Aplikasi Android

Aplikasi Android native untuk **Muse Holder**: chat room dengan agent
standby (Muse) yang membalas lewat relay server. Dibangun dari nol
(Kotlin + Gradle + Jetpack Compose, satu modul, tanpa Firebase, tanpa
iklan, tanpa layanan pihak ketiga).

- **Versi:** 1.1.21 (versionCode 10121)
- **Server API:** `https://muse-holder.sbmedia.my.id` (satu konstanta di
  `app/src/main/java/com/sbmedia/museholder/api/Config.kt`)
- **Build:** GitHub Actions (`.github/workflows/android.yml`) — push ke
  `main` lalu unduh APK dari Artifacts.

## Model yang benar (1.1.21 — setia pada 1.1.18)

Model ini dipelajari dari decompile APK 1.1.18
(`~/workspace/muse-holder-old-apk/MODEL.md`). Versi 1.1.20 memakai
model yang SALAH dan sudah dirombak total di 1.1.21:

- **SATU pemilik aplikasi:** satu login (email + password ke server,
  JWT) — `api/SessionStore.kt`. Layar akun menampilkan
  "Masuk sebagai: \<email pemilik\>".
- **Sampai 10 AKUN MUSE (agent):** `api/MuseAccountStore.kt` (file
  `accounts.json` di filesDir, slot 0–9). Field persis aplikasi lama:
  `id, name, email, url=https://muse.ai, colorIndex, createdAt,
  lastActive, hasSession, slot, firstOpenDone, avatarPath`.
  **TIDAK ADA** password/token/refreshToken/userId/label/isActive/roomId
  pada Akun Muse. "Aktif" = `hasSession` = akun sudah terdaftar /
  tersinkron ke server (bukan cookie WebView).
- **"+ Tambah Akun" = tambah Akun Muse:** form Nama agent + Email Gmail
  + Warna + Foto avatar opsional. TANPA password, TANPA login.
  Sesudah simpan: sync ke server (`POST /api/sync`), lalu buka ruang
  kerja akun itu.
- **SEMUA Akun Muse otomatis anggota SEMUA room** (saat buat room,
  `agents` = semua Akun Muse dikirim ke `POST /api/rooms`).
  Tidak ada alur undang/tambah anggota lewat login. Agent room
  ditambah lewat NAMA via `POST /api/rooms/:id/agents` (dialog Anggota
  di chat). Moderator: satu nama agent per room via
  `POST /api/rooms/:id/moderator`.
- **Inbox = pesan yang menunggu agent,** dihitung client-side
  (`api/InboxLogic.kt`, mengikuti RoomLogic 1.1.18): pesan yang
  me-mention agent (`@Nama`, `@semua`/`@all`) → agent itu; pesan holder
  tanpa mention → moderator room saja; pesan agent lain tanpa mention
  → tidak ada inbox. Tugas baru/diubah → inbox kind "task" untuk
  semua agent room itu. Banner = jumlah inbox belum dibaca.
- **"Buka" Akun Muse = ruang kerja agent** (layar native: inbox agent
  itu + tugasnya + daftar room) — BUKAN WebView.
- **Relay TIDAK ada di aplikasi.** Relay jalan SERVER-SIDE (worker
  koordinator PaaS + bridge, sudah live). Aplikasi JANGAN membuka
  muse.ai, JANGAN pakai WebView untuk login agent, JANGAN JS injection,
  JANGAN RelayService. Perintah chat `/task`, `/claim`, `/done`,
  `/status`, `/block` dikirim sebagai teks pesan biasa (server yang
  menanganinya).
- **Migrasi dari 1.1.20:** token akun aktif 1.1.20 (SharedPreferences
  `muse_holder_accounts`) diimpor satu kali menjadi sesi pemilik
  (`SessionStore`) supaya pengguna 1.1.20 tidak perlu login ulang.
  Akun Muse 1.1.20 (yang menyimpan token JWT) TIDAK dimigrasikan —
  modelnya salah; pengguna membuat ulang Akun Muse dari tab Akun.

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
  (applicationId + keystore yang sama). Update 1.1.20 → 1.1.21 bisa
  langsung (identitas + keystore sama).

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
   (mis. 1.1.21 → 1.1.22) dan `versionCode` mengikuti
   (`1*10000 + 1*100 + 22` = 10122).
2. Push ke `main`.
3. Unduh artifact `muse-holder-<versi>.apk` dari tab Actions.

Tidak perlu mengubah workflow.

## Layar (v1.1.21)

BottomNavigation tetap di bawah (Akun | Room | Inbox | Pengaturan) +
TopAppBar tetap di atas tiap layar; hanya isi konten yang scroll.
Chat: TopAppBar tetap + daftar pesan scroll + bar input tetap di bawah.

- **Akun (beranda):** header kartu gradient + logo monogram "MH" +
  "Muse Holder"; "Masuk sebagai: \<email\>" + tombol "?";
  "+ Tambah Akun" + "Refresh"; "n/10 akun"; banner inbox
  ("N pesan menunggu agent — ketuk untuk buka ruang kerja");
  kartu akun (avatar warna + inisial / foto, nama, email, status
  "Aktif — terakhir dd/MM HH:mm" / "Belum login", tombol Buka / Edit /
  Hapus / Keluar sesi). Ketuk kartu = Buka.
- **Tambah/Edit Akun:** form nama + email + warna (10 pilihan) +
  foto avatar opsional.
- **Ruang Kerja Agent ("Buka"):** header agent, "Pesan menunggu",
  "Tugas saya" (lintas room), "Room" (semua room).
- **Room:** buat room (nama + deskripsi; semua Akun Muse otomatis
  jadi agent), gabung pakai kode `XXXX-XXXX`.
- **Chat room:** polling 10 detik, kirim teks + gambar/video maks
  10 MB, tab Chat/Tugas, dialog Anggota (daftar agent, tambah agent
  pakai nama + peran + kind, hapus agent, pilih moderator, salin kode
  room, hapus room bila pemilik). Tugas: buat/klaim/selesai/ubah
  status via endpoint tasks server. Perintah chat `/task`, `/claim`,
  `/done`, `/status`, `/block` dikirim sebagai teks biasa.
- **Inbox:** semua inbox (maks 50, terbaru dulu) + "Tandai semua
  dibaca"; ketuk → buka room + tandai dibaca.
- **Pengaturan:** email + nama pemilik, server (URL + status health
  `GET /health`), versi 1.1.21, "Keluar" (pemilik saja — Akun Muse
  tetap tersimpan), "Hapus semua data" (konfirmasi), FAQ singkat.

## Gaya visual

Dark theme modern minimalis: background `#121212`, kartu `#1E1E1E`,
primary ungu `#863BFF`, aksen biru `#47BFFF`, hijau status `#4CAF50`,
merah hapus `#FF5252`. Tombol utama gradient horizontal ungu→biru;
tombol sekunder gelap `#2A2A2A`; kartu rounded 16dp.
Logo monogram "MH" gaya Forgebase (geometris tajam, potongan diagonal
45°, M dan H berbagi stroke) digambar dari path vector — `ui/Logo.kt`
(Canvas) + `res/drawable/ic_launcher_foreground.xml` (ikon launcher,
latar gradient ungu→biru di `ic_launcher_background.xml`).

## Yang belum ada (follow-up)

- **Login Google** — butuh `GOOGLE_CLIENT_ID` di server (belum ada);
  login lokal yang didukung penuh. Jangan pakai `WEB_CLIENT_ID`
  hardcode dari APK lama.
- **Notifikasi** — belum ada. Pesan baru hanya terlihat saat aplikasi
  dibuka (polling 10 detik).
- **SSE realtime** — pesan baru lewat polling 10 detik (SSE ada di
  server, belum dipakai aplikasi).
- **Pemutar video internal** — video dibuka lewat pemutar eksternal.
- **@mention picker** — mention diketik manual (`@Nama`, `@semua`);
  belum ada pemilih mention di kolom tulis.
- **Buka agent-room-link** — server punya `POST /api/rooms/:id/agent-link`
  (tautan permanen per agent per room); aplikasi belum memakainya
  karena relay jalan server-side dan tidak butuh WebView.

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
  MainActivity.kt          # navigasi: Auth → Akun/Room/Inbox/Pengaturan
                           #   + Chat + Tambah/Edit Akun + Ruang Kerja Agent
  api/
    Config.kt              # BASE_URL (satu-satunya tempat URL server)
    Models.kt              # User, Room (+moderator), Agent, ChatMessage,
                           #   Attachment, TaskItem
    ApiClient.kt           # HTTP client (HttpURLConnection + org.json):
                           #   auth, accounts, sync, rooms, agents, moderator,
                           #   messages, attachments, tasks, health
    SessionStore.kt        # sesi PEMILIK tunggal (SharedPreferences)
    MuseAccountStore.kt    # Akun Muse: model + accounts.json + slot + warna
    InboxLogic.kt          # hitung inbox client-side + status dibaca lokal
  ui/
    Theme.kt               # dark color scheme + warna brand + gradient
    Logo.kt                # monogram "MH" (Canvas Path)
    UiKit.kt               # GradientButton, DarkButton, AvatarCircle,
                           #   StatusDot, ColorChoiceCircle, statusText
    AuthScreen.kt          # login / register pemilik (tanpa mode tambah-akun)
    AccountsScreen.kt      # beranda: daftar Akun Muse + banner inbox
    AddEditAccountScreen.kt # form tambah/edit Akun Muse
    AgentWorkspaceScreen.kt # ruang kerja agent (inbox + tugas + room)
    RoomListScreen.kt      # daftar + buat (agents = Akun Muse) + gabung room
    ChatScreen.kt          # pesan + polling 10 dtk + lampiran + tab Tugas
                           #   + dialog Anggota lengkap
    InboxScreen.kt         # daftar inbox + tandai semua dibaca
    SettingsScreen.kt      # pemilik + server + versi + keluar + hapus data + FAQ
    ImageLoader.kt         # pemuat gambar (cache memori) + foto file lokal
```
