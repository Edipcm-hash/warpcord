# WarpCord Android - surum arsivi

Bu klasor, yayinlanmis Android yapilarinin yerel arsividir. **Yeni kurulum icin en ustteki (en yeni) surumu kullan.**

| Dosya | Surum | versionCode | Boyut | SHA-256 (ilk 16) |
|---|---|---|---|---|
| `WarpCord-0.6.5.apk` | 6.6.5 | 20 | 56.1 MB | `d5cfe7c6c3474267...` |
| `WarpCord-0.6.4.apk` | 6.6.4 | 19 | 56.1 MB | `dade36f752b1af91...` |
| `WarpCord-0.6.3.apk` | 6.6.3 | 18 | 56.1 MB | `f97a874257d687cf...` |
| `WarpCord-0.6.2.apk` | 6.6.2 | 17 | 56.1 MB | `df5e9f3aa7281d80...` |
| `WarpCord-0.6.1.apk` | 6.6.1 | 16 | 56.1 MB | `05535988889406a0...` |
| `WarpCord-0.6.0.apk` | 6.6.0 | 15 | 56.1 MB | `b464c638842cf166...` |
| `WarpCord-0.5.7.apk` | 6.5.4 | 14 | 56.1 MB | `343b71ba488e6031...` |
| `WarpCord-0.5.6.apk` | 6.5.3 | 13 | 56.1 MB | `bfc4fb035cd3b49a...` |

## Notlar
- Hepsi **arm64**, minSdk 26, `com.edpcmhash.warpcord`, gelistirme anahtariyla imzali (`CN=WarpCord Dev`).
- Uzerine kurulum yapilabilir; ayarlar ve kayitli cihaz korunur.
- APK'lar `.gitignore` ile repo disinda; bu dosya izlenir.

## Surum nasil eklenir
`gradlew :app:assembleRelease` sonrasi `tools/archive-apk.ps1` calistir; tablo ve SHA-256 otomatik guncellenir.