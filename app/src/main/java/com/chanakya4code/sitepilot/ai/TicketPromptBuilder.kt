package com.chanakya4code.sitepilot.ai

import com.chanakya4code.sitepilot.data.model.TicketCategory
import com.chanakya4code.sitepilot.data.model.TicketSeverity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class StructuredTicketDraft(
    val title: String,
    val category: String,
    val locationHint: String,
    val severity: String,
    val actionRequired: String,
    val description: String
) {
    fun normalized(): StructuredTicketDraft = StructuredTicketDraft(
        title = title.trim().ifBlank { "Site defect observation" }.take(80),
        category = TicketCategory.fromRaw(category).name,
        locationHint = locationHint.trim().ifBlank { "Unspecified" }.take(96),
        severity = TicketSeverity.fromRaw(severity).name,
        actionRequired = actionRequired.trim().ifBlank { "Inspect defect and assign repair crew." }.take(180),
        description = description.trim().ifBlank { title.trim().ifBlank { "Field defect recorded." } }.take(360)
    )
}

object TicketPromptBuilder {
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    val SYSTEM_INSTRUCTION: String = """
        You convert spoken field inspection notes into one JSON object.
        Output only raw JSON with no markdown fences, comments, or extra prose.
        Required keys:
        - "title": concise 4 to 7 word defect title
        - "category": one of ["ELECTRICAL", "PLUMBING", "STRUCTURAL", "SAFETY", "HVAC", "GENERAL"]
        - "locationHint": specific zone, floor, room, pillar, or "Unspecified"
        - "severity": one of ["CRITICAL", "HIGH", "MEDIUM", "LOW"]
        - "actionRequired": short concrete repair or safety step
        - "description": clean 1 to 2 sentence technical summary
    """.trimIndent()

    fun buildUserPrompt(transcript: String): String =
        "Inspector voice note:\n\"${transcript.trim()}\"\n\nReturn the JSON object now."

    fun parseLlmJsonOrNull(rawResponse: String): StructuredTicketDraft? {
        val cleaned = rawResponse
            .replace("```json", "", ignoreCase = true)
            .replace("```JSON", "")
            .replace("```", "")
            .trim()
        val firstBrace = cleaned.indexOf('{')
        val lastBrace = cleaned.lastIndexOf('}')
        if (firstBrace < 0 || lastBrace <= firstBrace) return null
        val jsonSlice = cleaned.substring(firstBrace, lastBrace + 1)
        return runCatching {
            lenientJson.decodeFromString<StructuredTicketDraft>(jsonSlice).normalized()
        }.getOrNull()
    }

    fun heuristicExtract(rawTranscript: String): StructuredTicketDraft {
        val transcript = rawTranscript.trim()
        if (transcript.isBlank()) {
            return StructuredTicketDraft(
                title = "Field defect observation",
                category = TicketCategory.GENERAL.name,
                locationHint = "Unspecified",
                severity = TicketSeverity.MEDIUM.name,
                actionRequired = "Capture details and assign field technician.",
                description = "Defect ticket created without a voice transcript."
            )
        }

        val lower = transcript.lowercase()
        val category = detectCategory(lower)
        val severity = detectSeverity(lower)
        val locationHint = extractLocationHint(transcript)
        val title = buildConciseTitle(category, transcript)
        val actionRequired = suggestAction(category, severity)
        val description = transcript.replaceFirstChar { it.uppercase() }
            .let { if (it.endsWith(".") || it.endsWith("!") || it.endsWith("?")) it else "$it." }

        return StructuredTicketDraft(
            title = title,
            category = category.name,
            locationHint = locationHint,
            severity = severity.name,
            actionRequired = actionRequired,
            description = description
        ).normalized()
    }

    private fun detectCategory(lower: String): TicketCategory = when {
        containsAny(lower, "spark", "wire", "cable", "breaker", "panel", "voltage", "socket", "shock", "electrical", "short circuit", "light") ->
            TicketCategory.ELECTRICAL
        containsAny(lower, "leak", "pipe", "water", "drain", "valve", "sewage", "flood", "plumb", "tap", "toilet", "moisture") ->
            TicketCategory.PLUMBING
        containsAny(lower, "crack", "pillar", "beam", "slab", "concrete", "rebar", "spall", "wall", "ceiling", "column", "structural", "rust") ->
            TicketCategory.STRUCTURAL
        containsAny(lower, "fire", "exit", "railing", "guard", "helmet", "ppe", "hazard", "slip", "fall", "barricade", "smoke", "extinguisher", "safety") ->
            TicketCategory.SAFETY
        containsAny(lower, "hvac", "duct", "vent", "ac ", "air cond", "chiller", "fan", "airflow", "filter", "thermostat", "exhaust") ->
            TicketCategory.HVAC
        else -> TicketCategory.GENERAL
    }

    private fun detectSeverity(lower: String): TicketSeverity = when {
        containsAny(lower, "critical", "emergency", "immediate", "collapse", "sparking", "fire", "smoke", "live wire", "gas leak", "flooding", "electrocute", "severe") ->
            TicketSeverity.CRITICAL
        containsAny(lower, "urgent", "high", "major", "hazard", "unsafe", "leak", "crack", "broken", "blocked exit", "exposed", "missing railing") ->
            TicketSeverity.HIGH
        containsAny(lower, "minor", "cosmetic", "low", "scratch", "paint", "scuff", "dust", "smudge") ->
            TicketSeverity.LOW
        else -> TicketSeverity.MEDIUM
    }

    private fun extractLocationHint(transcript: String): String {
        val patterns = listOf(
            Regex("""\b((?:basement|level|floor|zone|sector|shaft|tunnel|block|wing|bay|corridor|stairwell|roof|terrace)\s+[A-Za-z0-9-]+(?:\s+(?:near|at|by)?\s*(?:pillar|column|door|room|gate|panel|shaft|bay)\s*[A-Za-z0-9-]+)?)""", RegexOption.IGNORE_CASE),
            Regex("""\b((?:pillar|column|room|door|panel|gate|bay|unit|valve)\s+[A-Za-z0-9-]+(?:\s+in\s+(?:basement|level|floor|zone|block)\s+[A-Za-z0-9-]+)?)""", RegexOption.IGNORE_CASE),
            Regex("""\bnear\s+([^,.;]{3,42})""", RegexOption.IGNORE_CASE),
            Regex("""\bin\s+((?:basement|level|floor|zone|room|hall|tunnel|corridor|lobby)\s*[^,.;]{0,28})""", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(transcript)
            val candidate = match?.groupValues?.getOrNull(1)?.trim()
                ?.trimEnd('.', ',', ';', ' ')
                ?.takeIf { it.length in 3..60 }
            if (candidate != null) {
                return candidate.replaceFirstChar { it.uppercase() }
            }
        }
        return "Unspecified"
    }

    private fun buildConciseTitle(category: TicketCategory, transcript: String): String {
        val stopWords = setOf(
            "the", "a", "an", "is", "are", "was", "were", "please", "need", "needed",
            "we", "i", "there", "here", "very", "really", "just", "looks", "like"
        )
        val cleanedWords = transcript
            .split(Regex("""[\s,.;:!?]+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() && it.lowercase() !in stopWords }
            .take(6)

        if (cleanedWords.isEmpty()) {
            return "${category.displayLabel} defect reported"
        }
        return cleanedWords.joinToString(" ").replaceFirstChar { it.uppercase() }
    }

    private fun suggestAction(category: TicketCategory, severity: TicketSeverity): String {
        val urgencyPrefix = if (severity == TicketSeverity.CRITICAL) "Isolate area immediately and " else ""
        val core = when (category) {
            TicketCategory.ELECTRICAL -> "dispatch licensed electrician to inspect and isolate circuit."
            TicketCategory.PLUMBING -> "shut nearest isolation valve and dispatch plumbing crew."
            TicketCategory.STRUCTURAL -> "schedule structural engineer inspection before reopening zone."
            TicketCategory.SAFETY -> "cordon hazard area and restore safety barrier or signage."
            TicketCategory.HVAC -> "inspect ductwork/unit and restore safe airflow."
            TicketCategory.GENERAL -> "assign site maintenance crew to inspect and remediate."
        }
        return (urgencyPrefix + core).replaceFirstChar { it.uppercase() }
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it) }
}
