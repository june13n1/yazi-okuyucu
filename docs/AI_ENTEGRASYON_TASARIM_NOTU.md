# Cihaz-Üstü Yapay Zekâ Entegrasyonu Tasarım Notu (Aşama 5)

> **Durum:** Yalnızca tasarım belgesi — bu aşamada ve v1 sürümünde **üretken yapay zekâ kodu yazılmamıştır**. Uygulamanın çalışan sürümü tamamen kural tabanlı ve deterministik `TemplateSimplifier` kullanır.
> **Kapsam:** `:core` modülündeki `Simplifier<String, DocumentSummary>` arayüzünün arkasına ileride **Gemini Nano (ML Kit GenAI Prompt API)** ve **Gemma 4 E2B (LiteRT-LM)** eklenmesinin mimari, gizlilik, cihaz uygunluğu ve doğruluk (grounding) tasarımı.

---

## 1. Temel Tasarım İlkeleri

1. **İyileştirme katmanı, yerine geçme değil:** Üretken model; belge sınıflandırma (`DocumentClassifier`), alan çıkarımı (`FieldExtractor`), kanuni süre hesabı (`DeadlineRuleTable` / `DeadlineCalculator`) ve dolandırıcılık puanlamasının (`FraudDetector`) **yerine geçmez**. Yalnızca `TemplateSimplifier`'ın ürettiği yapısal alanlara dayanarak *"Bu ne?"* ve *"Ne isteniyor?"* açıklamalarını daha akıcı, sade Türkçeyle yeniden ifade etmek için opsiyonel katman olarak kullanılır.
2. **En zayıf cihazda tam işlev:** Hedef kitledeki 2–4 GB RAM'li Android 9+ cihazlarda hiçbir üretken model kurulu olmasa bile temel akış (tarama → OCR → kural tabanlı özet → sesli okuma → hatırlatıcı → paylaşım) eksiksiz çalışır.
3. **Sıfır halüsinasyon toleransı:** Model çıktısındaki her sayı, tutar, tarih, dosya numarası ve IBAN, OCR metninde birebir doğrulanır. Tek bir doğrulanamayan öğe bile varsa model çıktısı tamamen atılır ve `TemplateSimplifier` çıktısına dönülür.
4. **Şüpheli belgede model kapalı:** `FraudDetector` eşiği aştığında (`isSuspicious == true`) üretken model **hiç çalıştırılmaz**. Sahte metinlerin içine gizlenebilecek *prompt injection* saldırıları ve sahte güvence riski böylece baştan engellenir.
5. **Hukuki/tıbbi sınır değişmez:** Süreler daima kanun metninden doğrulanmış kural tablosundan gelir; model avukat/doktor tavsiyesi, dilekçe veya doz önerisi üretemez.
6. **Gizlilik sınırı:** Belge görüntüsü ve OCR metni cihaz dışına çıkmaz. v1'de manifestte `INTERNET` izni yoktur. İleride Gemma 4 E2B ağırlıklarının uygulama içi indirilmesi gerekirse bu yalnızca kullanıcı açıkça "Gelişmiş dil paketini indir" seçeneğini açtığında ayrı bir isteğe bağlı modül/indirme akışı olarak ele alınmalı; belge içeriği hiçbir zaman ağa gönderilmemelidir.

---

## 2. Uçtan Uca Mimari Akış

```mermaid
flowchart TD
    subgraph DEVICE["Telefonun İçi (Varsayılan — Belge Cihazdan Çıkmaz)"]
        CAM["Belge Çekme<br/>(DocumentCapture / ML Kit Scanner)"]
        OCR["Yazı Tanıma<br/>(TextRecognizer / ML Kit Latin v2)"]
        NORM["Türkçe Normalizasyon<br/>(TextNormalizer)"]
        CORE["Deterministik Kural Motoru (:core)<br/>Sınıflandırma + Alan Çıkarımı +<br/>Süre Tablosu + Dolandırıcılık Puanı"]
        FRAUD_CHECK{"Dolandırıcılık eşiği<br/>aşıldı mı?"}
        TPL["TemplateSimplifier<br/>(Varsayılan Şablon Özet)"]
        ROUTER{"Cihaz Uygunluğu ve<br/>Model Seçici"}
        NANO["Gemini Nano<br/>(ML Kit GenAI Prompt API / AICore)"]
        GEMMA["Gemma 4 E2B<br/>(LiteRT-LM, .litertlm)"]
        GROUND["Grounding Doğrulayıcı<br/>(Her sayı/tarih/alıntı OCR'da<br/>birebir var mı? Tavsiye yok mu?)"]
        UI["Özet Ekranı + Türkçe TTS<br/>+ Hatırlatıcı / Paylaşım"]
    end

    CAM --> OCR --> NORM --> CORE --> FRAUD_CHECK
    FRAUD_CHECK -- "Evet (Güvenlik: LLM çalıştırma)" --> TPL
    FRAUD_CHECK -- "Hayır" --> ROUTER
    ROUTER -- "Katman 0: Model yok" --> TPL
    ROUTER -- "Katman 1: AICore + AVAILABLE" --> NANO
    ROUTER -- "Katman 2: Yeterli RAM + Model yüklü" --> GEMMA
    NANO --> GROUND
    GEMMA --> GROUND
    GROUND -- "Doğrulandı" --> UI
    GROUND -- "Reddedildi / Zaman aşımı / Hata" --> TPL
    TPL --> UI
```

---

## 3. Cihaz Uygunluğu ve Katmanlı Yönlendirme Karar Ağacı

```mermaid
flowchart TD
    START["Simplifier.simplify(ocrText)"]
    F{"fraudReport.isSuspicious?"}
    USER_OPT{"Kullanıcı gelişmiş<br/>sadeleştirmeyi açtı mı?"}
    NANO_CHK["ML Kit GenAI Prompt API<br/>Generation.getClient().checkStatus()"]
    NANO_OK{"FeatureStatus == AVAILABLE<br/>ve Türkçe doğrulama bayrağı açık?"}
    GEMMA_CHK["LiteRT-LM Kontrolü:<br/>Model dosyası var mı?<br/>RAM >= 8 GB (DOĞRULANMALI: 6 GB),<br/>GPU/NPU uygun mu, pil/ısı normal mi?"]
    RUN_NANO["GeminiNanoSimplifier<br/>(Zaman aşımı: 3 sn)"]
    RUN_GEMMA["Gemma4E2BSimplifier<br/>(Zaman aşımı: 4 sn)"]
    VERIFY{"GroundingVerifier<br/>(Sayı/tarih/JSON/sınır)"}
    FALLBACK["Katman 0: TemplateSimplifier<br/>(Kesin, hızlı, deterministik)"]
    OUT["Sonuç: DocumentSummary"]

    START --> F
    F -- "Evet" --> FALLBACK
    F -- "Hayır" --> USER_OPT
    USER_OPT -- "Hayır" --> FALLBACK
    USER_OPT -- "Evet" --> NANO_CHK
    NANO_CHK --> NANO_OK
    NANO_OK -- "Evet" --> RUN_NANO --> VERIFY
    NANO_OK -- "Hayır (UNAVAILABLE / DOWNLOADABLE)" --> GEMMA_CHK
    GEMMA_CHK -- "Uygun" --> RUN_GEMMA --> VERIFY
    GEMMA_CHK -- "Uygun değil" --> FALLBACK
    VERIFY -- "Geçti" --> OUT
    VERIFY -- "Başarısız / Hata" --> FALLBACK
    FALLBACK --> OUT
```

### 3.1. Gemini Nano (ML Kit GenAI Prompt API) Uygunluk ve Kısıtlar

- **Durum kontrolü (`checkStatus()`):**
  - `Generation.getClient().checkStatus()` çağrısı `FeatureStatus.AVAILABLE`, `FeatureStatus.DOWNLOADABLE` veya `FeatureStatus.UNAVAILABLE` döndürür.
  - Yalnızca `FeatureStatus.AVAILABLE` durumunda çıkarım çalıştırılır. `DOWNLOADABLE` durumunda kullanıcı onayı olmadan arka planda indirme başlatılmaz; indirme Android'in `AICore` sistem hizmeti tarafından yönetilir, sonrasında çıkarım tamamen çevrimdışıdır.
  - Kilidi açık bootloader'lı cihazlarda, AICore desteklemeyen yonga setlerinde ve düşük RAM'li telefonlarda `UNAVAILABLE` döner ve doğrudan `TemplateSimplifier` kullanılır.
- **Türkçe desteği — DOĞRULANMALI:**
  - ML Kit GenAI'nin hazır görev API'lerinde (ör. Rewriting API) Türkçe resmi desteklenen diller listesinde yer almamaktadır.
  - **Prompt API (`GenerativeModel`)** doğrudan AICore'daki Gemini Nano modeline erişir; ancak **Gemini Nano'nun Türkçe dil desteği resmi Google belgelerinde açıkça doğrulanmamıştır (`DOĞRULANMALI`)**.
  - Bu nedenle Gemini Nano katmanı, Türkçe resmi belge test seti üzerinde gerçek cihazlarda doğrulanana kadar bir özellik bayrağı (`feature flag`) arkasında kapalı tutulmalıdır.
- **~4.000 token bağlam sınırı:**
  - ML Kit GenAI Prompt API'de çıktı sınırı 4.096 token olup toplam bağlam penceresi (girdi + çıktı) cihaz belleğine ve AICore sürümüne bağlı olarak **yaklaşık 4.000 token** düzeyindedir.
  - Türkçe sondan eklemeli bir dil olduğu için İngilizceye kıyasla daha fazla alt-kelime (subword) token'ı üretir (konservatif tahmin: ~2,5–3 karakter / token).
  - Bütçe dağılımı:
    - Sistem talimatı + JSON şeması: ~300 token
    - `:core` tarafından çıkarılmış yapısal alan özeti: ~250 token
    - OCR metin kesiti: en fazla ~2.400 token (~6.000 karakter)
    - Çıktı (`bu_ne`, `ne_isteniyor`, `kaynak_cumleler`): en fazla 450 token
  - **Parçalama / kırpma kuralı:** Normalize edilmiş OCR metni 6.000 karakteri aşarsa metnin tamamı modele gönderilmez. Bunun yerine: (1) belgenin ilk 1.500 karakteri (başlık ve kurum), (2) `:core`'un tespit ettiği her tutar/tarih/süre/dosya numarası etrafındaki ±250 karakterlik pencereler ve (3) son 1.000 karakter (ihtar/imza bölümü) birleştirilerek gönderilir.

### 3.2. Gemma 4 E2B (LiteRT-LM) Uygunluk ve Kısıtlar

- **Model özellikleri ve boyutu:**
  - Açık ağırlıklı (Apache-2.0), etkin 2,3 milyar (toplam ~5,1 milyar PLE dahil) parametreli model.
  - Standart çok modlu `.litertlm` paketi yaklaşık **2,58 GB** (metin odaklı paket ~2,37 GB). APK içine kesinlikle gömülmez; ileride yalnızca kullanıcının açık tercihiyle isteğe bağlı olarak indirilir.
- **Cihaz uygunluğu kontrolü (çalıştırmadan önce zorunlu):**
  1. **RAM eşiği:** Model çalışırken yaklaşık **1,5–2,0 GB** etkin bellek tüketir. Android'in Low Memory Killer (LMK) mekanizmasının uygulamayı sonlandırmaması için toplam cihaz RAM'i (`ActivityManager.MemoryInfo.totalMem`) en az **8 GB** olmalıdır (6 GB cihazlarda LMK ve sıcaklık davranışı gerçek cihazda test edilmelidir — `DOĞRULANMALI`). Hedef kitledeki 2–4 GB RAM'li cihazlarda Gemma 4 E2B **hiç etkinleştirilmez**.
  2. **Anlık boş bellek:** `availMem >= 2,5 GB` ve `lowMemory == false` değilse model yüklenmez, doğrudan `TemplateSimplifier` çalışır.
  3. **Depolama:** İndirme öncesi en az **4 GB** boş dahili depolama kontrolü yapılır; model dosyası doğrulama (SHA-256) sonrası app-private dizinde tutulur (`allowBackup="false"` kapsamında yedeklenmez).
  4. **Donanım hızlandırma (GPU/NPU):** LiteRT-LM yalnızca GPU veya NPU delegesi mevcutsa etkinleştirilmelidir; saf CPU çıkarımı uzun bekleme ve ısınmaya yol açtığı için Katman 0'a düşülür.
  5. **KV-cache sınırı:** Gemma 4'ün yerel 128K bağlam penceresi mobilde yüksek KV-cache belleği tüketir; bellek sıçramasını önlemek için oturum bağlamı `maxTokens = 4096` ile sınırlandırılır.
- **Türkçe kalitesi — DOĞRULANMALI:** Gemma 4 35+ dili kutudan desteklemekle birlikte Türkçe resmi/hukuki sadeleştirme doğruluğu ve halüsinasyon oranı test setiyle ölçülmelidir.

---

## 4. Grounding (Halüsinasyon Önleme) Kapısı

Üretken modelin hiçbir çıktısı doğrulama kapısından geçmeden kullanıcıya gösterilemez veya TTS ile okunamaz.

### 4.1. Doğrulama Adımları (`GroundingVerifier` — tasarım)

1. **Şema doğrulama:** Çıktı katı JSON olmalıdır (`bu_ne`, `ne_isteniyor`, `kaynak_cumleler`). JSON ayrıştırma hatası veya boş alan varsa çıktı reddedilir.
2. **Sayı, tutar, tarih, dosya no ve IBAN birebir eşleştirme (zorunlu):**
   - Modelin ürettiği `bu_ne` ve `ne_isteniyor` metinleri mevcut `:core` çıkarıcısından (`FieldExtractor`) ve genel sayı/tarih regex'lerinden geçirilir.
   - Çıktıda geçen **her tutar** (kuruş cinsinden eşdeğerlik), **her tarih** (`LocalDate` eşdeğerliği), **her dosya numarası**, **her IBAN** ve **her bağımsız sayı** (ör. "7", "15", "25", "160", "2026") şu iki kaynak kümesinden birinde **birebir** bulunmalıdır:
     - Normalize edilmiş OCR metni (`summary.normalizedText`), VEYA
     - `:core` tarafından kanun tablosundan bağlanan doğrulanan kural değerleri (`DeadlineRule.amount`, `discountPercent`) — yalnız modele açıkça girdi olarak verildiyse.
   - Bu kümelerde yer almayan **tek bir sayı veya tarih** dahi tespit edilirse model çıktısının tamamı atılır ve `TemplateSimplifier` çıktısı kullanılır.
3. **Kaynak cümle doğrulama:** `kaynak_cumleler` listesindeki her cümle, boşluk normalizasyonu sonrasında OCR metninin birebir alt dizesi (`contains`) olmalıdır. Uydurulmuş veya değiştirilmiş alıntılar reddedilir.
4. **Hukuki/tıbbi sınır filtresi:** Çıktıda yasaklı yönlendirici ifadeler (ör. *"itiraz edin"*, *"haklısınız"*, *"dava açın"*, *"dilekçe yazın"*, *"günde ... tablet alın"*, *"ilacı bırakın"*) geçiyorsa çıktı reddedilir ve `TemplateSimplifier`'a dönülür.
5. **Uzunluk ve okunabilirlik sınırı:** Her alan 1–2 kısa cümleyi (en fazla ~240 karakter) aşarsa sadeleştirme hedefi bozulmuş sayılır ve şablona dönülür.

---

## 5. Örnek Sistem Talimatı (Prompt)

```text
Görevin: Sana verilen Türkçe resmi yazı parçalarını ve çıkarılmış kesin bilgileri,
okuma güçlüğü çeken bir yetişkinin kolayca anlayacağı en sade Türkçeyle özetlemek.

Kesin kurallar:
1. Yalnızca aşağıda verilen "OCR METNİ" ve "ÇIKARILMIŞ ALANLAR" içindeki bilgileri kullan.
2. Metinde geçmeyen hiçbir tarih, tutar, gün sayısı, kurum adı, telefon numarası veya
   dosya numarası EKLEME.
3. Hukuki veya tıbbi tavsiye VERME. "İtiraz edin", "haklısınız", "dilekçe yazın",
   "şu dozda kullanın" gibi ifadeler KULLANMA. Yalnızca belgenin ne söylediğini aktar.
4. Kısa, sakin, sade cümleler kur (alan başına en fazla 2 cümle).
5. Yalnızca geçerli JSON döndür, başka açıklama yazma:
{
  "bu_ne": "Belgenin ne olduğunu anlatan 1 sade cümle",
  "ne_isteniyor": "Belgede kişiden ne istendiğini anlatan 1-2 sade cümle",
  "kaynak_cumleler": ["OCR metninden birebir alınmış 1-2 kısa alıntı"]
}
```

---

## 6. Bileşen Karşılaştırma Tablosu ve `play` / `foss` Ayrımı

| Bileşen | Teknoloji / Ürün | Cihazda mı? | Play Hizmetleri Gerekir mi? | Lisans | Yaklaşık Boyut | Başlıca Risk |
|---|---|---|---|---|---|---|
| Belge tarama (`play`) | ML Kit Document Scanner | Evet | Evet | Google Play SDK ToS (kapalı) | Dinamik (Play Services) | F-Droid'de dağıtılamaz; ilk modül Play Services'ta yoksa çevrimdışı çalışmaz |
| Belge tarama (`foss`, gelecek) | CameraX + OpenCV kenar bulma | Evet | Hayır | Apache-2.0 | ~10–15 MB | Düşük ışıkta otomatik kırpma kalitesi ML Kit'e göre daha zayıf olabilir |
| OCR (`play`) | ML Kit Text Recognition v2 (Latin, gömülü) | Evet | Hayır (gömülü model) | Google ML Kit ToS (kapalı) | ~20–25 MB (APK içi) | F-Droid'de dağıtılamaz |
| OCR (`foss`, gelecek) | Tesseract / PaddleOCR (`tur`) | Evet | Hayır | Apache-2.0 | ~15–30 MB | Eğik/gölgeli fotoğraflarda Türkçe karakter (ğ, ş, ı, İ) hata oranı — `DOĞRULANMALI` |
| Kural + Şablon Motoru | `:core` (`TemplateSimplifier`) | Evet | Hayır | Apache-2.0 | < 1 MB | Kalıp dışı nadir belgelerde genel özet verir |
| Üretken Katman 1 (`play`) | Gemini Nano (ML Kit GenAI Prompt API / AICore) | Evet (ilk indirme AICore ile) | Evet (AICore) | Google ToS (kapalı) | Sistem yönetimli | Türkçe desteği resmi belgelerde yok (`DOĞRULANMALI`); ~4K token; az sayıda amiral gemisi cihaz |
| Üretken Katman 2 (`play` + `foss`) | Gemma 4 E2B + LiteRT-LM | Evet (isteğe bağlı indirme) | Hayır | Apache-2.0 | ~2,58 GB (`.litertlm`) | 2–4 GB RAM hedef cihazlarda çalışmaz (≥ 8 GB önerilir); yüksek depolama ve ısınma riski |
| Seslendirme | Android `TextToSpeech` + Türkçe ses paketi | Evet | Hayır (Google TTS veya RHVoice/eSpeak) | Sistem / Apache-2.0 | Cihazda kurulu | Bazı cihazlarda Türkçe ses paketi varsayılan yüklü olmayabilir (`TtsSetupScreen` ile yönetilir) |

**`play` / `foss` ayrımı:** Mevcut projede `DocumentCapture` ve `TextRecognizer` arayüzleri ile `play` flavor'ı hazırdır. İleride `app/src/foss/` kaynak kümesi eklendiğinde:
- `DocumentCapture` → CameraX + OpenCV
- `TextRecognizer` → Tesseract / PaddleOCR
- `Simplifier` → `TemplateSimplifier` (ve isteğe bağlı olarak tamamen Apache-2.0 olan `Gemma4E2BSimplifier` — `GeminiNanoSimplifier` yalnızca `play` flavor'ında bulunur).

---

## 7. Değerlendirme ve Test Planı (Üretime Almadan Önce Zorunlu)

1. **Test seti:** Gerçek kişi verisi içermeyen, sentetik veya tam anonimleştirilmiş **100 Türkçe belge** (9 belge türünün tamamı + 15 sahte/dolandırıcılık belgesi + eğik/düşük ışık/OCR hatalı görüntüler).
2. **Ölçülecek metrikler ve kabul eşikleri:**
   - **Tutar ve tarih doğruluğu:** En az **%97** (kural motoru + OCR).
   - **Uydurma (halüsinasyon) kaçış oranı:** Grounding kapısı sonrası **%0** (doğrulanamayan tek bir sayı/tarih kullanıcıya ulaşmamalı).
   - **Şablona geri dönüş (fallback) oranı:** Her model için ayrı raporlanır; yüksek red oranı modelin Türkçe için henüz olgun olmadığını gösterir.
   - **Gecikme (3 GB RAM referans cihazda):** Çekimden kural tabanlı özete **≤ 4 saniye**, özet ekranı açılışından ilk Türkçe TTS sesine **≤ 1 saniye**.
   - **Bellek ve kararlılık:** Gemma 4 E2B yüklü cihazda arka arkaya 10 taramada OOM/LMK çökmesi **0**.
   - **Gizlilik testi:** Çıkarım sırasında ağ izleme (uçak modu testi) ile sıfır dış ağ bağlantısı doğrulaması.

---

## 8. Riskler ve Açık Sorular (`DOĞRULANMALI`)

1. **Gemini Nano Türkçe kalitesi (`DOĞRULANMALI`):** Resmi belgelerde Türkçe garantisi bulunmadığı için gerçek AICore destekli cihazda (ör. Pixel 9+ / Galaxy S25+) Türkçe ekler, resmi hukuk terimleri ve JSON sadakati test edilmelidir.
2. **Gemma 4 E2B'nin 6 GB RAM cihazlardaki davranışı (`DOĞRULANMALI`):** 8 GB altında Android LMK'nin arka plandaki sistemi veya TTS servisini kapatma riski ölçülmelidir.
3. **İsteğe bağlı model indirme ve `INTERNET` izni çelişkisi (`DOĞRULANMALI`):** Uygulamanın temel vaadi `INTERNET` izninin olmamasıdır. Gemma 4 E2B ağırlığı ~2,6 GB olduğundan APK içine gömülemez; bu nedenle ileride ya Play Feature Delivery / Play Asset Delivery (yalnız `play` flavor'ı, uygulamanın kendi `INTERNET` izni olmadan Google Play üzerinden teslimat) ya da kullanıcının ayrı bir "dil paketi" olarak dışarıdan dosya seçmesi (SAF `ACTION_OPEN_DOCUMENT`) yaklaşımları değerlendirilmelidir.
4. **Türkçe sözlü sayılar vs. rakamlar (`DOĞRULANMALI`):** OCR metninde `"7 (yedi) gün"` varken modelin `"yedi gün"` yazması veya tersi durumda `GroundingVerifier`'ın `TurkishVerbalizer` eşdeğerlik tablosuyla yanlış red (false reject) üretmemesi sağlanmalıdır.
5. **Firebase AI Logic hibrit/bulut katmanı:** `gemini-mimari-prompt.md`'de anılan bulut katmanı, KVKK kapsamında özel nitelikli sağlık verisi (ilaç talimatları) ve icra/kimlik verisi taşıma riski nedeniyle **bu uygulamada varsayılan olarak tasarım dışı bırakılmış**; yalnızca tam cihaz-üstü (on-device) yol önerilmiştir.
