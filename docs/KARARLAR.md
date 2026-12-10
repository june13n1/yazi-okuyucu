# Mimari ve Ürün Kararları

Bu belge, Yazı Okuyucu şartnamesini tamamlayan ve bağlayıcı olan kararları numaralı olarak kayıt altına alır. Şartname ile çelişki oluşması durumunda bu kararlar geçerlidir.

## 1. Fotoğrafın Silinmesi ve Paylaşım

1. Belge fotoğrafı yalnızca aktif belge oturumu boyunca `cacheDir/session/` altında tutulur.
2. Yeni tarama başlatıldığında, başlangıç ekranına dönüldüğünde ve uygulama açılışında `cacheDir/session/` klasörü tamamen silinir. Uygulama kapanış geri çağrılarına güvenilmez; açılıştaki temizlik asıl güvencedir.
3. OCR metni ve özet yalnızca bellekte (`ViewModel`) tutulur, diske yazılmaz.
4. "Belgenin fotoğrafını da ekle" onay kutusu varsayılan olarak **kapalı** gelir. İşaretlenirse fotoğraf `FileProvider` ile `FLAG_GRANT_READ_URI_PERMISSION` verilerek paylaşılır; paylaşımdan önce EXIF/konum bilgisi temizlenmiş bir kopya oluşturulur.
5. Paylaşım ekranında şu kısa uyarı gösterilir: *"Gönderdiğiniz fotoğraf, alıcının telefonunda kalır."*

## 2. Metinler ve Çoklu Dil Hazırlığı (Seçenek A)

1. `:core` modülü kullanıcıya gösterilecek arayüz cümlesi **üretmez**. Yapısal veri döndürür: `DocumentType`, `Field` alanları, `DeadlineRule` (ör. `days = 7`, `authority = ICRA_DAIRESI`, `legalRef = "İİK m.62"`), `FraudReason` enum değerleri ve parametreleri, `HelpContact` enum değeri.
2. Kullanıcıya gösterilen tüm cümleler `:app` tarafında `res/values/strings.xml` (biçim argümanları ve gerekirse `plurals`) ile `SummaryFormatter` sınıfı tarafından oluşturulur ve birim testleriyle doğrulanır.
3. **İstisna:** Dile bağlı okuma kuralları (sayıyı kelimeye çevirme, tarih okuma, kısaltma açma, hane hane okuma) `:core/speech` içinde kalır ve ileride başka diller eklenebilmesi için `Locale` parametresi alan `TurkishVerbalizer` olarak tasarlanır.
4. **Gerekçe:** Arayüz ileride Arapça ve Kurmancî dillerine çevrilecektir.

## 3. Belge Türleri ve "Kime Sorabilirim?" Metinleri

### 3a. Mahkeme Yazıları

1. Mahkeme yazıları iki ayrı tür olarak sınıflandırılır:
   - `DAVA_DILEKCESI`: Metinde *"dava dilekçesi"*, *"cevap dilekçesi"*, *"iki hafta içinde cevap"* gibi sinyaller varsa seçilir. 2 haftalık cevap süresi (HMK m.127) yalnızca bu türde gösterilir.
   - `MAHKEME_YAZISI_DIGER`: Karar, duruşma davetiyesi ve diğer mahkeme yazıları. Uygulama kanuni süre **hesaplamaz**; yalnızca belgede geçen tarihleri (ör. duruşma tarihi) *"Belgede yazan tarih"* olarak gösterir.
2. İstinaf ve temyiz süreleri bu sürümde eklenmez.

### 3b. "Kime Sorabilirim?" Metinleri

Doğrulanmış hatlar: `160` (e-Devlet), `189` (Vergi İletişim Merkezi), `170` (Çalışma Hayatı İletişim Merkezi / SGK), `155` (Polis İmdat), `186` (Elektrik Arıza).

- `ICRA_ODEME_EMRI`, `KAMBIYO_ODEME_EMRI`, `DAVA_DILEKCESI`, `MAHKEME_YAZISI_DIGER`:
  > Ücretsiz avukat için baronuzun Adli Yardım Bürosu. Dosyanızı e-Devlet’te görebilirsiniz; yardım hattı 160.
- `TRAFIK_CEZASI`:
  > Cezanızı e-Devlet’ten kontrol edebilirsiniz; yardım hattı 160. Ücretsiz hukuki yardım için baronuzun Adli Yardım Bürosu.
- `AMME_ODEME_EMRI` (alt kurum tespitine göre):
  - Vergi dairesi: `Vergi İletişim Merkezi: 189.`
  - SGK: `ALO 170.`
  - Belediye: `Belgede yazan belediye birimini, belediyenin resmi internet sitesindeki numaradan arayın.` *(153 yazılmaz; her belediyede aynı değildir.)*
  - Kurum tespit edilemezse: `BILINMEYEN` metni kullanılır.
- `FATURA`:
  > Faturayla ilgili sorular: şirketin çağrı merkezi. Elektrik arızası: 186.
- `ILAC_TALIMATI`:
  > Kullanım için doktorunuza veya eczacınıza sorun.
- `BILINMEYEN`:
  > Gönderen kurumu, yazıdaki numaradan değil, kurumun resmi internet sitesinde yazan numaradan arayın. Emin değilseniz e-Devlet: 160.
- **Şüpheli belge** (dolandırıcılık eşiği aşıldıysa, türden bağımsız):
  > e-Devlet: 160. Para gönderdiyseniz hemen bankanızı ve 155 Polis İmdat’ı arayın.

## 4. Hatırlatıcı Kuralları

### 4a. Trafik Cezası

1. Hatırlatıcı ekranında varsayılan olarak ikisi de **işaretli** iki onay kutusu gösterilir:
   - *İtiraz süresi: 15 gün*
   - *İndirimli ödeme süresi: 1 ay (%25 indirim)*
2. Her seçenek ayrı bir alarm olarak kurulur.
3. "1 ay" hesabı: Tebliğ tarihinden sonraki ayın aynı günüdür; o ayda aynı gün yoksa ayın son günü alınır. Hafta sonu ve resmi tatil kaydırma kuralı burada da uygulanır.

### 4b. Geçmişe Düşen Hatırlatma Zamanı

1. Standart hatırlatma zamanı = son günden 2 gün önce, saat `10.00`.
2. Bu zaman geçmişte kalmış ama son gün henüz geçmemişse:
   - Bugün saat `10.00` henüz gelmediyse hatırlatma bugün `10.00`'a, geçtiyse şu andan `1 saat` sonraya kurulur.
   - Hatırlatma hiçbir koşulda son günün saat `10.00`'undan sonraya kurulmaz.
   - Kullanıcıya gösterilen mesaj: *"Süre çok yaklaştı. Belgedeki süre büyük olasılıkla [tarih] günü bitiyor."*
3. Son gün geçmişse hatırlatma **kurulmaz**. Kullanıcıya yalnızca şu mesaj gösterilir: *"Belgedeki süre büyük olasılıkla geçmiş. Vakit kaybetmeden ilgili kuruma ya da baronun Adli Yardım Bürosuna danışın."* Bunun dışında tavsiye cümlesi yazılmaz.

### 4c. Yeniden Başlatma, Minimal Depolama ve Alarm Türü

1. Cihaz yeniden başlatıldığında alarmlar `BOOT_COMPLETED` ile geri yüklenir.
2. Uygulamaya özel DataStore'da yalnızca şu dört alan saklanır: **hatırlatma zamanı**, **son gün tarihi**, **belge türü kodu**, **süre türü kodu**. Tutar, kişi adı, kurum adı, dosya numarası ve belge metni **saklanmaz**.
3. Bildirim metni bu kodlardan `strings.xml` ile üretilir (ör. *"Hatırlatma: İcra ödeme emri. Belgedeki süre büyük olasılıkla 17 Aralık’ta bitiyor."*).
4. Alarm çaldıktan sonra ilgili kayıt DataStore'dan silinir.
5. Başlangıç ekranında küçük bir *"Hatırlatıcılarım"* listesi yer alır; her satırda en az 56 dp dokunma alanına sahip *"İptal et"* düğmesi bulunur.
6. `SCHEDULE_EXACT_ALARM` izni **istenmez**. `setWindow` veya `setAndAllowWhileIdle` ile `10.00–10.30` penceresi yeterlidir. Android 13+ için `POST_NOTIFICATIONS` izni istenir; verilmezse sade dille açıklanır.

## 5. Proje Konumu, Referanslar ve Tarih Kütüphanesi

1. **Proje kökü:** Git deposu ve Android projesi `F:\Claude\resmi-yazi-okuyucu\yazi-okuyucu\` dizininde yer alır.
2. **Görsel ve mimari referanslar:** Tasarım dili için şartname ve `stitch-ekran-prompt.md` esas alınır; üretken yapay zekâ entegrasyonu yalnızca Aşama 5 tasarım notunda belgelenir.
3. **Tarih kütüphanesi:** `:core` içinde KMP uyumu için `kotlinx-datetime` kullanılır; `java.time` yalnızca `:app` içinde Android API sınırlarında kullanılır.
