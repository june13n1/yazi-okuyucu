package org.yaziokuyucu.app.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TurkishTtsChunkingTest {
    @Test
    fun splitsLongMultiParagraphDocumentIntoSpeakableChunksWithoutDroppingWords() {
        val longLine = List(80) { "kelime$it" }.joinToString(" ")
        val fullText = "Başlık satırı\n\nBirinci cümle. İkinci cümle!\n$longLine"

        val chunks = TurkishTtsController.splitIntoSpeakableChunks(fullText)

        assertTrue("Expected multiple chunks, got ${chunks.size}", chunks.size >= 4)
        assertTrue("Every chunk must be <= 320 chars", chunks.all { it.length <= 320 })
        assertEquals("Başlık satırı", chunks.first())
        val rejoined = chunks.joinToString(" ")
        assertTrue(rejoined.contains("kelime0"))
        assertTrue(rejoined.contains("kelime79"))
    }
}
