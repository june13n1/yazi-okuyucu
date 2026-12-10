package org.yaziokuyucu.core.extract

object TurkishValidators {
    private val CLEAN_WHITESPACE_OR_DASH = Regex("[\\s-]+")

    /**
     * Validates a Turkish IBAN using length (26), TR prefix, and ISO 13616 mod-97 check.
     */
    fun isValidTurkishIban(rawIban: String): Boolean {
        val compact = CLEAN_WHITESPACE_OR_DASH.replace(rawIban, "").uppercase()
        if (compact.length != 26) return false
        if (!compact.startsWith("TR")) return false
        for (i in 2 until 26) {
            if (!compact[i].isDigit()) return false
        }

        // Move first 4 characters ("TRxx") to the end and compute mod 97 digit-by-digit.
        val rearranged = compact.substring(4) + compact.substring(0, 4)
        var remainder = 0
        for (ch in rearranged) {
            if (ch.isDigit()) {
                remainder = (remainder * 10 + (ch - '0')) % 97
            } else if (ch in 'A'..'Z') {
                val value = (ch - 'A') + 10
                remainder = (remainder * 100 + value) % 97
            } else {
                return false
            }
        }
        return remainder == 1
    }

    /**
     * Validates an 11-digit Republic of Türkiye Identity Number (TCKN).
     */
    fun isValidTckn(raw: String): Boolean {
        val digits = raw.trim()
        if (digits.length != 11 || !digits.all { it.isDigit() }) return false
        if (digits[0] == '0') return false

        val d = IntArray(11) { digits[it] - '0' }
        val oddSum = d[0] + d[2] + d[4] + d[6] + d[8]
        val evenSum = d[1] + d[3] + d[5] + d[7]
        val check10 = (((oddSum * 7) - evenSum) % 10 + 10) % 10
        if (check10 != d[9]) return false

        val firstTenSum = (0 until 10).sumOf { d[it] }
        val check11 = firstTenSum % 10
        return check11 == d[10]
    }

    /**
     * Validates a 10-digit Turkish Tax Identification Number (VKN).
     */
    fun isValidVkn(raw: String): Boolean {
        val digits = raw.trim()
        if (digits.length != 10 || !digits.all { it.isDigit() }) return false

        val d = IntArray(10) { digits[it] - '0' }
        var sum = 0
        for (i in 0 until 9) {
            val weightPos = 9 - i
            val tmp = (d[i] + weightPos) % 10
            val term = if (tmp == 9) {
                9
            } else {
                (tmp * (1 shl weightPos)) % 9
            }
            sum += term
        }
        val checkDigit = (10 - (sum % 10)) % 10
        return checkDigit == d[9]
    }
}
