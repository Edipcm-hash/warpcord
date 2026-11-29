# Android cihaz testi — adım adım

Bu kılavuz, WarpCord Android'in (`0.5.x`, sürüm 6.4.x) telefonda nasıl doğrulanacağını ve sorun çıkarsa hangi kaydın gerektiğini anlatır.

## 1. Kurulum

1. `WarpCord-android-<sürüm>.apk` dosyasını telefona kopyala (USB, Drive, Telegram…).
2. Dosyayı aç → "Bilinmeyen kaynaklara izin ver" → kur. Önceki sürümün üzerine kurulur.
3. Uygulama arm64 içindir; 32-bit (armeabi-v7a) cihazlarda kurulmaz.

## 2. Bağlanma

1. Kapsamı seç: **Discord uygulaması** (kuruluysa önerilir) veya **Tarayıcılar** veya **Tüm uygulamalar**.
2. **BAĞLAN** → Android'in VPN izni penceresinde **Tamam**.
3. Durum panelinde sırayla `BAĞLANIYOR…` → `BAĞLI`, gecikme `xx ms` görünmeli.
4. Discord'u aç; mesajlar/görseller akıyorsa tünel çalışıyor.

## 3. Sorun çıkarsa: TANI raporu

Uygulamada **TANI** düğmesine bas — rapor panoya kopyalanır:

```
WarpCord Android
version: 6.4.3 (9)
engine: libbox 1.14.x
device: <üretici> <model>
android: 14 (sdk 34)
abi: arm64-v8a
phase: ERROR
endpoint: 162.159.192.9:2408
latency: —
provider: AS9121 · ...
scope: Discord, 2 tarayıcı, WarpCord
error: libbox: ...
--- log ---
... libbox: satırları ...
```

Bu metni olduğu gibi paylaş. **Özel anahtar/token içermez.**

## 4. adb ile ayrıntılı kayıt (isteğe bağlı)

Telefonu USB ile bağla, geliştirici seçeneklerinde USB hata ayıklamayı aç:

```bash
adb logcat -c
adb logcat | grep -iE "warpcord|libbox|sing-box|VpnService"
```

Bağlanmayı dene, 10 sn bekle, çıktıyı kaydet:

```bash
adb logcat -d > warp-$(date +%Y%m%d-%H%M).txt
```

## 5. Hata mesajlarına göre ne anlama gelir

| Günlük satırı | Anlamı | Sonraki adım |
|---|---|---|
| `libbox: servis start` / `restored` | Servis başladı | — |
| `libbox: libbox: ... permission` | VPN izni verilmemiş | İzni tekrar ver |
| `tun arayüzü kurulamadı` | `establish()` başarısız (başka VPN açık olabilir) | Diğer VPN uygulamalarını kapat |
| `endpoint/wireguard: failed to send handshake` | UDP engelli | Wi-Fi/mobil veri değiştir, tekrar dene |
| `tunnel açılmadı (12 sn)` | el sıkışma tamamlanmadı | Hat DPI'ı WARP'ı engelliyor olabilir |
| `kayıt başarısız: HTTP 429` | Cloudflare hız sınırı | Birkaç dakika sonra tekrar dene |
| `No address associated with hostname` | DNS tünelde cevapsız | 0.5.4+ DNS fallback içerir; hâlâ olursa TANI gönder |
| `libbox soketi korundu` yok | `protect` çağrılmadı, döngü riski | 0.5.4+ ile tekrar dene, logu gönder |

## 6. Beklenen davranış

- Tünel yalnızca seçilen uygulamaları kapsar; diğer trafik doğrudan gider.
- Ekran kapanınca bildirimde "Discord tüneli açık" görünür.
- Uygulama süreçten düşse bile servis son yapılandırmayla geri gelir (`START_STICKY`).
- Trafik sayacı (`↑/↓`) bağlantı açıldıkça artar; 2 saniyede bir güncellenir.

## 7. Test kaydini geliştiriciye iletirken

Şunları ekle:

1. TANI raporu (panodan).
2. `adb logcat` çıktısı (varsa).
3. Telefon modeli + Android sürümü (raporda var).
4. Hangi kapsamda denendiği (Discord / Tarayıcılar / Tümü).
5. Wi-Fi mi mobil veri mi.
