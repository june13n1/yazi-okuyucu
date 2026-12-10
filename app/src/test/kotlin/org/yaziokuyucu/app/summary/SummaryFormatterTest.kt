package org.yaziokuyucu.app.summary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.yaziokuyucu.app.R
import org.yaziokuyucu.core.summary.TemplateSimplifier
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

class SummaryFormatterTest {

    private class XmlStringsLookup : StringLookup {
        private val idToName: Map<Int, String> = R.string::class.java.fields.associate { field ->
            field.getInt(null) to field.name
        }

        private val nameToValue: Map<String, String> = loadStringsXml()

        override fun getString(resId: Int): String {
            val name = requireNotNull(idToName[resId]) { "Unknown R.string id: $resId" }
            return requireNotNull(nameToValue[name]) { "Missing strings.xml entry: $name" }
        }

        override fun getString(resId: Int, vararg formatArgs: Any): String =
            String.format(Locale.forLanguageTag("tr-TR"), getString(resId), *formatArgs)

        private fun loadStringsXml(): Map<String, String> {
            val candidates = listOf(
                File("src/main/res/values/strings.xml"),
                File("app/src/main/res/values/strings.xml"),
            )
            val file = candidates.first { it.exists() }
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("string")
            val result = mutableMapOf<String, String>()
            for (i in 0 until nodes.length) {
                val elem = nodes.item(i)
                val name = elem.attributes.getNamedItem("name").nodeValue
                result[name] = elem.textContent.replace("\\n", "\n")
            }
            return result
        }
    }

    private val simplifier = TemplateSimplifier()
    private val formatter = SummaryFormatter(XmlStringsLookup())

    @Test
    fun formatsLegitimateIcraPaymentOrderAndSpokenOrder() {
        val ocr = """
            T.C.
            ANKARA 4. İCRA DAİRESİ
            Dosya No: 2026/18342 Esas
            Örnek No: 7
            İLAMSIZ TAKİPLERDE ÖDEME EMRİ
            Alacaklı: [Alacaklı Kurum A.Ş.]
            Borçlu: [Ad Soyad]
            Toplam Borç Tutarı: 18.450,00 TL
            İşbu ödeme emrinin tebliğinden itibaren 7 (yedi) gün içinde borcu ödemeniz
            veya itirazda bulunmanız gerekmektedir.
        """.trimIndent()

        val formatted = formatter.format(simplifier.simplify(ocr))

        assertEquals("İCRA ÖDEME EMRİ", formatted.typeBadge)
        assertFalse(formatted.isSuspicious)
        assertTrue(formatted.canScheduleReminder)
        assertEquals("7 gün", formatted.deadlineValue)
        assertEquals("18.450,00 TL", formatted.amountDisplay)
        assertTrue(formatted.senderLine.contains("2026/18342 Esas"))
        assertNotNull(formatted.requestQuote)
        assertTrue(formatted.requestQuote!!.startsWith("Yazıda:"))
        assertEquals(
            "Ücretsiz avukat için baronuzun Adli Yardım Bürosu. Dosyanızı e-Devlet’te görebilirsiniz; yardım hattı 160.",
            formatted.whoToAsk,
        )
        assertEquals(
            "Bu bir açıklamadır; avukat, doktor ya da kurum görüşü değildir.",
            formatted.disclaimer,
        )

        // Verify required spoken order: type -> sender -> what is requested -> deadline -> amount
        val script = formatted.spokenScript
        val idxType = script.indexOf("İcra ödeme emri")
        val idxSender = script.indexOf("Kimden:")
        val idxRequested = script.indexOf("Borcu 7 gün içinde")
        val idxDeadline = script.indexOf("Süre:")
        val idxAmount = script.indexOf("on sekiz bin dört yüz elli lira")
        assertTrue("Expected ordered spoken script, got: $script", idxType in 0 until idxSender)
        assertTrue("Expected sender before requested: $script", idxSender < idxRequested)
        assertTrue("Expected requested before deadline: $script", idxRequested < idxDeadline)
        assertTrue("Expected deadline before amount: $script", idxDeadline < idxAmount)
    }

    @Test
    fun formatsSuspectedFraudWithoutReminderAndWithFraudHelpContact() {
        val scam = """
            ACİL ÖDEME TALEBİ - İCRA BİLDİRİMİ
            Sayın [Ad Soyad],
            24 saat içinde 12.500,00 TL ödemezseniz hapis cezası uygulanacaktır.
            Alıcı: [Sahte Kişi Adı]
            IBAN: TR88 0000 1000 0000 0000 0000 00
            Bilgi için arayın: 0532 000 00 00
        """.trimIndent()

        val formatted = formatter.format(simplifier.simplify(scam))

        assertTrue(formatted.isSuspicious)
        assertFalse(formatted.canScheduleReminder)
        assertNull(formatted.deadlineValue)
        assertEquals("ÖDEME TALEBİ", formatted.typeBadge)
        assertEquals("Dikkat: Bu yazı sahte olabilir", formatted.fraudAlertTitle)
        assertTrue(formatted.fraudReasons.size >= 3)
        assertEquals(
            "Ödemeden önce e-Devlet’ten kontrol edin ya da 160’ı arayın. Yazıdaki numarayı aramayın.",
            formatted.fraudAlertFooter,
        )
        assertEquals(
            "e-Devlet: 160. Para gönderdiyseniz hemen bankanızı ve 155 Polis İmdat’ı arayın.",
            formatted.whoToAsk,
        )
        assertTrue(formatted.spokenScript.startsWith("Dikkat: Bu yazı sahte olabilir."))
    }

    @Test
    fun formatsOtherCourtLetterWithDocumentDateOnlyAndNoCalculatedDeadline() {
        val hearing = """
            T.C. ANKARA 5. AİLE MAHKEMESİ
            Dosya No: 2026/310 Esas
            DURUŞMA DAVETİYESİ
            Duruşma Günü: 18.01.2027
        """.trimIndent()

        val formatted = formatter.format(simplifier.simplify(hearing))

        assertEquals("MAHKEME YAZISI", formatted.typeBadge)
        assertEquals("BELGEDE YAZAN TARİH", formatted.deadlineTitle)
        assertEquals("18.01.2027", formatted.deadlineValue)
        assertFalse(formatted.canScheduleReminder)
        assertNull(formatted.deadlineLegalRef)
    }

    @Test
    fun formatsTrafficFineWithCombinedDeadlinesAndExactHelpText() {
        val traffic = """
            T.C. EMNİYET GENEL MÜDÜRLÜĞÜ
            TRAFİK İDARİ PARA CEZASI KARAR TUTANAĞI
            Plaka: 06 ABC 123
            Ceza Tutarı: 2.167,00 TL
            2918 sayılı Karayolları Trafik Kanunu uyarınca 1 ay içinde %25 indirimli ödeme yapılabilir.
        """.trimIndent()

        val formatted = formatter.format(simplifier.simplify(traffic))

        assertEquals("TRAFİK CEZASI", formatted.typeBadge)
        assertTrue(formatted.canScheduleReminder)
        assertEquals("İtiraz: 15 gün · İndirimli ödeme: 1 ay (%25 indirim)", formatted.deadlineValue)
        assertEquals("2.167,00 TL", formatted.amountDisplay)
        assertEquals(
            "Cezanızı e-Devlet’ten kontrol edebilirsiniz; yardım hattı 160. Ücretsiz hukuki yardım için baronuzun Adli Yardım Bürosu.",
            formatted.whoToAsk,
        )
    }

    @Test
    fun formatsAmmeMunicipalityWithout153() {
        val muni = """
            T.C. KADIKÖY BELEDİYE BAŞKANLIĞI
            ÖDEME EMRİ
            6183 sayılı Amme Alacakları Kanunu gereğince Emlak Vergisi borç tutarı: 1.940,00 TL
            15 gün içinde ödeme yapmanız gerekir.
        """.trimIndent()

        val formatted = formatter.format(simplifier.simplify(muni))

        assertEquals("AMME ÖDEME EMRİ", formatted.typeBadge)
        assertEquals("15 gün", formatted.deadlineValue)
        assertEquals(
            "Belgede yazan belediye birimini, belediyenin resmi internet sitesindeki numaradan arayın.",
            formatted.whoToAsk,
        )
        assertFalse(formatted.whoToAsk.contains("153"))
    }

    @Test
    fun formatsSharePreviewAndReminderNotificationFromStringsXml() {
        val ocr = """
            T.C. ANKARA 4. İCRA DAİRESİ
            Dosya No: 2026/18342 Esas
            Örnek No: 7
            İLAMSIZ TAKİPLERDE ÖDEME EMRİ
            Toplam Borç Tutarı: 18.450,00 TL
            7 gün içinde ödemeniz gerekir.
        """.trimIndent()

        val summary = simplifier.simplify(ocr)
        val shareMessage = formatter.formatShareMessage(summary)
        assertTrue(shareMessage.contains("İcra ödeme emri"))
        assertTrue(shareMessage.contains("18.450,00 TL"))
        assertTrue(shareMessage.contains("7 gün"))
        assertTrue(shareMessage.endsWith("Bir bakabilir misin?"))

        val notifBody = org.yaziokuyucu.app.reminder.ReminderDateFormatter.formatNotificationBody(
            documentType = org.yaziokuyucu.core.classify.DocumentType.ICRA_ODEME_EMRI,
            deadlineKind = org.yaziokuyucu.core.rules.DeadlineKind.PAYMENT_OR_OBJECTION,
            effectiveDueDate = kotlinx.datetime.LocalDate(2026, 12, 17),
            strings = XmlStringsLookup(),
        )
        assertTrue(notifBody, notifBody.contains("İcra ödeme emri"))
        assertTrue(notifBody, notifBody.contains("17 Aralık"))
    }
}
