# RTF Reader (Android)

Aplikasi Android offline untuk membuka dokumen `.rtf`.

## Fitur versi 1.0
- Memilih file RTF melalui pemilih dokumen Android.
- Dapat dipanggil dari File Manager melalui menu Open With jika aplikasi dikenali sebagai pembaca RTF.
- Menampilkan format umum: bold, italic, underline, strike-through, ukuran font, warna teks, paragraf/baris, tab, dan beberapa simbol RTF.
- Pencarian teks dan pengaturan ukuran huruf.
- Tidak meminta izin penyimpanan luas dan tidak memerlukan internet.

## Membuat APK
Build membutuhkan Android Studio (Hedgehog atau lebih baru), JDK 17 atau 21, Android SDK Platform 35, dan Android Gradle Plugin yang akan diunduh saat Gradle Sync.
1. Ekstrak ZIP.
2. Buka folder `RTFReader` di Android Studio.
3. Tunggu Gradle Sync selesai.
4. Pilih **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. APK debug berada di `app/build/outputs/apk/debug/app-debug.apk`.

## Catatan kompatibilitas
Parser ini menangani subset RTF yang umum. Dokumen RTF kompleks yang berisi tata letak kolom, tabel kompleks, gambar tertanam, objek OLE, header/footer, atau font khusus mungkin tidak tampil identik dengan Microsoft Word. Konten gambar/objek tidak dirender pada versi awal.

## Build tanpa komputer (GitHub Actions)
Folder `.github/workflows/build-apk.yml` berisi workflow untuk build cloud.
1. Dari browser HP, buat repository baru di https://github.com/new (misalnya `RTFReader`).
2. Aktifkan tampilan Desktop di browser bila perlu.
3. Unggah isi folder proyek ini ke repository (bukan file ZIP-nya). Pastikan folder `.github/workflows` ikut terunggah.
4. Buka tab **Actions**, pilih workflow **Build Android APK**, lalu tekan **Run workflow** jika build belum otomatis berjalan.
5. Setelah selesai, buka hasil run yang sukses, bagian **Artifacts**, unduh `RTFReader-debug-apk`.
6. Ekstrak ZIP artifact di HP lalu instal `app-debug.apk`. Jika diminta, izinkan instalasi aplikasi dari sumber tersebut.

Catatan: GitHub mungkin meminta verifikasi akun. Build dilakukan di server GitHub; HP hanya dipakai untuk mengunggah source dan mengunduh APK.
