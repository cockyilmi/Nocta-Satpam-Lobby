# NOCTA SATPAM LOBBY v6

Perubahan v6:
- Menu **Quotes** = IQC + Editor Foto Miring (TikTok Downloader dihapus)
- **Login / Daftar** (opsional), **Global Chat** (wajib login, 30 pesan terakhir), **Profil** (ubah username & nama)
- **Notifikasi** dari owner (ikon lonceng) dan **wajib update APK**
- **HD Enhance foto** memakai algoritma Nocta.html (upscale + sharpen 3x3 + kejernihan), ada slider Ketajaman & Kejernihan
- Butuh server: lihat folder `nocta-server` (Node.js, Pterodactyl)

- Dibersihkan: 3 drawable tak terpakai, 1 menu XML sisa (bottom nav lama),
  1 warna tak terpakai, 2 import tak terpakai, dan dependency
  `swiperefreshlayout` yang tidak pernah dipakai di layout manapun

WAJIB sebelum build: isi alamat server di `app/src/main/res/values/strings.xml`
(`api_base_url`, contoh `http://123.45.67.89:25565`).

Rilis versi baru: naikkan `versionCode` dan `versionName` di `app/build.gradle`,
build APK, upload ke hosting, lalu isi Version Code + link di Panel Owner (menu Profil).

---

# NOCTA SATPAM LOBBY

App Android **native penuh (bukan WebView/HTML sama sekali)**, tema classic
hitam-merah-kuning dengan gradien & aksen dekoratif. Ada 3 fitur utama:

1. **Generator Lobby** — porting dari `fake-ff-v2` ke Android Canvas/Bitmap
   native (Solo, Squad 4, Squad 5). Background dipilih lewat **grid thumbnail
   visual** (bukan ketik nomor lagi), dan khusus mode Solo bisa pakai **foto
   sendiri dari galeri** sebagai background (otomatis center-crop pas ke
   ukuran kanvas).
2. **TikTok Downloader** — video HD tanpa watermark + audio + foto/slideshow
   TikTok. Request dilakukan 100% native (`HttpURLConnection`), jadi tidak
   ada batasan CORS. Bug lama ("Error: <url>") sudah diperbaiki — penyebabnya
   respons error HTTP yang dulu tidak dibaca dengan benar.
3. **HD Enhance** — perbesar & pertajam foto (2x/3x/4x, native Bitmap) dan
   video (1.5x/2x, pakai `androidx.media3` Transformer), 100% offline di HP.

Layar pembuka (splash) bergaya sendiri terinspirasi tema NOCTA SATPAM LOBBY,
dengan tombol ke saluran WhatsApp resmi.

> Catatan: fitur "Lapor Bug" sengaja **tidak** dibuat sesuai permintaan.

## Update terbaru

- Tampilan HD Enhance foto: preview **Asli / Bandingkan / Sesudah** dengan garis geser.
- Loading screen tanpa garis diagonal, pakai ikon aplikasi; loading overlay yang sama dipakai semua menu.
- Animasi geser + fade tiap pindah menu; bottom bar dengan bulatan yang meluncur ke menu aktif.
- TikTok Downloader: perbaikan HTTP 403 (POST + header browser, retry, fallback baca halaman TikTok).
- Pilih dari galeri dipindah ke paling atas menu Lobby.
- Ikon aplikasi di header kiri atas; notifikasi berhasil/error di pojok kanan atas.

---

## Cara deploy ke GitHub (supaya APK ke-build otomatis)

Karena AI tidak punya akses push ke akun GitHub kamu, lakukan ini sendiri:

1. Buat repo baru di GitHub (public/private bebas), **jangan** centang
   "Add README" biar nggak bentrok.
2. Di folder project ini (setelah di-extract dari zip), jalankan:
   ```bash
   git init
   git add .
   git commit -m "Nocta Satpam Lobby - native rewrite"
   git branch -M main
   git remote add origin https://github.com/USERNAME/NAMA-REPO.git
   git push -u origin main
   ```
3. Buka tab **Actions** di repo kamu — workflow "Build & Release APK" otomatis
   jalan. Tunggu sampai selesai (ikon centang hijau).
4. Download APK:
   - **Cepat**: buka run workflow yang barusan selesai → **Artifacts** →
     download `NoctaSatpamLobby-apk.zip` → extract.
   - **Release resmi** (link permanen): `git tag v1.0.1 && git push origin v1.0.1`
     — APK otomatis ter-attach di tab **Releases**.
5. Transfer ke HP, install (aktifkan "Izinkan dari sumber tidak dikenal" kalau
   diminta).

Build pakai **debug build** (keystore debug otomatis dari Gradle) — tidak
perlu bikin keystore/secrets apapun.

---

## Build langsung di HP (Termux), tanpa GitHub

```bash
termux-setup-storage
cd storage/downloads
unzip NoctaSatpamLobby.zip
cd NoctaSatpamLobby
python build_apk_termux.py
```

Script ini install Java, Android SDK (~500MB-1GB sekali download), Gradle,
lalu build APK-nya otomatis dan copy ke folder Download HP. Proses pertama
bisa 10-30 menit tergantung HP & internet.

---

## Struktur project

```
NoctaSatpamLobby/
├── .github/workflows/build-apk.yml
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── java/com/nocta/satpamlobby/
│   │   ├── SplashActivity.java        # layar pembuka
│   │   ├── MainActivity.java          # host bottom-nav (3 fragment)
│   │   ├── ui/LobbyFragment.java      # generator lobby (grid + galeri)
│   │   ├── ui/TiktokFragment.java     # downloader TikTok
│   │   ├── ui/EnhanceFragment.java    # HD enhance foto/video
│   │   └── util/
│   │       ├── LobbyRenderer.java     # porting canvas generator (native)
│   │       ├── TiktokApi.java         # fetch tikwm.com + fix bug HTTP error
│   │       ├── ImageEnhancer.java     # upscale + sharpen foto
│   │       ├── VideoEnhancer.java     # upscale + enhance video (media3)
│   │       └── MediaStoreSaver.java   # simpan ke galeri/Download
│   ├── res/                           # layout, drawable gradien, tema
│   └── assets/lobby/{solo,squad4,squad5}/...  # 71 background asli
├── build.gradle / settings.gradle / gradle.properties
└── build_apk_termux.py                # build APK langsung di Termux
```

## Keterbatasan yang perlu kamu tahu

- **TikTok downloader** bergantung API publik pihak ketiga (tikwm.com). Kalau
  down/berubah, ganti endpoint di `util/TiktokApi.java`.
- **HD Enhance foto** = upscale + sharpen biasa (bukan AI super-resolution).
- **HD Enhance video** paling kompleks secara teknis (decode→effect→encode
  pakai `androidx.media3` Transformer). Ini bagian yang paling mungkin perlu
  penyesuaian kecil setelah benar-benar di-build & dites di device asli,
  karena behavior encoder/decoder hardware beda-beda antar HP. Kalau gagal,
  kirim pesan error dari status video-nya ke sini.
- Assets lobby (~60MB, 71 gambar asli) bikin APK lumayan besar — wajar untuk
  app jenis ini.
