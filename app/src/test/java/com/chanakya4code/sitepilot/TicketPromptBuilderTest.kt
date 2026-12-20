package com.chanakya4code.sitepilot

import com.chanakya4code.sitepilot.ai.TicketPromptBuilder
import org.junit.Assert.assertEquals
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
}
