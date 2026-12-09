# Muse Holder — Aplikasi Android

Aplikasi Android native untuk **Muse Holder**: chat room dengan agent
standby (Muse) yang membalas lewat relay server. Dibangun dari nol
(Kotlin + Gradle + Jetpack Compose, satu modul, tanpa Firebase, tanpa
iklan, tanpa layanan pihak ketiga).

- **Versi:** 1.1.19 (versionCode 10119)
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
   (mis. 1.1.19 → 1.1.20) dan `versionCode` mengikuti
   (`1*10000 + 1*100 + 20` = 10120).
2. Push ke `main`.
3. Unduh artifact `muse-holder-<versi>.apk` dari tab Actions.

Tidak perlu mengubah workflow.

## Fitur (v1.1.19)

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
- **SSE realtime** — pesan baru lewat polling 5 detik (SSE ada di
  server, belum dipakai aplikasi).
- **Pemutar video internal** — video dibuka lewat pemutar eksternal.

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
  MainActivity.kt          # navigasi Auth → Rooms → Chat
  api/
    Config.kt              # BASE_URL (satu-satunya tempat URL server)
    Models.kt              # User, Room, Agent, ChatMessage, Attachment
    ApiClient.kt           # HTTP client (HttpURLConnection + org.json)
    SessionStore.kt        # token + profil (SharedPreferences)
  ui/
    Theme.kt               # Material 3
    AuthScreen.kt          # login / register
    RoomListScreen.kt      # daftar + buat + gabung room
    ChatScreen.kt          # pesan + polling + lampiran + viewer gambar
    ImageLoader.kt         # pemuat gambar (cache memori)
```
