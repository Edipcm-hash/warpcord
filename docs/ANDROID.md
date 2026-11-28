# WarpCord Android (deneysel, v0.1)

Windows sürümünün Android karşılığı: **yalnızca Discord trafiğini** ücretsiz WARP tünelinden geçirir, gerisi doğrudan çıkar.
Google Play **yok**; APK olarak elle kurulur.

## Neden Android'de daha kolay
- `VpnService` + `IncludedApplications` ile **uygulama bazlı tünel** işletim sisteminin garantisi (Windows'taki süreç kurallarına gerek yok).
- Yönetici hakkı, TUN sürücüsü, SYSTEM görevi yok.
- Ses (UDP) da tünelden geçer (Windows DPI modunda doğrudan gidiyordu).

## Kurulum
1. GitHub Releases'ten `WarpCord-android.apk` indir (etiketli sürümlerde CI ekler).
2. Telefonda "bilinmeyen kaynaklara izin ver" → kur.
3. Aç → **Bağlan** → Android'in VPN izni penceresini onayla.
4. Discord kurulu olmalı; tünel açılınca Discord'u yeniden başlat.

Yükseltme: aynı imzayla yeni APK'yı üzerine kur (ayarlar/kayıt korunur).

## Ne var
- Ücretsiz WARP cihaz kaydı (masaüstüyle aynı API/akış), cihaz `SharedPreferences`'ta saklanır ve yeniden kullanılır.
- WireGuard tüneli (`com.wireguard.android:tunnel`), `IncludedApplications = com.discord, com.edpcmhash.warpcord`.
- Canlı durum: uç, Discord gecikmesi, ↑/↓ trafik, süre; renkli halka ve kartlar.
- Günlük paneli (renk kodlu, kopyala/sil), "Onar" (kaydı sıfırla + yeniden bağlan), güncelleme denetimi (GitHub Releases).
- TR/EN arayüz (sistem diline göre).

## Kapsam (hangi uygulamalar tünellenir)
Tünel, `IncludedApplications` ile **yalnızca seçilen** uygulamaları yakalar; gerisi doğrudan çıkar.

| Seçim | Ne olur |
|---|---|
| **Discord uygulaması** (varsayılan açık) | Uygulama trafiği WARP'tan çıkar (metin, ses, gateway) |
| **Tarayıcılar** | Chrome/Firefox/Samsung/Edge/Brave/Opera/Yandex/DuckDuckGo/Vivaldi **kurulu olanlar** tünellenir → `discord.com` web istemcisi çalışır |
| İkisi de kapalı | Bağlantı reddedilir ("kapsam seçilmedi") |

Discord uygulaması yoksa ve tarayıcı seçiliyse uygulama bağlanmaya izin verir; TR'de Play'de Discord olmadığı için bu yol önemli.

### 0.3.0 — tarayıcı bağlantısı düzeltmesi
- **IPv6 rotası eklendi**: `AllowedIPs` yalnızca `0.0.0.0/0` idi; tarayıcı AAAA kaydı alıp IPv6'ya gidince trafik tünelin dışında kalıp karadelikte donuyordu. Hesapta IPv6 adresi varsa artık `::/0` da rotalanıyor.
- **Uç sızdırmazlığı**: bağlanınca WireGuard el sıkışması (rx>0) ve HTTP testi doğrulanıyor; uç yanıt vermezse sıradaki aday deneniyor (162.159.192/193/195, 188.114.96–99; portlar 2408/500/1701/4500). Hiçbiri olmazsa tünel kapatılıp net hata gösteriliyor — böylece tarayıcı yarım bağlantıda bırakılmıyor.
- **"Tüm uygulamalar" kapsamı**: per-app yakalama sorun çıkarırsa tek anahtarla tüm trafik tünelden geçer.
- **Tarayıcı listesi genişledi**: Chrome beta/dev/canary, Firefox Nightly (Fenix), Kiwi, UC Browser eklendi; kapsam kartında **algılanan tarayıcı adları** yazıyor.
- Çalışan uç cihazda saklanıyor; sonraki bağlantı doğrudan onunla kuruluyor.
- 44 birim testi (IPv6 rota, uç listesi, tüm-uygulama kapsamı testleri eklendi).

### 0.2.0 — arayüz yenilendi
- Sistem splash ekranı + kademeli giriş animasyonu, dönen durum halkası, basınca küçülen düğmeler.
- Edge-to-edge güvenli alan: içerik artık üstten taşmıyor.
- Canlı durum tek kartta satır satır; kapsam anahtarları kompakt; günlük paneli sabit yükseklikte.
- `UiScreenshotTest` ile üç durumun görüntüsü depoda (`docs/android-*.png`).

### 0.1.1 düzeltmeleri
- **"Discord kurulu değil" hatası**: Android 11+ paket görünürlüğü kuralı. Manifest'e `com.discord` ve tarayıcı paketleri için `<queries>` eklendi; artık kurulu uygulamalar doğru algılanıyor.
- Kapsam kartı: Discord / Tarayıcılar seçimi, kurulu sayısı ve özet; seçim kalıcı.
- Discord zorunluluğu kaldırıldı: tarayıcı seçiliyse bağlanır.
## Sınırlar (dürüst liste)
- Yalnızca **WARP** modu var; Windows'taki DPI (TLS parçalama) modu port edilmedi.
- Proxy yok: IP gizlenmez, yalnızca Discord akışı WARP'tan çıkar.
- Uygulama içi otomatik güncelleme yok; yeni APK'yı indirip kurman gerekir.
- Play dışı dağıtım: ilk kurulumda "bilinmeyen kaynak" izni gerekir.
- Emülatörde x86_64 desteği yok (APK yalnızca `arm64-v8a`, `armeabi-v7a`).

## Arayüz

| Bağlı değil | Bağlı | Sorun |
|---|---|---|
| ![Boşta](android-idle.png) | ![Bağlı](android-connected.png) | ![Sorun](android-problem.png) |

- **Açılış**: sistem splash ekranı (logo + 700 ms solma) → ardından içerik sırayla belirir (başlık, halka, düğmeler, kapsam, durum, günlük) ve arka plandaki renk lekeleri yavaşça kayar.
- **Halka**: bağlıyken dönen gradyan yay; bağlanırken nabız atışı; sorun durumunda kırmızı-amber.
- **Güvenli alan**: edge-to-edge açık; tüm içerik `WindowInsets.safeDrawing` ile durum çubuğu/çentik/navigasyon çubuğunun altında kalmıyor (bu, üstten taşmayı düzelten değişiklik).
- **Kapsam**: iki kompakt anahtar (Discord / Tarayıcılar); kurulu olmayan uygulama "yok" olarak soluk gösterilir.
- **Canlı durum**: uç, gecikme, trafik, süre tek kartta satır satır (değerler kısalmıyor).
- **Günlük**: renk kodlu, kopyala/sil; arayüzden bağımsız 400 satırlık tampon.
- Ekran görüntüleri JVM'de Robolectric + Compose test ile üretilir (`UiScreenshotTest`), telefona gerek yok.
## Derleme
```bash
cd android
./gradlew :app:testDebugUnitTest     # 25 birim testi
./gradlew :app:assembleDebug         # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease       # R8 ile küçültülmüş, ~6.4 MB
```
Gereksinimler: JDK 17+, Android SDK (platform 35, build-tools 35). `ANDROID_HOME` yeterlidir.

### İmza
Repoda sabit bir **geliştirme anahtarı** var (`android/keystore/warpcord-dev.jks`, parola `warpcord-dev`, alias `warpcord`).
Bilinçli bir tercih: CI her seferinde aynı anahtarla imzalasın ki yeni APK eskisinin **üzerine kurulabilsin**.
Bu anahtar yalnızca Play dışı, elle kurulum içindir; sırrı yoktur ve herkesle paylaşılır.

Kendi özel anahtarını kullanmak istersen CI'da şu secret'ları tanımla (varsa dev anahtarını ezer):
```
WARPCORD_KEYSTORE_BASE64, WARPCORD_KEYSTORE_PASSWORD, WARPCORD_KEY_ALIAS, WARPCORD_KEY_PASSWORD
```

CI: `.github/workflows/android.yml` — birim testleri → APK → artifact; etikette release'e `WarpCord-android.apk` ekler.

## Mimari
| Dosya | İş |
|---|---|
| `data/WarpAccount.kt` | Kayıt cevabını hesaba çevirir; port/CIDR normalizasyonu (canlı API `host:port`, `v4:0`, CIDR'siz adres döndürüyor) |
| `data/Registration.kt` | Cloudflare `/reg` çağrısı (masaüstüyle aynı gövde/başlıklar, 3 uç sürümü) |
| `data/WarpConfig.kt` | wg-quick metni + `IncludedApplications`; `looksValid` doğrulaması |
| `tunnel/TunnelController.kt` | `GoBackend` sarmalayıcı: up/down, istatistik, sürüm |
| `net/Prober.kt` | Discord gecikmesi, DoH çözümleme, GitHub sürüm denetimi |
| `warp/WarpViewModel.kt` | Durum makinesi: kayıt → yapılandırma → tünel → izleme |
| `ui/*` | Compose arayüz (koyu gradyan, camgöbeği/mor vurgular), TR/EN tablo |
