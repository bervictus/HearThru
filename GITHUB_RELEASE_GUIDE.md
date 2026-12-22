# HearThru GitHub Açık Kaynak Yayınlama Rehberi (v1.0.0)

Bu rehber, **HearThru** (`com.bervictus.hearthru`, v1.0.0) projesini [`https://github.com/bervictus/HearThru`](https://github.com/bervictus/HearThru) adresinde açık kaynak olarak yayınlaman, imzalı APK'ları **GitHub Releases**'a yüklemen ve **Obtainium + IzzyOnDroid** dağıtımını aktif etmen için hazırlandı.

---

## 1. Yayın Öncesi Güvenlik Kontrolü

1. `.gitignore` içinde `keystore/`, `keystore.properties`, `*.jks`, `*.keystore` ve `local.properties` satırlarının olduğundan emin ol (hazır olarak eklendi).
2. `docs/privacy-policy.html` ve `SECURITY.md` içindeki `destek@bervictus.com` adresini kendi gerçek destek e-postanla değiştir.
3. `keystore/hearthru-release.jks` ve `keystore.properties` dosyalarının bir kopyasını güvenli bir yerde (parola yöneticisi / şifreli harici yedek) sakla.

---

## 2. GitHub'da Depoyu Oluştur ve İlk Commit'i Gönder

1. GitHub'da `bervictus` hesabıyla **`HearThru`** adında yeni ve **Public (Herkese Açık)** bir repo oluştur (README, LICENSE ve `.gitignore` ekleme; hepsi burada hazır).
2. PowerShell'de şu komutları çalıştır:

```powershell
Set-Location "C:\Users\berkeyilmaz\Desktop\kulaklik_ses_uyarici\Android"
git init -b main
git status
# ÇIKTIDA keystore/, keystore.properties, *.jks veya local.properties OLMADIĞINI kontrol et!

git add .
git commit -m "chore: initial open-source release (v1.0.0)"
git remote add origin https://github.com/bervictus/HearThru.git
git push -u origin main
```

Push sonrası **Actions** sekmesinde `Android CI` iş akışının otomatik çalışıp test + lint adımlarını yeşile çevirdiğini göreceksin.

---

## 3. İmzalı Release APK'ları GitHub Releases'a Yükle

1. GitHub repo sayfasında **Releases → Draft a new release** tıkla.
2. **Tag:** `v1.0.0` (target: `main`)
3. **Title:** `HearThru v1.0.0`
4. Şu iki dosyayı sürüm varlığı (asset) olarak sürükleyip bırak:
   - `app/build/outputs/apk/release/app-arm64-v8a-release.apk` (modern cihazlar için)
   - `app/build/outputs/apk/release/app-armeabi-v7a-release.apk` (32-bit ARM cihazlar için)
5. Sürüm notlarına değişiklik özetini ve aşağıdaki **SHA-256** özetlerini yapıştır (her yeni sürümde yeniden hesapla):

```powershell
Get-FileHash "app\build\outputs\apk\release\app-arm64-v8a-release.apk", "app\build\outputs\apk\release\app-armeabi-v7a-release.apk" -Algorithm SHA256 | Format-Table -AutoSize
```

6. **Publish release** butonuna tıkla.

> **Not:** GitHub Actions yalnızca `testDebugUnitTest` ve `lintDebug` çalıştırır; `keystore` dosyan buluta asla çıkmaz.

---

## 4. Gizlilik Politikasını GitHub Pages ile Aktifleştir

1. Repo içinde **Settings → Pages** bölümüne git.
2. **Source:** `Deploy from a branch`
3. **Branch:** `main` / klasör: `/docs` → **Save**.
4. 1–2 dakika sonra sayfan şu adreste yayında olur:
   `https://bervictus.github.io/HearThru/privacy-policy.html`

---

## 5. Obtainium ile Otomatik Güncelleme

Kullanıcılar [Obtainium](https://github.com/ImranR98/Obtainium) uygulamasına sadece şu linki yapıştırarak HearThru güncellemelerini otomatik alabilir:

```text
https://github.com/bervictus/HearThru
```

---

## 6. IzzyOnDroid'a Ekleme Başvurusu

Fastlane meta verileri (`fastlane/metadata/android/`) hazırlandı:
- `en-US`, `tr-TR`, `de-DE`, `fr-FR`, `es-ES` için `title.txt`, `short_description.txt`, `full_description.txt` ve `changelogs/1.txt`
- `en-US/images/icon.png` (`512x512`) ve `en-US/images/featureGraphic.png` (`1024x500`)

Başvuru öncesi:
1. Telefonundan çektiğin 2–6 ekran görüntüsünü `fastlane/metadata/android/en-US/images/phoneScreenshots/` klasörüne koy (`1.png`, `2.png`...) ve push'la.
2. [IzzyOnDroid repo başvuru sayfasında](https://gitlab.com/IzzyOnDroid/repo/-/issues) yeni issue açıp şu bilgileri ver:
   - **App Name:** HearThru
   - **Package Name:** `com.bervictus.hearthru`
   - **Source / Releases URL:** `https://github.com/bervictus/HearThru`
   - **License:** GNU GPL v3.0
   - **Categories:** Accessibility / System / Utilities
   - **Description:** Offline ambient sound alert and live pass-through utility using on-device MediaPipe/YAMNet. Zero internet permission, no ads, no tracking.
   - **Anti-Features:** None (NonFreeNet / Tracking / Ads yok).
   - **Note:** Release APKs are published locally signed as `arm64-v8a` and `armeabi-v7a` splits on GitHub Releases. Fastlane metadata is available at `fastlane/metadata/android/`.

---

## 7. Bağış / Sponsorluk (İsteğe Bağlı)

- GitHub profilinde **GitHub Sponsors** açıksa `.github/FUNDING.yml` içindeki `github: [bervictus]` satırı repo sayfasında otomatik **Sponsor** butonunu gösterir.
- İstersen Buy Me a Coffee veya Ko-fi satırlarının başındaki `#` işaretini kaldırıp kendi kullanıcı adını yazabilirsin.
