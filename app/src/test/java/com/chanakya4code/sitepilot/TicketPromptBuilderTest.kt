package com.chanakya4code.sitepilot

import com.chanakya4code.sitepilot.ai.SpeechLanguage
import com.chanakya4code.sitepilot.ai.TicketPromptBuilder
import com.chanakya4code.sitepilot.ai.WhisperTaskConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TicketPromptBuilderTest {

    @Test
    fun parseLlmJson_stripsMarkdownFencesAndExtraText() {
        val raw = """
            Sure, here is the ticket:
            ```json
            {
              "title": "Burst pipe near pillar 4",
              "category": "plumbing",
              "locationHint": "Basement B2 Pillar 4",
              "severity": "high",
              "actionRequired": "Close riser valve and repair joint.",
              "description": "Active water leak observed beside structural pillar 4.",
              "extraIgnoredField": true
            }
            ```
        """.trimIndent()

        val draft = TicketPromptBuilder.parseLlmJsonOrNull(raw)
        assertNotNull(draft)
        assertEquals("Burst pipe near pillar 4", draft!!.title)
        assertEquals("PLUMBING", draft.category)
        assertEquals("HIGH", draft.severity)
        assertEquals("Basement B2 Pillar 4", draft.locationHint)
    }

    @Test
    fun parseLlmJson_returnsNullOnBrokenJson() {
        assertNull(TicketPromptBuilder.parseLlmJsonOrNull("no json here at all"))
        assertNull(TicketPromptBuilder.parseLlmJsonOrNull("{title: broken"))
    }

    @Test
    fun heuristicExtract_detectsPlumbingUrgentAndLocation() {
        val draft = TicketPromptBuilder.heuristicExtract(
            "Water leaking from pipe near pillar 4 in basement B2, urgent plumbing fix needed"
        )
        assertEquals("PLUMBING", draft.category)
        assertEquals("HIGH", draft.severity)
        assertTrue(draft.locationHint.contains("pillar 4", ignoreCase = true) ||
            draft.locationHint.contains("basement B2", ignoreCase = true))
        assertTrue(draft.actionRequired.isNotBlank())
    }

    @Test
    fun heuristicExtract_detectsCriticalElectrical() {
        val draft = TicketPromptBuilder.heuristicExtract(
            "Emergency sparking live wire exposed in zone A3 electrical panel"
        )
        assertEquals("ELECTRICAL", draft.category)
        assertEquals("CRITICAL", draft.severity)
    }

    @Test
    fun heuristicExtract_handlesBlankNote() {
        val draft = TicketPromptBuilder.heuristicExtract("   ")
        assertEquals("GENERAL", draft.category)
        assertEquals("MEDIUM", draft.severity)
        assertEquals("Unspecified", draft.locationHint)
    }

    @Test
    fun heuristicExtract_hinglishOutputsEnglishFields() {
        val draft = TicketPromptBuilder.heuristicExtract(
            "Basement B2 pillar 4 ke paas pipe se paani leak ho raha hai, urgent fix chahiye"
        )
        assertEquals("PLUMBING", draft.category)
        assertEquals("HIGH", draft.severity)
        assertTrue(draft.locationHint.contains("Basement B2", ignoreCase = true))
        assertTrue(draft.locationHint.contains("Pillar 4", ignoreCase = true))
        assertFalse(draft.title.contains("paani", ignoreCase = true))
        assertTrue(draft.title.contains("water leak", ignoreCase = true))
        assertFalse(draft.description.contains("ho raha", ignoreCase = true))
    }

    @Test
    fun heuristicExtract_hindiDevanagariOutputsStrictEnglish() {
        val draft = TicketPromptBuilder.heuristicExtract(
            "बेसमेंट बी2 पिलर 4 के पास बिजली की तार से चिंगारी निकल रही है, तुरंत बंद करो"
        )
        assertEquals("ELECTRICAL", draft.category)
        assertEquals("CRITICAL", draft.severity)
        assertTrue(draft.locationHint.contains("Basement B2", ignoreCase = true))
        assertTrue(draft.locationHint.contains("Pillar 4", ignoreCase = true))
        assertFalse(hasDevanagari(draft.title))
        assertFalse(hasDevanagari(draft.description))
        assertFalse(hasDevanagari(draft.actionRequired))
        assertFalse(hasDevanagari(draft.locationHint))
    }

    @Test
    fun heuristicExtract_marathiDevanagariOutputsStrictEnglish() {
        val draft = TicketPromptBuilder.heuristicExtract(
            "बेसमेंट B2 मध्ये पिलर 5 जवळ पाइप मधून पाणी गळत आहे, खूप मोठा लिकेज आहे"
        )
        assertEquals("PLUMBING", draft.category)
        assertEquals("HIGH", draft.severity)
        assertTrue(draft.locationHint.contains("Basement B2", ignoreCase = true))
        assertTrue(draft.locationHint.contains("Pillar 5", ignoreCase = true))
        assertFalse(hasDevanagari(draft.title))
        assertFalse(hasDevanagari(draft.description))
        assertFalse(hasDevanagari(draft.actionRequired))
        assertFalse(hasDevanagari(draft.locationHint))
    }

    @Test
    fun heuristicExtract_kannadaAndKanglishOutputStrictEnglish() {
        val kannadaDraft = TicketPromptBuilder.heuristicExtract(
            "ಬೇಸ್ಮೆಂಟ್ ಬಿ2 ಪಿಲ್ಲರ್ 4 ಹತ್ತಿರ ಪೈಪ್ ನಿಂದ ನೀರು ಸೋರುತ್ತಿದೆ, ತುಂಬಾ ಲೀಕೇಜ್ ಇದೆ"
        )
        assertEquals("PLUMBING", kannadaDraft.category)
        assertEquals("HIGH", kannadaDraft.severity)
        assertTrue(kannadaDraft.locationHint.contains("Basement B2", ignoreCase = true))
        assertTrue(kannadaDraft.locationHint.contains("Pillar 4", ignoreCase = true))
        assertFalse(hasKannada(kannadaDraft.title))
        assertFalse(hasKannada(kannadaDraft.description))
        assertFalse(hasKannada(kannadaDraft.actionRequired))
        assertFalse(hasKannada(kannadaDraft.locationHint))

        val kanglishDraft = TicketPromptBuilder.heuristicExtract(
            "Basement B2 pillar 3 hattira gode biruku ide, tumba danger apaya takshana nodi"
        )
        assertEquals("STRUCTURAL", kanglishDraft.category)
        assertEquals("CRITICAL", kanglishDraft.severity)
        assertTrue(kanglishDraft.locationHint.contains("Basement B2", ignoreCase = true))
        assertFalse(kanglishDraft.title.contains("hattira", ignoreCase = true))
    }

    @Test
    fun whisperTaskConfig_protectsEnglishOnlyModelAndTranslatesMultilingual() {
        assertEquals("" to "transcribe", WhisperTaskConfig.resolve(SpeechLanguage.HINDI, isEnglishOnlyModel = true))
        assertEquals("" to "transcribe", WhisperTaskConfig.resolve(SpeechLanguage.MARATHI, isEnglishOnlyModel = true))
        assertEquals("" to "transcribe", WhisperTaskConfig.resolve(SpeechLanguage.KANNADA, isEnglishOnlyModel = true))
        assertEquals("hi" to "translate", WhisperTaskConfig.resolve(SpeechLanguage.HINDI, isEnglishOnlyModel = false))
        assertEquals("hi" to "translate", WhisperTaskConfig.resolve(SpeechLanguage.HINGLISH, isEnglishOnlyModel = false))
        assertEquals("mr" to "translate", WhisperTaskConfig.resolve(SpeechLanguage.MARATHI, isEnglishOnlyModel = false))
        assertEquals("kn" to "translate", WhisperTaskConfig.resolve(SpeechLanguage.KANNADA, isEnglishOnlyModel = false))
        assertEquals("" to "translate", WhisperTaskConfig.resolve(SpeechLanguage.AUTO, isEnglishOnlyModel = false))
        assertEquals("en" to "transcribe", WhisperTaskConfig.resolve(SpeechLanguage.ENGLISH, isEnglishOnlyModel = false))
    }

    private fun hasDevanagari(text: String): Boolean = text.any { it in '\u0900'..'\u097F' }
    private fun hasKannada(text: String): Boolean = text.any { it in '\u0C80'..'\u0CFF' }
}
