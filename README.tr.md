<p align="center">
  <img src="play_store/feature_graphic_1024x500.png" alt="HearThru Banner" width="100%" />
</p>

<h1 align="center">HearThru</h1>

<p align="center">
  Kulaklık kullanıcıları için çevrimdışı ortam sesi uyarıcısı ve canlı ses aktarımı.<br/>
  <strong>%100 cihaz üzerinde. İnternet izni yok. Reklam yok. Takip yok.</strong>
</p>

<p align="center">
  <a href="README.md">English README</a> &middot;
  <a href="https://github.com/bervictus/HearThru/releases/latest">Son Sürüm</a> &middot;
  <a href="https://bervictus.github.io/HearThru/privacy-policy.html">Gizlilik Politikası</a> &middot;
  <a href="GITHUB_RELEASE_GUIDE.md">Yayınlama Rehberi</a>
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/lisans-GPL--3.0-FF4D00?style=flat-square" alt="License GPL-3.0" /></a>
  <img src="https://img.shields.io/badge/Android-9%2B%20(API%2028)-0C0C0E?style=flat-square&logo=android&logoColor=F4F3EE" alt="Android 9+" />
  <a href="https://github.com/bervictus/HearThru/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/bervictus/HearThru/ci.yml?branch=main&style=flat-square&label=CI" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/a%C4%9F-%C3%A7evrimd%C4%B1%C5%9F%C4%B1-0C0C0E?style=flat-square" alt="Çevrimdışı" />
</p>

---

## Özellikler

- **8 Çevrimdışı Ses Kategorisi + Özel Ses Öğretme (YAMNet / MediaPipe)**
  Araba kornası, siren ve alarm, cam kırılması, insan seslenmesi (ses seviyesi eşikli konuşma dahil), bebek ağlaması, köpek havlaması, kapı zili ve ev cihazı uyarıları. Ayrıca **Özel Ses Öğretme** (3 sn × 2 örnekle en fazla 8 özel ses; cihazda yalnızca 32 bantlı parmak izi tutulur).
- **Canlı Ortam Sesi Aktarımı (`Çevreyi Duy`)**
  Yumuşak `tanh` tepe sınırlayıcı, `1.0x` / `1.5x` / `2.0x` netlik seçenekleri ve 3 DSP EQ modu (`Doğal`, `Konuşma`, `Rüzgâr` + Android `NoiseSuppressor`) ile 48 kHz düşük gecikmeli aktarım. Uyarı anında otomatik 5 saniye açılır (`+5 sn` uzatılabilir) veya elle istenilen an başlatılır.
- **Akıllı Yanlış Alarm Azaltma**
  Sürekli seslerde ardışık 2 kare onayı ister, ani tehlikelerde beklemez. Geçmişte **Yanlış alarm** işaretiyle ilgili kategoriyi veya özel ses eşiğini otomatik sıkılaştırır.
- **Akıllı Medya ve Uyarı Kontrolü**
  Duraklat ve Devam Et, Sesi Kıs (kritik uyarılarda otomatik tam duraklatmaya geçer) veya Elle Başlat seçenekleri. Titreşim desenleri, özel zil sesi, isteğe bağlı sesli okuma (TTS) ve kritik uyarılarda arka LED flaş desteği.
- **Ortam Profilleri ve Hassasiyet**
  `Sokak`, `Ev`, `Ofis` ve `Özel` profilleri; genel hassasiyet kaydırıcısı ve kategori bazlı ince ayar (`Sıkı`, `Normal`, `Hassas`).
- **Arka Plan Otomasyonu**
  Ekran kapalıyken kalıcı bildirimle çalışan ön plan hizmeti (`microphone`), yalnızca kulaklık takılıyken bekleme, arama sırasında otomatik duraklama, Sessiz Saatler ve `15 dk / 30 dk / 1 sa` hızlı erteleme.
- **Hızlı Erişim ve Geçmiş**
  Duyarlı Jetpack Glance ana ekran widget'ı (`2x2` ve `4x2`), iki Hızlı Ayarlar kutucuğu (Dinleme ve Çevreyi Duy), tekil kayıt silme özellikli uyarı geçmişi ve CSV dışa aktarma.
- **5 Dil Desteği**
  Türkçe (`tr`), İngilizce (`en`), Almanca (`de`), Fransızca (`fr`) ve İspanyolca (`es`).
- **Endüstriyel Minimalist Tasarım**
  Jetpack Compose + Material 3 Expressive; mat antrasit koyu tema, kemik kâğıt açık tema, sinyal turuncu vurgu rengi ve isteğe bağlı Android 12+ Dinamik Renk.

---

## Mimari Olarak Gizlilik

HearThru herkes tarafından denetlenebilecek şekilde tasarlandı:

- [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) içinde **`INTERNET` izni yoktur**.
- Ses sınıflandırması ve canlı ortam sesi aktarımı yalnızca bellekte çalışır.
- Hiçbir ses kaydedilmez, diske yazılmaz veya hiçbir sunucuya gönderilmez.
- Ayarlar ve son 50 uyarı kaydı yalnızca cihazında (Jetpack DataStore) tutulur; istediğin zaman silebilirsin.

### Kullanılan İzinler

| İzin | Amaç |
| :--- | :--- |
| `RECORD_AUDIO` | Gerçek zamanlı cihaz içi ses algılama ve canlı ortam sesi aktarımı |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MICROPHONE` | Ekran kapalıyken veya başka uygulamadayken kesintisiz dinleme |
| `VIBRATE` | Öncelik seviyesine göre titreşim desenleri |
| `POST_NOTIFICATIONS` | Aktif dinleme bildirimi, öncelikli uyarılar ve isteğe bağlı kulaklık bağlantı hatırlatması |

---

## Kurulum

### 1. GitHub Releases (Doğrudan APK)
[Releases](https://github.com/bervictus/HearThru/releases/latest) sayfasından imzalı APK dosyasını indir:
- **`app-arm64-v8a-release.apk`** (modern Android telefonların neredeyse tamamı için önerilen)
- **`app-armeabi-v7a-release.apk`** (eski 32-bit ARM cihazlar için)

İndirdiğin dosyanın doğruluğunu sürüm notlarındaki SHA-256 özetleriyle kontrol edebilirsin.

### 2. Obtainium (Otomatik Güncelleme)
1. [Obtainium](https://github.com/ImranR98/Obtainium) uygulamasını kur.
2. **Uygulama Ekle** bölümüne şu adresi yapıştır:
   ```text
   https://github.com/bervictus/HearThru
   ```
3. Obtainium yeni sürümleri doğrudan GitHub Releases üzerinden takip edip otomatik günceller.

### 3. IzzyOnDroid (Yakında)
IzzyOnDroid için Fastlane meta verileri [`fastlane/metadata/android/`](fastlane/metadata/android/) klasöründe hazırdır. Listelendiğinde F-Droid / Droid-ify üzerinden de kurulabilir.

> **İpucu:** Bluetooth kulaklık kullanırken yüksek stereo ses kalitesini (A2DP) korumak için mikrofon kaynağı olarak **telefonun dahili mikrofonunu** seçili bırakman önerilir.

---

## Kaynak Koddan Derleme

### Gereksinimler
- JDK 17
- Android SDK (API 35)
- Gradle wrapper (projeye dahil)

### Komutlar
```bash
# Birim testlerini ve Android Lint kontrolünü çalıştır
./gradlew testDebugUnitTest lintDebug --no-daemon

# Release APK üret (arm64-v8a ve armeabi-v7a)
# keystore.properties yoksa otomatik debug imza ile derlenir.
./gradlew assembleRelease --no-daemon

# İmzalı AAB paketi üret (ayrı çalıştırılır)
./gradlew bundleRelease --no-daemon
```

Kendi anahtarınla imzalamak için `keystore.properties.example` dosyasını `keystore.properties` adıyla kopyalayıp doldur. `keystore/` ve `keystore.properties` dosyalarını asla GitHub'a yükleme.

---

## Üçüncü Taraf Lisanslar

- **YAMNet** ses sınıflandırma modeli (Google **MediaPipe Tasks Audio** üzerinden), [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) ile lisanslanmıştır.
- Kotlin, Jetpack Compose, Material 3, AndroidX DataStore ve Jetpack Glance kullanılmıştır.

---

## Destek ve Katkı

HearThru ücretsiz ve açık kaynaklıdır. Hata bildirimi, özellik önerisi ve çeviri katkıları için [CONTRIBUTING.md](CONTRIBUTING.md) ve [SECURITY.md](SECURITY.md) dosyalarına göz atabilirsin.

Uygulama işine yaradıysa geliştirmeyi gönüllü olarak [GitHub Sponsors](https://github.com/sponsors/bervictus) üzerinden destekleyebilirsin. Uygulamanın kendisi her zaman reklamsız ve takipçisiz kalacaktır.

## Lisans

Copyright (C) 2026 bervictus

Bu proje **GNU General Public License v3.0** ile lisanslanmıştır. Ayrıntılar için [LICENSE](LICENSE) dosyasına bakabilirsin.
