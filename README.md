# Yazı Okuyucu

Resmi kâğıt yazıları telefon kamerasıyla okuyup Türkçe seslendiren ve sade dille özetleyen, tamamen cihaz içinde çalışan açık kaynak Android uygulaması.

> **Sorumluluk Notu:** Bu uygulama yalnızca belgede yazanları sadeleştirerek açıklar; avukat, doktor ya da kurum görüşü değildir.

## Özellikler

- **Tamamen çevrimdışı ve gizlilik odaklı:** `INTERNET` izni yoktur, reklam/analitik/çökme raporlama servisi içermez, `android:allowBackup="false"` ile yedeklemeye kapalıdır.
- **Geçmiş tutulmaz:** Belge fotoğrafı yalnızca aktif oturum boyunca geçici önbellekte tutulur ve uygulama açılışında / yeni taramada silinir; OCR metni ve özet diske yazılmaz.
- **Deterministik ve kanıtlı özet:** Üretken yapay zekâ kullanılmaz. Gösterilen tutar, tarih, dosya numarası ve IBAN bilgileri OCR metninden birebir alınır ve belgedeki kaynak cümleyle (`Yazıda: “…”`) gösterilir.
- **Sahte yazı uyarısı:** Kişisel IBAN, "24 saat" baskısı, tehdit dili veya `.gov.tr` dışı bağlantılar gibi dolandırıcılık sinyallerini tespit ederek uyarır.
- **Erişilebilirlik odaklı:** Yaşlılar, okuma güçlüğü çekenler ve az görenler için büyük dokunma alanları (≥ 56 dp), %200 yazı boyutu desteği, yüksek kontrast (≥ 4.5:1), TalkBack uyumu ve otomatik Türkçe sesli okuma.

## Mimari

- `:core` — Saf Kotlin modülü (Android bağımlılığı yoktur; Kotlin Multiplatform'a taşınabilir). Normalleştirme, belge sınıflandırma, alan çıkarımı, kanuni süre kuralları, son gün hesabı (`kotlinx-datetime`), dolandırıcılık tespiti, şablon tabanlı özet ve Türkçe seslendirme metni üretimi burada yer alır.
- `:app` — Jetpack Compose (Material 3), Navigation Compose, Android `TextToSpeech`, `AlarmManager` + DataStore hatırlatıcıları ve paylaşım akışı. Tarayıcı ve OCR bileşenleri `DocumentCapture` ve `TextRecognizer` arayüzlerinin arkasında, `play` ürün çeşidi (product flavor) altında konumlanır.

## Derleme ve Test

Gereksinimler: JDK 17+, Android SDK (API 37.2), Android Studio.

```bash
./gradlew build
./gradlew :core:test
```

## Mimari Kararlar ve Tasarım Notları

- Tasarım ve gizlilik kararları için [docs/KARARLAR.md](docs/KARARLAR.md) dosyasına bakın.
- İleride eklenecek cihaz-üstü üretken yapay zekâ katmanı (Gemini Nano / Gemma 4 E2B) tasarım notu için [docs/AI_ENTEGRASYON_TASARIM_NOTU.md](docs/AI_ENTEGRASYON_TASARIM_NOTU.md) dosyasına bakın.

---

# Yazı Okuyucu (English)

An open-source, fully on-device Android application that scans printed Turkish official letters, reads them aloud in Turkish, and explains them in plain language for older adults, people with low vision, and people with reading difficulties.

> **Disclaimer:** This app only explains what is written on the document; it does not provide legal, medical, or official institutional advice.

## Key Guarantees

- **Strict privacy & offline-only:** No `INTERNET` permission in the merged manifest, no analytics/ads/crash reporting, and `android:allowBackup="false"`.
- **Ephemeral session handling:** Captured images stay only in `cacheDir/session/` during the active session and are deleted on launch, on returning home, and before a new scan. OCR text and summaries remain in memory only.
- **Deterministic & grounded:** No generative AI in v1. Every amount, date, case number, and IBAN shown is grounded verbatim in the OCR text alongside its source snippet.
- **Scam warnings & deadlines:** Flags common Turkish enforcement-letter scam signals and calculates approximate statutory deadlines with Turkish public holiday rollovers.
- **Accessible by design:** Touch targets ≥ 56 dp, 200% font-scale support without overflow, ≥ 4.5:1 contrast, TalkBack labels, and automatic Turkish TTS playback.

## Modules

- `:core` — Pure Kotlin JVM module (no Android dependencies, KMP-ready) using `kotlinx-datetime`.
- `:app` — Single-Activity Jetpack Compose (Material 3) app with `play` flavor for ML Kit Document Scanner and bundled ML Kit Text Recognition v2 (Latin), isolated behind `DocumentCapture` and `TextRecognizer` interfaces.

## Build & Test

Requirements: JDK 17+, Android SDK (API 37.2).

```bash
./gradlew build
./gradlew :core:test
```

## License

Licensed under the [Apache License 2.0](LICENSE).
