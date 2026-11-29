# WarpCord Android (deneysel, v0.1)

Windows sürümünün Android karşılığı: **yalnızca Discord trafiğini** ücretsiz WARP tünelinden geçirir, gerisi doğrudan çıkar.
Google Play **yok**; APK olarak elle kurulur.

## Neden Android'de daha kolay
- `VpnService` + `IncludedApplications` ile **uygulama bazlı tünel** işletim sisteminin garantisi (Windows'taki süreç kurallarına gerek yok).
- Yönetici hakkı, TUN sürücüsü, SYSTEM görevi yok.
- Ses (UDP) da tünelden geçer (Windows DPI modunda doğrudan gidiyordu).

## 0.5.0 — motor değişti: sing-box libbox (reserved destekli)

Eski motor (`com.wireguard.android:tunnel`, vanilla wireguard-go) WARP'ın zorunlu `reserved` alanını gönderemiyordu; bu yüzden el sıkışma olsa bile trafik geçmiyordu. Artık tünel **sing-box çekirdeği (libbox)** ile çalışıyor:

- `android/app/libs/libbox.aar` — Go + NDK ile derlendi (arm64, ~19 MB AAR), `with_wireguard,with_quic,with_gvisor,with_clash_api`.
- `WarpVpnService` — `VpnService` + `PlatformInterface`: `openTun` (kapsam uygulamaları `addAllowedApplication` ile), `protect(fd)` ile WARP soketi döngüden korunuyor, arayüz izleyici + `getInterfaces` eklendi.
- `SingBoxConfig` — tun inbound (gvisor, auto_route), WARP endpoint'i **`reserved` üçlüsü** ile, DNS 1.1.1.1, `route.final=warp`.
- `WarpViewModel` — hesabı hazırlar, `commandServer.startOrReloadService(config, OverrideOptions())` ile başlatır, servis durumunu izler; 12 sn içinde açılmazsa durdurup hata verir.

### Doğrulama: WARP trafiği `reserved` ile gerçekten akıyor
`tools/check-warp-engine.ps1`, kayıtlı hesabı (reserved dahil) SOCKS + wireguard endpoint yapılandırmasına koyup gemi sing-box 1.14.4 ile çalıştırır ve SOCKS üzerinden Cloudflare trace çağırır. Bu makinedeki sonuç:

```
trace: ip=104.28.249.207 warp=on
SONUC: WARP motoru reserved ile trafik tasiyor.
```

Yani `reserved` alanı doğru yerde ve WARP egress'i çalışıyor — Android'in önceki "el sıkışma var, trafik yok" durumunun sebebi motordaki eksiklikti, yapılandırma değil.

**Not (yalnızca geliştirme):** Go 1.26 ile derlenen `sing-box.exe` bu Windows makinesinde `wsasendmsg: invalid pointer address` veriyor (Go 1.26 Windows UDP regresyonu); gemi 1.14.4 sürümü sorunsuz. Android/Linux bu Windows kod yolunu kullanmaz; libbox arm64 bu yüzden etkilenmiyor. Şüphe olursa libbox Go 1.25 + sabitlenmiş `x/mobile` ile yeniden derlenebilir.
### Doğrulama: yapılandırma gerçek sing-box ayrıştırıcısından geçti
`tools/check-android-config.ps1`, uygulamanın libbox'a verdiği JSON'u üretip aynı kaynaktan derlenmiş `sing-box check` ile denetler:

```
== sing-box check ==
SONUC: yapilandirma gecerli (reserved'li ve reserved'siz).
```

Doğrulananlar: `endpoints[0].type=wireguard` + `peers[0].reserved` (3 bayt), `inbounds[0].type=tun`/`auto_route`/`stack=gvisor`, `dns.servers` + `route.final=warp` + `hijack-dns`. IPv6 adresi eklenmiş varyant da geçti. Böylece şema hatası cihaza gitmeden yakalanıyor.
### Doğrulama: DPI yolu gerçekten çalışıyor
`tools/check-dpi-engine.ps1`, Android'in DPI moduyla aynı kuralı (`tls_record_fragment: true`) SOCKS inbound üzerinden çalıştırıp Discord API'yi çağırır. Bu makinedeki sonuç:

```
yanit (kod tls_toplam): 200 0.084285 0.189293
SONUC: DPI (tls_record_fragment) calisiyor, Discord API 200.
```

Yani parçalama TLS el sıkışmasını bozmuyor, API 200 dönüyor; aynı kural libbox içinde de çalışıyor.
### 0.6.5 — Otomatik modu artık WARP'ın engellendiğini öğreniyor
Hatta WARP el sıkışması çıkamıyorsa (Superonline/TT tipi DPI) Otomatik mod bunu fark edip DPI'ya geçer:

- `WarpBlockDetector` (3 test): motor günlüğündeki `failed to send handshake`, `handshake initiation`, `no recent network activity` satırlarını arar.
- Servis, tünel açıldıktan ~10 sn sonra `filesDir/singbox.log` sonunu bir kez tarar ve sonucu `warpBlocked` akışıyla duyurur.
- Otomatik mod: bayrak gelirse **DPI'ya geçer** ve `warpBlocked` kalıcılaşır; sonraki bağlantılarda doğrudan DPI kullanılır. "Onar" bayrağı sıfırlar.
- WARP elle seçilmişse bilgi bandı: "WARP bu hatta engelli — DPI modunu seç".
- Sürüm 6.6.5 (code 20), 78 test.
### 0.6.4 — yanlış alarmlar kaldırıldı
Kullanıcı "her şey çalışıyor ama iki uyarı çıkıyor" dedi; ikisi de ölçüm hatasıydı:

1. **"Discord API erişilemedi: Connection reset"** — probe **tünelin dışından** (uygulama tünelden muaf) çalışıyor; hat Discord TLS'ini resetlediği için bu hata *beklenen*. Artık ERROR/WARN değil, yalnızca durum değişiminde tek satır bilgi: `doğrudan hat: Discord API yanıt vermiyor (hat engelli olabilir)`.
2. **"Tünel açık ama veri akmıyor"** — sayaç `Libbox.newConnections()` üzerinden geliyor ve bağlantı bildirmediğinde bunu "hat engelli" sanıyorduk; ayrıca WARP çalışırken otomatik DPI'ya geçiyordu. Artık:
   - Otomatik DPI geçişi **kaldırıldı** (yalnızca kayıt başarısız olursa devreye girer).
   - Uyarı için **motorun en az bir bağlantı bildirmesi** şart; bağlantı yoksa "henüz veri görünmüyor" nötr metni kullanılır ve eşik 30 sn.
   - Gecikme etiketi "Hat (doğrudan)".
- Sürüm 6.6.4 (code 19), 75 test.
### 0.6.3 — "kes" gerçekten kesiyor + sağlayıcı tazeleniyor
- **Asıl kesme hatası bulundu**: `establish()` sonrası `detachFd()` fd'nin sahipliğini motora devrediyor; `ParcelFileDescriptor.close()` bu yüzden **hiçbir şey yapmıyordu** ve VPN arayüzü açık kalıyordu (anahtar simgesi). Artık ham fd numarası saklanıyor ve kesme sırasında `ParcelFileDescriptor.adoptFd(fd).close()` ile **doğrudan kapatılıyor**; `onDestroy` da aynısını yapıyor. Günlükte `tun fd=…` / `tun fd kapatıldı (…)` görünür.
- **Sağlayıcı**: önbellek 6 saatten **15 dakikaya** indi ve **her bağlantıda yenileniyor** — telefon Wi‑Fi/mobil veri değiştirdiğinde etiket de değişir. (Not: Superonline fiber çoğunlukla TT AS9121 üzerinden çıkar; etiket IP'nin kayıtlı sahibini gösterir.)
- Sürüm 6.6.3 (code 18), 74 test.
### 0.6.2 — cihaz logundan üç kök neden (DNS, kapsam listesi, ISP DNS zehri)
Yeni cihaz logu (Pixel 10 Pro XL, Android 17) üç sorunu net gösterdi:

1. **`no available network interface`**: `auto_detect_interface` açıktı ve libbox arayüz keşfedemeyince DNS bile çözülemiyordu. Kapatıldı — WarpCord zaten tünel dışında olduğu için motorun soketleri doğrudan çıkıyor.
2. **`addAllowedApplication already called`**: Android, izin listesi ile ret listesini birlikte kabul etmiyor; kendi paketimizi dışlama sessizce başarısız oluyordu. Artık **tek strateji** seçiliyor: kapsam boşsa yalnızca `addDisallowedApplication(WarpCord)`, doluysa yalnızca `addAllowedApplication(...)`.
3. **DNS zehirlenmesi**: cihazda `discord.com` → `195.175.254.2` (TT block sayfası) çözülüyordu; TLS "trust anchor" hatası bundandı. İki katman eklendi:
   - Tünel DNS'i artık **DoH** (`https://1.1.1.1/dns-query`).
   - Uygulamanın kendi istekleri (kayıt, güncelleme, probe) **DoH çözücü** kullanıyor (`Doh.kt`, 10 dk önbellek, 3 test).
- Arayüz keşfi ve izleyici artık günlüğe yazılıyor (`arayüz: 2 (wlan0,tun0)`, `arayüz izleyici kayıtlı`).
- Sürüm 6.6.2 (code 17), 74 test.
### 0.6.1 — kapsam ve ölçüm etiketi dürüstleşti
- WarpCord kendi paketi tünelden **dışlandığı** için kapsam özetinden de çıkarıldı (eskiden "Discord, 3 tarayıcı, WarpCord" yazıyordu).
- Gecikme etiketi **"Discord API (doğrudan)"**: uygulama tünelde olmadığı için bu ölçüm hattın kendisini gösterir; yanıltıcı "tünel gecikmesi" izlenimi kaldırıldı.
- Kapsam seçilmediği/kurulu olmadığı durumlar sadeleştirildi (`included` artık kendini eklemiyor).
- Sürüm 6.6.1 (code 16), 70 test.
### 0.6.0 — motor seçimi: WARP / DPI / Otomatik
Hat WARP'ı engellediğinde Android'in eli kolu bağlı kalmasın diye sing-box'ın **yerleşik `tls_record_fragment`** kuralı kullanıldı; ayrı bir `warp-frag` gerekmiyor.

- **MOTOR** satırı: `Otomatik · WARP · DPI`.
  - `WARP`: wireguard endpoint + `reserved` (mevcut yol).
  - `DPI`: endpoint yok; tun → `direct` çıkış, Discord paketleri ve `discord.*` alan adları için `tls_record_fragment: true`.
  - `Otomatik`: WARP ile başlar; kayıt yapılamazsa **hemen**, tünel açılıp 15 sn boyunca veri geçmezse **otomatik olarak DPI'ya geçer** (bir kez, döngü yok).
- DPI'da paket kuralı eşleşsin diye `findConnectionOwner` uygulandı (Android 10+ `getConnectionOwnerUid`); eski sürümlerde alan adı kuralları devrede.
- İki yapılandırma da gerçek ayrıştırıcıyla doğrulandı: `SONUC: yapilandirma gecerli (WARP reserved'li/reserved'siz + DPI).`
- Sürüm 6.6.0 (code 15), 70 test.
### 0.5.7 — "veri akmıyor" uyarısı ve yeniden bağlanma yarışı
- `TunnelWatchdog`: tünel açık ama ilk **15 saniyede** hiç bayt geçmediyse arayüz sarı bir uyarı gösterir: "Tünel açık ama veri akmıyor — hat WARP'ı engelliyor olabilir." Böylece yeşil "BAĞLI" yanılsaması yerine gerçek durum görünür (5 test).
- Bağlantı kesilirken yeniden bağlanma yarışı kapatıldı: kapatma sürerken `startTunnel` en fazla 3 sn bekler, yarım kapanmış komut sunucusuna bağlanmaz.
- Sürüm 6.5.4 (code 14), 66 test.
### 0.5.6 — "Bağlantıyı kes" artık gerçekten kesiyor
Şikâyet: kes denince tünel kapanmıyor, durum çubuğunda **anahtar (VPN) simgesi** kalıyordu. Üç neden vardı:

1. **Servis kendini yeniden başlatıyordu**: `START_STICKY` + kayıtlı config yüzünden kes komutundan sonra servis tekrar ayağa kalkıp bağlanıyordu. Artık `ACTION_STOP` geldiğinde kayıtlı config **siliniyor** ve `START_NOT_STICKY` dönülüyor.
2. **Tun arayüzü kapanmıyordu**: önce `libbox.close()` çağrılıyordu; bu bloklarsa `establish()` fd'si hiç kapanmıyor, VPN simgesi kalıyordu. Artık **önce fd kapatılıyor** (arayüz anında düşer), libbox kapatma **arka plan iş parçacığında** yapılıyor.
3. **Arayüz yalan söylüyordu**: VM keser kesmez `IDLE` yapıyordu. Artık `DISCONNECTING` durumunda servisten `DOWN` bekleniyor; 5 sn içinde gelmezse `stopService()` ile zorlanıyor.

`onDestroy` da fd'yi ve bildirimi temizliyor. Sürüm 6.5.3 (code 13), 61 test.
### 0.5.5 — motor günlüğü TANI raporunda
- sing-box günlüğü artık `filesDir/singbox.log` dosyasına yazılıyor (`log.output`); **TANI** raporu bu dosyanın son 60 satırını `--- engine log ---` başlığı altında ekliyor.
- Böylece cihazda el sıkışma/DNS/rota hataları (`endpoint/wireguard: failed to send handshake`, `dns: ...`) doğrudan rapora düşüyor; adb gerekmiyor.
- `experimental.cache_file` kapatıldı (tünelde gereksiz dosya yazımı yok). Yapılandırma `sing-box check` ile yine doğrulandı.
- Sürüm 6.5.2 (code 12), 61 test.
### 0.5.4 — cihaz günlüğünden gelen üç düzeltme
Telefondan gelen 6.4.2 günlüğü tünelin açıldığını ama şunları gösterdi:

1. **DNS ölüyordu**: `tun` arayüzüne hiç DNS sunucusu eklenmiyordu; cihaz `api.cloudflareclient.com` için `No address associated with hostname` alıyordu. `openTun` artık libbox'tan DNS gelmezse **1.1.1.1 + 8.8.8.8** ekliyor ve günlüğe yazıyor.
2. **Durdurunca tun kapanmıyordu**: `establish()` fd'si tutulmuyordu; servis durunca arayüz sistemde kalıp DNS'i ölü tünele yönlendiriyordu. FD saklanıyor ve `stopTunnel`'da **kapatılıyor**.
3. **Kendi trafiğimiz tünele giriyordu**: kapsam "tüm uygulamalar" iken WarpCord da tünelden geçiyor, kayıt/güncelleme istekleri kilitleniyordu (`kayıt denemesi başarısız: timeout`). `addDisallowedApplication(packageName)` ile **kendi paketimiz her zaman tünel dışında**.

Ayrıca: `protect()` ilk çağrısı günlüğe yazılıyor (`libbox soketi korundu`), ilk trafikte `trafik akıyor: ↑… ↓…` satırı düşüyor, motor sürümü `libbox 1.14.6` olarak gösteriliyor. Sürüm 6.5.1 (code 11).
### 0.5.4 — gerçek trafik sayacı
- `TrafficTracker`: `Libbox.newConnections()` + `ConnectionEvents` ile tüm bağlantıların `uplinkTotal`/`downlinkTotal` toplamı 2 sn'de bir okunuyor; kapanan bağlantılar da toplamda kaldığı için sayaç düşmüyor.
- Servis `Traffic` akışını yayınlıyor, arayüz `↑/↓` satırını canlı gösteriyor (artık `0 B` değil).
- Sürüm 6.5.0 (code 10).
### 0.5.3 — süreç ölümünden sonra toparlanma + CI sözleşmesi
- Android `START_STICKY` servisi süreç öldürülünce **null intent** ile yeniden başlatır; son yapılandırma ve kapsam `SharedPreferences`'tan geri yükleniyor (`ServiceAction`, 6 test). Kayıt yoksa servis temiz kapanıyor.
- CI'da **APK sözleşme kontrolü**: paket adı, sürüm, minSdk 26, targetSdk 35, `lib/arm64-v8a/libgojni.so`, `classes.dex` doğrulanmadan artifact yüklenmiyor.
- 60 birim testi.
### 0.5.2 — tanı raporu ve motor sürümü
- **TANI düğmesi**: tek dokunuşla rapor panoya kopyalanır — sürüm, motor (`libbox x.y.z`), cihaz/Android/ABI, durum, uç, gecikme, sağlayıcı, kapsam, son hata ve günlük. Özel anahtar/token **asla** rapora girmez (test edilir).
- Motor sürümü artık `Libbox.version()`'dan okunuyor ve alt bilgi/Hakkında'da görünüyor.
- libbox günlük seviyesi `info` (cihazda teşhis için `libbox:` satırları daha ayrıntılı).
- 54 birim testi.
### 0.5.1 — bağımlılık azaltma ve boyut
- WireGuard AAR'ı tamamen çıkarıldı: WARP anahtar üretimi artık kendi **X25519**'ümüzle (`Curve25519.kt`, RFC 7748 test vektörleriyle doğrulanmış). Böylece `libwg*.so` (2.7 MB) ve kullanılmayan motor kodu APK'dan çıktı.
- libbox yalnızca `with_wireguard,with_gvisor` etiketleriyle, `-s -w` ile yeniden derlendi.
- APK: **62.5 MB → 56.1 MB**, sürüm 6.4.1 (code 7), **52 birim testi**.
Kurulum: aynı APK (üzerine kurulur). Cihaz testi için adım adım kılavuz: [ANDROID-TEST.md](ANDROID-TEST.md). Bu sürüm **cihazda doğrulanmadı**; ilk açılışta hata olursa günlükteki `libbox:` satırları belirleyici olacak.
## ⚠️ Durum: tünel şu an WARP trafiği taşımıyor (motor sınırı)

0.3.0'a kadar "hiçbir uç yanıt vermedi" hatası alınıyordu. Bu makinede yapılan ölçümler kesin nedeni gösterdi:

| Deney | Sonuç |
|---|---|
| Yeni hesap, **etkinleştirilmemiş** (`warp_enabled=false`) | Hiçbir uçta el sıkışma yok |
| Aynı hesap, `PATCH /reg/{id}` + Bearer ile **etkinleştirildikten** sonra | El sıkışma **tamam**, tünelden HTTP **200** |
| Etkin hesap, **`reserved` alanı olmadan** | El sıkışma tamam ama **trafik geçmiyor** (HTTP 000) |

Yani iki gerçek var:
1. Kayıttan sonra cihaz **etkinleştirilmeli** (`warp_enabled=true`) — 0.4.0'da eklendi.
2. WARP, WireGuard el sıkışmasında **`reserved` (client_id'nin ilk 3 baytı)** alanını istiyor. Masaüstü sürümü sing-box kullandığı için bunu gönderiyor.

Android'de kullandığımız `com.wireguard.android:tunnel` kütüphanesi **vanilla wireguard-go**'dur ve `reserved` desteklemez
(AAR'da ne Java ne JNI/UAPI tarafında "reserved" yok; JNI yüzeyi: `wgTurnOn/wgTurnOff/wgGetConfig/...`).
Bu yüzden bu motorla Android'de WARP **çalıştırılamaz**.

### Çözüm seçenekleri
1. **sing-box libbox'a geçiş** (SFA'nın çekirdeği): `reserved` destekli, per-app kuralları da var. AAR yayınlanmıyor;
   Go + gomobile ile kaynaktan derlenmesi gerekiyor (`gomobile bind ./experimental/libbox`), ardından tünel katmanının
   `Libbox` API'sine taşınması (VpnService, PlatformInterface, config JSON). Doğru çözüm ama ciddi iş ve cihazda test şart.
2. **Windows sürümünde kalma**: Android tarafını "tanılama/arayüz" olarak bırakmak.

Bu bölüm, seçenek 1 uygulanana kadar geçerlidir.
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
