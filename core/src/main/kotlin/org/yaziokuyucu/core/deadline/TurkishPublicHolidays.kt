package org.yaziokuyucu.core.deadline

import kotlinx.datetime.LocalDate

/**
 * Official full-day public holidays in Türkiye for 2026 and 2027.
 *
 * Sources:
 * - 2429 sayılı Ulusal Bayram ve Genel Tatiller Hakkında Kanun (fixed national holidays)
 * - Diyanet İşleri Başkanlığı Dini Günler Takvimi 2026 & 2027 (vakithesaplama.diyanet.gov.tr)
 *
 * Half-day eves (Ramazan/Kurban arifesi & 28 Ekim öğleden sonra) are not included as full-day
 * holidays here; official deadlines are always presented as "büyük olasılıkla".
 */
// DOĞRULANMALI: Resmi Gazete ve Diyanet İşleri Başkanlığı güncel yıllık takvimiyle her yıl teyit edilmelidir.
object TurkishPublicHolidays {
    val HOLIDAYS_2026: Set<LocalDate> = setOf(
        // Fixed national holidays (2429 s.K.)
        LocalDate(2026, 1, 1),   // Yılbaşı
        LocalDate(2026, 4, 23),  // Ulusal Egemenlik ve Çocuk Bayramı
        LocalDate(2026, 5, 1),   // Emek ve Dayanışma Günü
        LocalDate(2026, 5, 19),  // Atatürk'ü Anma, Gençlik ve Spor Bayramı
        LocalDate(2026, 7, 15),  // Demokrasi ve Millî Birlik Günü
        LocalDate(2026, 8, 30),  // Zafer Bayramı
        LocalDate(2026, 10, 29), // Cumhuriyet Bayramı
        // Religious holidays 2026 (Diyanet takvimi) // DOĞRULANMALI
        LocalDate(2026, 3, 20),  // Ramazan Bayramı 1. Gün
        LocalDate(2026, 3, 21),  // Ramazan Bayramı 2. Gün
        LocalDate(2026, 3, 22),  // Ramazan Bayramı 3. Gün
        LocalDate(2026, 5, 27),  // Kurban Bayramı 1. Gün
        LocalDate(2026, 5, 28),  // Kurban Bayramı 2. Gün
        LocalDate(2026, 5, 29),  // Kurban Bayramı 3. Gün
        LocalDate(2026, 5, 30),  // Kurban Bayramı 4. Gün
    )

    val HOLIDAYS_2027: Set<LocalDate> = setOf(
        // Fixed national holidays (2429 s.K.)
        LocalDate(2027, 1, 1),   // Yılbaşı
        LocalDate(2027, 4, 23),  // Ulusal Egemenlik ve Çocuk Bayramı
        LocalDate(2027, 5, 1),   // Emek ve Dayanışma Günü
        LocalDate(2027, 5, 19),  // Atatürk'ü Anma, Gençlik ve Spor Bayramı (ve Kurban 4. Gün)
        LocalDate(2027, 7, 15),  // Demokrasi ve Millî Birlik Günü
        LocalDate(2027, 8, 30),  // Zafer Bayramı
        LocalDate(2027, 10, 29), // Cumhuriyet Bayramı
        // Religious holidays 2027 (Diyanet takvimi) // DOĞRULANMALI
        LocalDate(2027, 3, 9),   // Ramazan Bayramı 1. Gün
        LocalDate(2027, 3, 10),  // Ramazan Bayramı 2. Gün
        LocalDate(2027, 3, 11),  // Ramazan Bayramı 3. Gün
        LocalDate(2027, 5, 16),  // Kurban Bayramı 1. Gün
        LocalDate(2027, 5, 17),  // Kurban Bayramı 2. Gün
        LocalDate(2027, 5, 18),  // Kurban Bayramı 3. Gün
        LocalDate(2027, 5, 19),  // Kurban Bayramı 4. Gün
    )

    val ALL: Set<LocalDate> = HOLIDAYS_2026 + HOLIDAYS_2027

    fun isPublicHoliday(date: LocalDate): Boolean = date in ALL
}
