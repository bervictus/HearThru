# HearThru Google Play Store Yayınlama Rehberi (v1.0.0)

Bu rehber, **kişisel (Personal) Google Play Console** hesabıyla **HearThru** (`com.bervictus.hearthru`, v1.0.0) uygulamasını sıfırdan Play Store'a yükleyip 14 günlük kapalı test sürecini tamamlaman için hazırlandı.

---

## Hazır Dosyaların Konumu

| Dosya | Açıklama |
| :--- | :--- |
| `app/build/outputs/bundle/release/app-release.aab` | Play Store'a yüklenecek imzalı Release paket (v1.0.0, `versionCode = 1`) |
| `play_store/icon_512x512.png` | Mağaza uygulama ikonu (`512x512`) |
| `play_store/feature_graphic_1024x500.png` | Mağaza vitrin görseli (`1024x500`) |
| `play_store/store_listing_5_locales.md` | 5 dilde (TR, EN, DE, FR, ES) kopyala-yapıştır mağaza metinleri |
| `docs/privacy-policy.html` | GitHub Pages uyumlu TR/EN Gizlilik Politikası |
| `docs/index.html` | GitHub Pages kök yönlendirme sayfası |

> **Önemli:** Yayına çıkmadan önce `docs/privacy-policy.html` içindeki `destek@bervictus.com` adresini kendi gerçek destek e-posta adresinle değiştir.

---

## 1. Google Play Console Hesabını Aç

1. [play.google.com/console](https://play.google.com/console/) adresine git.
2. **Kişisel (Personal)** hesap türünü seç.
3. Tek seferlik **25 USD** kayıt ücretini öde.
4. Kimlik doğrulaması için kimlik belgesi ve adres bilgilerini tamamla (onay genelde birkaç saat ile birkaç gün sürer).
5. Geliştirici adı ve iletişim e-posta adresini gir.

> **Not:** Kasım 2023 sonrası açılan tüm kişisel hesaplarda, **Üretim (Production)** kanalını açmak için en az **12 test kullanıcısının kesintisiz 14 gün** boyunca kapalı teste kayıtlı kalması zorunludur.

---

## 2. Gizlilik Politikasını GitHub Pages ile Yayınla

1. GitHub'da herkese açık (public) yeni bir repo aç (örneğin `hearthru-legal`).
2. `docs/privacy-policy.html` ve `docs/index.html` dosyalarını reponun köküne veya `docs/` klasörüne yükle.
3. Repo içinde **Settings → Pages** bölümüne git:
   - Source: `Deploy from a branch`
   - Branch: `main` / klasör: `/ (root)` veya `/docs`
4. Birkaç dakika içinde HTTPS linkin hazır olur (örnek: `https://<kullanici-adin>.github.io/hearthru-legal/privacy-policy.html`).
5. Bu linki tarayıcıda açıp TR/EN geçişinin çalıştığını kontrol et ve Play Console'da **Uygulama İçeriği → Gizlilik Politikası** alanına yapıştır.

---

## 3. Uygulamayı Oluştur ve Mağaza Girişini Doldur

Play Console'da **Uygulama Oluştur**:
- Uygulama adı: `HearThru`
- Varsayılan dil: `Türkçe (Türkiye)` veya `English (United States)` (5 dili de ekleyeceğiz)
- Uygulama / Oyun: **Uygulama**
- Ücretsiz / Ücretli: **Ücretsiz**

Ardından **Ana Mağaza Girişi** bölümünde:
1. `play_store/icon_512x512.png` dosyasını **Uygulama Simgesi** alanına yükle.
2. `play_store/feature_graphic_1024x500.png` dosyasını **Öne Çıkan Görsel (Feature Graphic)** alanına yükle.
3. **Telefon Ekran Görüntüleri** (en az 2, önerilen 4–6 adet, 9:16 oran):
   - Ekran 1: Radar ekranı aktif dinleme halinde (kulaklık bağlı)
   - Ekran 2: Uyarı algılandığında açılan acil uyarı kartı (`SUSTUR` + `+5 sn`)
   - Ekran 3: Canlı `Çevreyi Duy` ve profil seçici görünümü
   - Ekran 4: Geçmiş sekmesi (filtreler ve istatistik kartları)
   - Ekran 5: Ayarlar sekmesi (Hassasiyet ve Sessiz Saatler)
   - Ekran 6: Açık tema veya Ana Ekran Widget görüntüsü
4. **Çevirileri Yönet** kısmından `tr-TR`, `en-US`, `de-DE`, `fr-FR` ve `es-ES` dillerini ekleyip `play_store/store_listing_5_locales.md` içindeki metinleri yapıştır.
5. Kategori önerisi: **Araçlar (Tools)** veya **Erişilebilirlik / Yardımcı Araçlar**.

---

## 4. Zorunlu Politika ve Beyan Formları (Uygulama İçeriği)

### A. Veri Güvenliği (Data Safety)
- Uygulamanız gerekli kullanıcı verilerini topluyor veya paylaşıyor mu? → **Hayır** (v1.0.0 tamamen internetsizdir ve `INTERNET` izni yoktur).

### B. Reklamlar
- Uygulamanız reklam içeriyor mu? → **Hayır, uygulamam reklam içermiyor** (v1.0.0 için).

### C. Uygulama Erişimi
- Tüm özelliklere özel bir giriş / hesap olmadan erişilebilir → **Tüm işlevler kısıtlama olmadan kullanılabilir**.

### D. İçerik Derecelendirme (IARC)
- E-posta adresini gir, kategori olarak **Yardımcı Araç / Üretkenlik** seç. Şiddet, kumar, kullanıcı etkileşimi vb. tüm sorulara **Hayır** yanıtı ver (sonuç genelde PEGI 3 / Everyone olur).

### E. Hedef Kitle ve İçerik
- Önerilen yaş aralığı: **13–15, 16–17, 18+** (13 yaş altını işaretleme; böylece ek Aile Politikası incelemesine girmezsin).

### F. Ön Plan Hizmeti İzni (`FOREGROUND_SERVICE_MICROPHONE`)
Play Console bu izin için **gerekçe metni** ve **kısa bir demo video** (liste dışı YouTube linki) ister.

**İngilizce açıklama (önerilen):**
> HearThru is an ambient sound awareness and live pass-through utility for headphone users. It uses a foreground service with the `microphone` type so that real-time, on-device hazard detection (car horns, sirens, doorbells, alarms, human calling) and optional live ambient pass-through keep working reliably when the screen is locked or while the user listens to music in another app. A persistent notification is always visible while monitoring is active, with one-tap Snooze and Stop controls. No audio is recorded, stored, or transmitted; the app does not request INTERNET permission.

**Türkçe özet:**
> HearThru, kulaklık kullanıcıları için çevresel ses uyarıcısı ve canlı ortam sesi aktarıcısıdır. Ekran kapalıyken veya başka bir uygulamada müzik dinlenirken cihaz üzerinde gerçek zamanlı uyarı algılamanın ve canlı pass-through özelliğinin kesintisiz çalışması için `microphone` türünde ön plan hizmeti kullanır. Dinleme aktifken kalıcı bildirim görünür (Ertele / Durdur). Hiçbir ses kaydedilmez veya internete gönderilmez.

**30 saniyelik liste dışı YouTube video senaryosu:**
1. (0–5 sn) Uygulamayı aç, kulaklığı tak ve `BAŞLAT` butonuna dokun.
2. (5–12 sn) Bildirim panelini aşağı çek; `Dinleme aktif` kalıcı bildirimini ve `30 dk Ertele` / `Durdur` butonlarını göster.
3. (12–20 sn) Ana ekrana çık veya başka bir uygulamaya geç; arka planda çalışmaya devam ettiğini göster.
4. (20–30 sn) Bildirimden veya uygulamadan `Durdur` diyerek servisin ve mikrofon kullanımının kapandığını göster.

---

## 5. İmzalı `.aab` Paketini Yükle ve Keystore'u Yedekle

> **Kritik Güvenlik Uyarısı:** `keystore/hearthru-release.jks` ve `keystore.properties` dosyalarını **güvenli ve özel bir yerde** (örneğin şifreli parola yöneticisi / harici yedek) mutlaka yedekle. GitHub'a asla yükleme.

1. Play Console → **Test Etme → Kapalı Test** (Closed Testing) yolunu izle.
2. İlk sürümde **Google Play Uygulama İmzalama (Play App Signing)** seçeneğini kabul et (varsayılan ve önerilen yöntem).
3. `app/build/outputs/bundle/release/app-release.aab` dosyasını sürüm olarak yükle.
4. `play_store/store_listing_5_locales.md` içindeki sürüm notlarını ekle ve sürümü incelemeye gönder.

---

## 6. 12 Test Kullanıcısı × 14 Gün Kesintisiz Kapalı Test

1. Kapalı Test → **Test Kullanıcıları** sekmesinde bir e-posta listesi veya Google Grubu oluştur.
2. En az **15–20 kişi** davet et (1–2 kişi uygulamayı silerse sayı 12'nin altına düşüp 14 günlük sayaç sıfırlanmasın).
3. İnceleme onaylandıktan sonra **Katılım (Opt-in) linkini** test kullanıcılarına gönder.
4. Her kullanıcının linkten kabul edip uygulamayı telefonuna kurmasını ve **en az 14 gün kesintisiz** kurulu tutarak birkaç kez açmasını/test etmesini sağla.
5. 14 gün boyunca test kullanıcılarından küçük geri bildirimler al (Google, gerçek test yapıldığını görmek ister). İstersen ufak bir hata düzeltme güncellemesi (`versionCode = 2`) de yayınlayabilirsin.
6. 14. gün tamamlandığında **Kontrol Paneli → Üretim Erişimi İçin Başvur** ekranındaki kısa anketi dürüst ve net cevapla (testi nasıl yaptığını, ne tür geri bildirim aldığını ve hangi iyileştirmeleri yaptığını 2–3 cümleyle yaz).
7. Onay geldikten sonra aynı sürümü veya güncel `.aab`'yi **Üretim (Production)** kanalına terfi ettir.

---

## 7. v1.1.0 Para Kazanma Geçiş Kontrol Listesi (İleride)

v1.0.0 yayına çıktıktan sonra uygulama içi satın alma (Pro paket) veya reklam eklerken şunları güncellemeyi unutma:
1. `app/build.gradle.kts` içinde `versionCode` değerini artır (`2`), `versionName` güncelle (`1.1.0`).
2. Billing / AdMob bağımlılıklarını ve gerekiyorsa `INTERNET` iznini ekle.
3. Uygulama içi **Hakkında ve Gizlilik** kartındaki "İnternet izni yok" maddesini yeni duruma göre güncelle.
4. `docs/privacy-policy.html` ve Play Console **Veri Güvenliği (Data Safety)** ile **Reklamlar** beyanlarını yeni SDK'lara göre güncelle.
5. `.\gradlew.bat bundleRelease --no-daemon` ile yeni imzalı `.aab` üretip Üretim'e yükle.
