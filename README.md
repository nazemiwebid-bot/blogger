# Blogger Studio (Android Studio - Kotlin & Jetpack Compose)

Aplikasi Android lengkap untuk mengelola **Blogger.com** menggunakan **Blogger API v3**.

## Fitur Utama (v1.1.0)
- **Statistik Total Blog**: Menampilkan total penayangan (*PageViews* `all`, `30DAYS`, `7DAYS` dari endpoint `blogs/{blogId}/pageviews`), total postingan, total halaman, dan total komentar.
- **Statistik Setiap Postingan**:
  - Ringkasan di setiap kartu postingan (jumlah komentar, jumlah kata, estimasi waktu baca, tanggal diperbarui).
  - Panel statistik **real-time** di bagian atas saat postingan atau halaman dibuka di Editor (Status, Komentar, Kata, Karakter, Estimasi Waktu Baca, Jumlah Gambar `<img>`, Jumlah Tautan `<a>`, Tanggal Terbit & Terakhir Diperbarui).
- **Mode HTML Nyaman (Dark IDE)**:
  - Tema gelap ramah mata dengan **nomor baris (line numbers)**.
  - Tombol **Rapikan (Auto-Format HTML)** untuk merapikan indentasi tag.
  - Toggle **Word Wrap / Scroll Horizontal**.
  - **Undo / Redo** langsung di editor.
  - Toolbar tag HTML lengkap (`<b>`, `<i>`, `<u>`, `<h2>`, `<h3>`, `<p>`, `<br>`, `<div>`, `<a>`, `<img>`, `<ul>`, `<ol>`, `<blockquote>`, `<pre>`, `<table>`, `<!-- -->`).
  - Bar status langsung (`Baris`, `Kata`, `Karakter`).
- **Pratinjau HTML lewat WebView**: Merender hasil tulisan HTML lengkap dengan CSS responsif sebelum dipublikasikan.
- **Halaman Statis (Pages)**: Buat, edit, publikasikan, kembalikan ke draf, dan hapus halaman.
- **Komentar (Comments)**: Baca dan moderasi komentar (`Setujui`, `Tandai Spam`, `Hapus Isi Saja`, `Hapus Permanen`) dengan filter `Semua`, `Live`, `Pending`, `Spam`. *(Fitur balas komentar via WebView telah dihapus.)*

## Cara Menjalankan di Android Studio
1. Ekstrak `BloggerStudioAndroid.zip`.
2. Buka Android Studio → **Open** → pilih folder `BloggerStudioAndroid`.
3. Tunggu Gradle Sync selesai (JDK 17, Android SDK 35).
4. **Setup Google Cloud Console (Wajib untuk Login Google):**
   - Buka https://console.cloud.google.com/ dan buat/pilih project.
   - Aktifkan **Blogger API v3** di *APIs & Services → Library*.
   - Atur **OAuth Consent Screen** (tambahkan scope `https://www.googleapis.com/auth/blogger` dan tambahkan email Anda sebagai *Test User*).
   - Dapatkan **SHA-1** debug keystore dari Android Studio (*Gradle → Tasks → android → signingReport*).
   - Buat **OAuth 2.0 Client ID** bertipe **Android** dengan:
     - Package name: `com.example.bloggerstudio`
     - SHA-1: hasil `signingReport` Anda.
5. Jalankan aplikasi di Emulator atau HP Android (Run ▶).

## Build Otomatis dengan GitHub Actions (Release • arm64-v8a)
Workflow `.github/workflows/android-build.yml` sudah dikonfigurasi untuk membangun **APK versi rilis** khusus arsitektur CPU **`arm64-v8a`**:
1. Push seluruh isi folder `BloggerStudioAndroid` ke repository GitHub Anda (branch `main` atau `master`).
2. Buka tab **Actions** → pilih **Build Android Release APK (arm64-v8a)** → klik **Run workflow** (atau otomatis berjalan saat *push*).
3. Setelah selesai, unduh APK di **Artifacts → BloggerStudio-release-arm64-apk** (`app-release.apk`).
4. *(Opsional untuk OAuth 2.0 & rilis permanen)*: Tambahkan GitHub Secrets berikut agar SHA-1 rilis selalu konsisten:
   - `RELEASE_KEYSTORE_BASE64` (isi file `.jks`/`.keystore` dalam format Base64)
   - `RELEASE_KEYSTORE_PASSWORD`
   - `RELEASE_KEY_ALIAS`
   - `RELEASE_KEY_PASSWORD`
   Jika belum diatur, build rilis tetap otomatis ditandatangani dengan *debug keystore* agar APK bisa langsung dipasang, dan nilai `SHA1` tercetak di log *Print Release APK SHA-1 & SHA-256*.
