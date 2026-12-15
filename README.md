# NOCTA SATPAM LOBBY

App Android (WebView, tema classic hitam-merah-kuning) dengan 3 fitur:

1. **Generator Lobby** — porting dari `fake-ff-v2`, bikin kartu lobby Free Fire
   palsu (Solo, Squad 4, Squad 5) dengan nama custom, gradient kuning, pakai
   semua background asli (30 solo / 17 squad4 / 24 squad5).
2. **TikTok Downloader** — download video TikTok HD tanpa watermark + audio,
   dan foto/slideshow TikTok. Pakai API publik [tikwm.com], request dilakukan
   dari sisi native Android (bukan dari browser) supaya tidak kena blokir CORS.
3. **HD Enhance** — perbesar & pertajam foto (2x/3x/4x) dan video (1.5x/2x),
   **100% diproses offline di HP**, tanpa server/API berbayar. Video hasil
   enhance keluar dalam format `.webm`.

Icon app diambil dari gambar yang kamu kasih (otomatis di-generate ke semua
ukuran mipmap Android).

> Catatan: fitur simulator ban/unban WhatsApp (dari file ke-3 yang diupload)
> **tidak** dimasukkan ke app ini sesuai permintaan.

---

## Cara deploy ke GitHub (supaya APK ke-build otomatis)

Karena AI tidak punya akses push ke akun GitHub kamu, lakukan ini sendiri —
cuma 5 langkah, semua file sudah disiapkan:

1. Buat repo baru di GitHub (public atau private, bebas), **jangan** centang
   "Add README" biar nggak bentrok.
2. Di folder project ini (setelah di-extract dari zip), jalankan:
   ```bash
   git init
   git add .
   git commit -m "Nocta Satpam Lobby - initial commit"
   git branch -M main
   git remote add origin https://github.com/USERNAME/NAMA-REPO.git
   git push -u origin main
   ```
3. Buka tab **Actions** di repo kamu — workflow "Build & Release APK" akan
   otomatis jalan begitu kamu push. Tunggu sampai selesai (ikon centang hijau).
4. Download APK:
   - **Cara cepat**: buka run workflow yang barusan selesai → scroll ke bagian
     **Artifacts** → download `NoctaSatpamLobby-apk.zip` → extract, dapat
     `NoctaSatpamLobby.apk`.
   - **Cara dapat Release resmi** (link download permanen): buat tag versi lalu
     push:
     ```bash
     git tag v1.0.0
     git push origin v1.0.0
     ```
     Setelah workflow selesai, buka tab **Releases** di repo — APK sudah
     ter-attach otomatis di sana.
5. Transfer APK ke HP Android, install (aktifkan "Izinkan dari sumber tidak
   dikenal" kalau diminta).

Build APK-nya **debug build** (ditandatangani pakai debug keystore otomatis
oleh Gradle) — jadi tidak perlu bikin keystore atau secrets apapun di GitHub.
Ini cukup untuk install & dipakai sendiri; kalau nanti mau upload ke Play
Store, perlu signing release key terpisah (belum disiapkan di sini).

---

## Struktur project

```
NoctaSatpamLobby/
├── .github/workflows/build-apk.yml   # auto build + release APK
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/nocta/satpamlobby/MainActivity.java   # WebView shell + native bridge
│       ├── res/mipmap-*/ic_launcher*.png                  # icon dari gambar kamu
│       └── assets/www/            # seluruh UI (HTML/CSS/JS) jalan di sini
│           ├── index.html
│           ├── css/style.css
│           ├── js/app.js          # navigasi tab + util
│           ├── js/lobby.js        # generator lobby FF
│           ├── js/tiktok.js       # downloader TikTok
│           ├── js/enhance.js      # HD enhance foto/video
│           ├── fonts/TeutonNormal.otf
│           └── img/lobby/{solo,squad4,squad5}/...
├── build.gradle
└── settings.gradle
```

## Kenapa WebView, bukan native penuh?

Generator lobby aslinya pakai `@napi-rs/canvas` (Node.js, native addon) yang
tidak bisa jalan langsung di Android. Logikanya di-porting 1:1 ke HTML5
Canvas (JavaScript) sehingga hasilnya identik, tapi jalan di dalam WebView.
Downloader TikTok & HD Enhance juga di-render di WebView yang sama; bagian
yang butuh akses jaringan langsung (fetch TikTok) atau simpan file ke galeri
dijembatani lewat `NativeBridge` di `MainActivity.java` supaya tidak kena
batasan CORS/scoped storage.

## Build APK langsung di HP (Termux), tanpa GitHub

Kalau nggak mau ribet sama GitHub Actions, build langsung di HP pakai Termux:

```bash
termux-setup-storage          # sekali aja, kasih izin akses folder Download
cd storage/downloads
unzip NoctaSatpamLobby.zip
cd NoctaSatpamLobby
python build_apk_termux.py
```

Script ini otomatis: install Java, download & setup Android SDK (~500MB-1GB,
sekali aja), install Gradle, lalu build APK-nya. Proses pertama kali bisa
makan waktu 10-30 menit tergantung HP & internet (build selanjutnya lebih
cepat karena SDK sudah ke-cache). Pastikan storage kosong minimal ~3GB dan
koneksi stabil (disarankan WiFi). Hasil APK otomatis muncul di folder
Download HP sebagai `NoctaSatpamLobby.apk`.

Kalau ada step yang gagal, script bakal berhenti dan nunjukin pesan error-nya
— tinggal copy-paste ke sini biar dibantu.

## Build lokal (opsional, kalau mau coba di Android Studio)

1. Buka folder ini di Android Studio (akan auto-sync Gradle).
2. Pastikan koneksi internet aktif saat sync pertama (download Gradle/AGP/SDK).
3. Run ke emulator/device, atau Build > Build Bundle(s)/APK(s) > Build APK(s).

## Keterbatasan yang perlu kamu tahu

- **TikTok downloader** bergantung pada API publik pihak ketiga (tikwm.com).
  Kalau API itu down/berubah, fitur ini bisa berhenti berfungsi — tinggal
  ganti endpoint di `MainActivity.java` (method `tiktokFetch`) kalau perlu.
- **HD Enhance foto** = upscale + sharpen biasa (bukan AI super-resolution),
  sesuai pilihan "enhance dasar offline" — kualitasnya standar, bukan ajaib.
- **HD Enhance video** butuh dukungan `canvas.captureStream` + `MediaRecorder`
  di WebView Android (umumnya tersedia di Android 7+ dengan WebView yang
  ter-update dari Play Store). Kalau device-nya pakai WebView sangat lama,
  fitur ini akan menampilkan pesan error yang jelas, bukan crash.
- Assets lobby (gambar solo/squad) bikin APK lumayan besar (~60MB) karena
  memang menyertakan seluruh 71 gambar asli — ini wajar untuk app jenis ini.
