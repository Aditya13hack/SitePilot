package com.chanakya4code.sitepilot

import com.chanakya4code.sitepilot.ai.LocalModelStatus
import com.chanakya4code.sitepilot.data.model.FeedFilter
import com.chanakya4code.sitepilot.data.model.SignatureVerification
import com.chanakya4code.sitepilot.data.model.SyncEventType
import com.chanakya4code.sitepilot.data.model.TicketCategory
import com.chanakya4code.sitepilot.data.model.TicketSeverity
import com.chanakya4code.sitepilot.data.model.TicketStatus
import com.chanakya4code.sitepilot.data.model.UserRole
import com.chanakya4code.sitepilot.ui.i18n.AppLanguage
import com.chanakya4code.sitepilot.ui.i18n.AppStrings
import com.chanakya4code.sitepilot.ui.i18n.EnglishStrings
import com.chanakya4code.sitepilot.ui.i18n.HindiStrings
import com.chanakya4code.sitepilot.ui.i18n.KannadaStrings
import com.chanakya4code.sitepilot.ui.i18n.MarathiStrings
import com.chanakya4code.sitepilot.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppLocalizationTest {

    @Test
    fun fromCode_resolvesAllSupportedLanguagesAndDefaultsToEnglish() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.HINDI, AppLanguage.fromCode("hi"))
        assertEquals(AppLanguage.MARATHI, AppLanguage.fromCode("MR"))
        assertEquals(AppLanguage.KANNADA, AppLanguage.fromCode("kn"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode(null))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("fr"))
    }

    @Test
    fun stringsFor_mapsEachLanguageToDistinctBundle() {
        assertEquals(EnglishStrings, stringsFor(AppLanguage.ENGLISH))
        assertEquals(HindiStrings, stringsFor(AppLanguage.HINDI))
        assertEquals(MarathiStrings, stringsFor(AppLanguage.MARATHI))
        assertEquals(KannadaStrings, stringsFor(AppLanguage.KANNADA))
    }

    @Test
    fun allStringFields_areNonBlankAcrossAllFourLanguages() {
        val bundles = listOf(EnglishStrings, HindiStrings, MarathiStrings, KannadaStrings)
        val stringGetters = AppStrings::class.java.declaredMethods.filter {
            it.parameterCount == 0 &&
                it.returnType == String::class.java &&
                it.name.startsWith("get")
        }
        assertTrue("Expected AppStrings getters", stringGetters.size > 100)

        bundles.forEach { bundle ->
            stringGetters.forEach { getter ->
                val value = getter.invoke(bundle) as String
                assertTrue(
                    "Blank value for ${getter.name} in ${bundle.language}",
                    value.isNotBlank()
                )
            }
        }
    }

    @Test
    fun hindiAndMarathi_useDevanagariScriptAndFormatSafely() {
        listOf(HindiStrings, MarathiStrings).forEach { s ->
            assertTrue("newSnag missing Devanagari in ${s.language}", hasDevanagari(s.newSnag))
            assertTrue("captureTitle missing Devanagari in ${s.language}", hasDevanagari(s.captureTitle))
            assertTrue("radarTitle missing Devanagari in ${s.language}", hasDevanagari(s.radarTitle))
            assertTrue("saveAndBroadcast missing Devanagari in ${s.language}", hasDevanagari(s.saveAndBroadcast))
            assertTrue("voiceAutoDetectHint missing Devanagari in ${s.language}", hasDevanagari(s.voiceAutoDetectHint))

            // Verify printf-style format strings never crash with real arguments
            assertTrue(String.format(Locale.US, s.stopRecordingFmt, 7).contains("07"))
            assertTrue(String.format(Locale.US, s.zoomResetFmt, 220).contains("220"))
            assertTrue(String.format(Locale.US, s.switchPinSubtitleFmt, "Aarav", s.roleLabel(UserRole.SUPERVISOR)).contains("Aarav"))
            assertTrue(String.format(Locale.US, s.msgManifestBroadcastFmt, 2).contains("2"))
            assertTrue(String.format(Locale.US, s.notifConnectedFmt, 3).contains("3"))
        }
        assertTrue("newSnag missing Kannada script", hasKannada(KannadaStrings.newSnag))
        assertTrue("captureTitle missing Kannada script", hasKannada(KannadaStrings.captureTitle))
        assertTrue("radarTitle missing Kannada script", hasKannada(KannadaStrings.radarTitle))
        assertTrue("saveAndBroadcast missing Kannada script", hasKannada(KannadaStrings.saveAndBroadcast))
        assertTrue("voiceAutoDetectHint missing Kannada script", hasKannada(KannadaStrings.voiceAutoDetectHint))
        assertTrue(String.format(Locale.US, KannadaStrings.stopRecordingFmt, 7).contains("07"))
        assertTrue(String.format(Locale.US, KannadaStrings.zoomResetFmt, 220).contains("220"))
        assertTrue(String.format(Locale.US, KannadaStrings.switchPinSubtitleFmt, "Aarav", KannadaStrings.roleLabel(UserRole.SUPERVISOR)).contains("Aarav"))
        assertTrue(String.format(Locale.US, KannadaStrings.msgManifestBroadcastFmt, 2).contains("2"))
        assertTrue(String.format(Locale.US, KannadaStrings.notifConnectedFmt, 3).contains("3"))
    }

    @Test
    fun enumAndStatusHelpers_coverEveryValueInAllLanguages() {
        val statusSmall = LocalModelStatus(
            sttDirPath = "/tmp/stt",
            sherpaAarPresent = true,
            hasSttModelFiles = true,
            sttModelReady = true,
            sttIsMultilingual = true,
            sttSummary = "",
            llmModelPath = "/tmp/llm",
            llmModelReady = true,
            llmFileSizeMb = 557L,
            adbPushCommand = "",
            multilingualSttHelpCommand = ""
        )
        listOf(EnglishStrings, HindiStrings, MarathiStrings, KannadaStrings).forEach { s ->
            TicketSeverity.entries.forEach { assertTrue(s.severityLabel(it).isNotBlank()) }
            TicketCategory.entries.forEach { assertTrue(s.categoryLabel(it).isNotBlank()) }
            TicketStatus.entries.forEach { assertTrue(s.statusLabel(it).isNotBlank()) }
            UserRole.entries.forEach {
                assertTrue(s.roleLabel(it).isNotBlank())
                assertTrue(s.roleShortLabel(it).isNotBlank())
                assertTrue(s.roleSummary(it).isNotBlank())
            }
            SignatureVerification.entries.forEach {
                assertTrue(s.signatureLabel(it, false).isNotBlank())
                assertTrue(s.signatureLabel(it, true).isNotBlank())
            }
            FeedFilter.entries.forEach { assertTrue(s.filterLabel(it).isNotBlank()) }
            SyncEventType.entries.forEach { assertTrue(s.syncEventLabel(it.name).isNotBlank()) }
            assertTrue(s.sttSummaryText(statusSmall).contains("Whisper Small"))
            assertTrue(s.meshStatusText("Mesh stopped").isNotBlank())
            assertTrue(s.meshStatusText("Active · P2P_CLUSTER").contains("P2P_CLUSTER"))
            assertTrue(s.aiActivityLabel("Idle").isNotBlank())
            assertTrue(s.peerStatusText("Connected").isNotBlank())
        }
    }

    private fun hasDevanagari(text: String): Boolean = text.any { it in '\u0900'..'\u097F' }
    private fun hasKannada(text: String): Boolean = text.any { it in '\u0C80'..'\u0CFF' }
}
