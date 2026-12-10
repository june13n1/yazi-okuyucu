package org.yaziokuyucu.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.yaziokuyucu.app.reminder.StoredReminder
import org.yaziokuyucu.app.speech.TtsAvailability
import org.yaziokuyucu.app.speech.TtsUiState
import org.yaziokuyucu.app.summary.AndroidStringLookup
import org.yaziokuyucu.app.summary.SummaryFormatter
import org.yaziokuyucu.app.ui.screens.FullTextScreen
import org.yaziokuyucu.app.ui.screens.HomeScreen
import org.yaziokuyucu.app.ui.screens.ReminderScreen
import org.yaziokuyucu.app.ui.screens.ShareScreen
import org.yaziokuyucu.app.ui.screens.SummaryScreen
import org.yaziokuyucu.app.ui.theme.YaziOkuyucuTheme
import org.yaziokuyucu.core.classify.DocumentType
import org.yaziokuyucu.core.rules.DeadlineKind
import org.yaziokuyucu.core.summary.TemplateSimplifier

@RunWith(AndroidJUnit4::class)
class AccessibilityComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val simplifier = TemplateSimplifier()

    private fun formatter(): SummaryFormatter {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        return SummaryFormatter(AndroidStringLookup(ctx.resources))
    }

    private fun assertAllClickableNodesAccessible(rule: ComposeContentTestRule) {
        val density = rule.density
        val clickableNodes = rule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick),
            useUnmergedTree = false,
        ).fetchSemanticsNodes()

        assertTrue("Expected at least one clickable control", clickableNodes.isNotEmpty())

        for (node in clickableNodes) {
            val contentDescriptions = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            assertTrue(
                "Clickable node missing contentDescription: config=${node.config}",
                contentDescriptions.any { it.isNotBlank() },
            )

            val measuredSize = node.size
            val widthDp = with(density) { measuredSize.width.toDp().value }
            val heightDp = with(density) { measuredSize.height.toDp().value }
            // Allow 0.5dp float rounding tolerance
            assertTrue(
                "Touch target width ${widthDp}dp < 56dp for $contentDescriptions",
                widthDp >= 55.5f,
            )
            assertTrue(
                "Touch target height ${heightDp}dp < 56dp for $contentDescriptions",
                heightDp >= 55.5f,
            )
        }
    }

    @Test
    fun homeScreen_allButtonsHaveContentDescriptionAnd56dpTouchTargets() {
        val sampleReminder = StoredReminder(
            id = 1,
            triggerEpochMillis = 1_797_318_000_000L,
            effectiveDueDateIso = "2026-12-17",
            documentType = DocumentType.ICRA_ODEME_EMRI,
            deadlineKind = DeadlineKind.PAYMENT_OR_OBJECTION,
        )

        composeRule.setContent {
            YaziOkuyucuTheme {
                HomeScreen(
                    errorMessage = null,
                    reminders = listOf(sampleReminder),
                    onReadClick = {},
                    onHelpClick = {},
                    onCancelReminder = {},
                )
            }
        }

        assertAllClickableNodesAccessible(composeRule)
        composeRule.onNodeWithText("Oku").assertIsDisplayed()
        composeRule.onNodeWithText("İptal et").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun summaryScreen_buttonsAccessibleAndFraudHidesReminder() {
        val scam = """
            ACİL ÖDEME TALEBİ - İCRA BİLDİRİMİ
            24 saat içinde 12.500,00 TL ödemezseniz hapis cezası uygulanacaktır.
            Alıcı: [Sahte Kişi Adı]
            IBAN: TR88 0000 1000 0000 0000 0000 00
        """.trimIndent()
        val formatted = formatter().format(simplifier.simplify(scam))

        composeRule.setContent {
            YaziOkuyucuTheme {
                SummaryScreen(
                    summary = formatted,
                    ttsState = TtsUiState(availability = TtsAvailability.READY),
                    onNewDocumentClick = {},
                    onSetReminderClick = {},
                    onReadFullTextClick = {},
                    onSendFamilyClick = {},
                    onPauseOrResume = {},
                    onReplay = {},
                    onToggleSpeed = {},
                )
            }
        }

        assertAllClickableNodesAccessible(composeRule)
        composeRule.onNodeWithText("Dikkat: Bu yazı sahte olabilir").assertIsDisplayed()
        composeRule.onNodeWithText("Hatırlatıcı kur").assertDoesNotExist()
    }

    @Test
    fun fullTextAndShareScreens_buttonsAccessibleAndPhotoOffByDefault() {
        composeRule.setContent {
            YaziOkuyucuTheme {
                ShareScreen(
                    previewMessage = "İcra ödeme emri\nTutar: 18.450,00 TL\nBir bakabilir misin?",
                    hasSessionPhoto = true,
                    onBackClick = {},
                    onSendClick = {},
                )
            }
        }

        assertAllClickableNodesAccessible(composeRule)
        composeRule.onNodeWithContentDescription(
            "Paylaşıma belgenin konum bilgisi temizlenmiş fotoğrafını ekle",
        ).assertIsOff()
        composeRule.onNodeWithText("Gönderdiğiniz fotoğraf, alıcının telefonunda kalır.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun fullTextScreen_accessibleAndIncreaseFontWorks() {
        composeRule.setContent {
            YaziOkuyucuTheme {
                FullTextScreen(
                    normalizedText = "ANKARA 4. İCRA DAİRESİ Dosya 2026/18342 Esas Tutar: 18.450,00 TL",
                    highlightedSpans = listOf(0..22, 53..64),
                    ttsState = TtsUiState(availability = TtsAvailability.READY),
                    onBackClick = {},
                    onPauseOrResume = {},
                    onReplayFullText = {},
                    onToggleSpeed = {},
                )
            }
        }

        assertAllClickableNodesAccessible(composeRule)
        composeRule.onNodeWithText("A+").performClick()
        composeRule.onNodeWithText("Belgenin tamamı").assertIsDisplayed()
    }

    @Test
    fun reminderScreen_trafficCheckboxesDefaultCheckedAndAccessible() {
        val traffic = """
            T.C. EMNİYET GENEL MÜDÜRLÜĞÜ
            TRAFİK İDARİ PARA CEZASI KARAR TUTANAĞI
            Plaka: 06 ABC 123
            Ceza Tutarı: 2.167,00 TL
            2918 sayılı Karayolları Trafik Kanunu uyarınca 1 ay içinde %25 indirimli ödeme yapılabilir.
        """.trimIndent()
        val summary = simplifier.simplify(traffic)

        composeRule.setContent {
            YaziOkuyucuTheme {
                ReminderScreen(
                    summary = summary,
                    today = LocalDate(2026, 12, 10),
                    now = LocalDateTime(2026, 12, 10, 15, 0),
                    notificationPermissionDenied = false,
                    onOpenNotificationSettings = {},
                    onBackClick = {},
                    onSaveReminders = {},
                )
            }
        }

        assertAllClickableNodesAccessible(composeRule)
        composeRule.onNodeWithContentDescription("İtiraz süresi: 15 gün").assertIsOn()
        composeRule.onNodeWithContentDescription("İndirimli ödeme süresi: 1 ay (%25 indirim)").assertIsOn()
    }

    @Test
    fun summaryScreen_at200PercentFontScale_remainsScrollableAndAccessible() {
        val icra = """
            T.C. ANKARA 4. İCRA DAİRESİ
            Dosya No: 2026/18342 Esas
            Örnek No: 7
            İLAMSIZ TAKİPLERDE ÖDEME EMRİ
            Toplam Borç Tutarı: 18.450,00 TL
            Tebliğden itibaren 7 gün içinde borcu ödemeniz gerekir.
        """.trimIndent()
        val formatted = formatter().format(simplifier.simplify(icra))

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
            ) {
                YaziOkuyucuTheme {
                    SummaryScreen(
                        summary = formatted,
                        ttsState = TtsUiState(availability = TtsAvailability.READY),
                        onNewDocumentClick = {},
                        onSetReminderClick = {},
                        onReadFullTextClick = {},
                        onSendFamilyClick = {},
                        onPauseOrResume = {},
                        onReplay = {},
                        onToggleSpeed = {},
                    )
                }
            }
        }

        assertAllClickableNodesAccessible(composeRule)
        composeRule.onNodeWithText("İCRA ÖDEME EMRİ").assertIsDisplayed()
        composeRule.onNodeWithText("Hatırlatıcı kur").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Bu bir açıklamadır; avukat, doktor ya da kurum görüşü değildir.")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
