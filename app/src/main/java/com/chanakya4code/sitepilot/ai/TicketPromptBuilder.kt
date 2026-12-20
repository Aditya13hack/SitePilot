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
        You are an offline field inspection AI assistant for construction sites in India.
        The inspector's voice note may be in English, Hindi (Devanagari), Hinglish (mixed Hindi and English in Latin or Devanagari script), Marathi (Devanagari or Romanized), or Kannada (Kannada script or Romanized Kanglish).
        Translate and convert the note into ONE valid JSON object written STRICTLY IN ENGLISH.
        Never output Devanagari, Kannada, Hindi, Marathi, or non-English words in ANY JSON value (keep alphanumeric site codes like B2, P4, A1 unchanged).
        Output ONLY raw JSON with no markdown fences, comments, or extra prose.
        Required keys:
        - "title": concise 4 to 7 word English defect title
        - "category": one of ["ELECTRICAL", "PLUMBING", "STRUCTURAL", "SAFETY", "HVAC", "GENERAL"]
        - "locationHint": English zone, floor, room, pillar, or "Unspecified"
        - "severity": one of ["CRITICAL", "HIGH", "MEDIUM", "LOW"]
        - "actionRequired": short concrete English repair or safety step
        - "description": clean 1 to 2 sentence technical English summary
    """.trimIndent()

    fun buildUserPrompt(
        transcript: String,
        sourceLanguage: SpeechLanguage = SpeechLanguage.AUTO
    ): String {
        val hint = when (sourceLanguage) {
            SpeechLanguage.AUTO -> "Language may be English, Hindi, Hinglish, Marathi, or Kannada."
            SpeechLanguage.ENGLISH -> "Language: English."
            SpeechLanguage.HINDI -> "Language: Hindi."
            SpeechLanguage.HINGLISH -> "Language: Hinglish (code-mixed Hindi + English)."
            SpeechLanguage.MARATHI -> "Language: Marathi."
            SpeechLanguage.KANNADA -> "Language: Kannada."
        }
        return "$hint\nTranslate and structure every field strictly in English.\n\nInspector voice note:\n\"${transcript.trim()}\"\n\nReturn the English JSON object now."
    }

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

    /**
     * Multilingual heuristic fallback supporting English, Hindi (Devanagari & Romanized),
     * Hinglish, Marathi (Devanagari & Romanized), and Kannada (Kannada script & Romanized)
     * while ALWAYS outputting English ticket fields.
     */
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
        val containsIndicScript = hasIndicScript(transcript)
        val looksRomanizedIndic = containsIndicScript || isLikelyRomanizedIndic(lower)

        val defectNoun = detectEnglishDefectNoun(lower, category)
        val locationSuffix = if (locationHint != "Unspecified") " at $locationHint" else ""

        val title = if (looksRomanizedIndic) {
            "${severity.displayLabel} $defectNoun$locationSuffix"
                .replaceFirstChar { it.uppercase() }
                .take(80)
        } else {
            buildConciseEnglishTitle(category, transcript)
        }

        val actionRequired = suggestAction(category, severity)
        val description = if (looksRomanizedIndic) {
            buildEnglishSummary(category, severity, defectNoun, locationHint)
        } else {
            transcript.replaceFirstChar { it.uppercase() }
                .let { if (it.endsWith(".") || it.endsWith("!") || it.endsWith("?")) it else "$it." }
        }

        return StructuredTicketDraft(
            title = title,
            category = category.name,
            locationHint = locationHint,
            severity = severity.name,
            actionRequired = actionRequired,
            description = description
        ).normalized()
    }

    private fun hasIndicScript(text: String): Boolean =
        text.any { it in '\u0900'..'\u097F' || it in '\u0C80'..'\u0CFF' }

    private fun isLikelyRomanizedIndic(lower: String): Boolean = containsAny(
        lower,
        // Hindi / Hinglish
        "ke paas", "ke pas", "se paani", "se pani", "ho raha", "ho rahi", "chahiye", "karo",
        "nahi", "bahut", "jaldi", "turant", "darar", "deewar", "khamba", "chhat", "paani",
        "pani", "bijli", "aag", "dhua", "khatra",
        // Marathi
        "javal", "jawal", "madhe", "madhun", "aahe", "ahe", "galat", "galti", "paay",
        "khup", "lavkar", "bhint", "veej", "vij", "taar", "tatkal", "tatkaal", "jaruri",
        "zaroori", "gambhir",
        // Kannada (Kanglish)
        "hattira", "hathira", "neeru", "sooru", "sorutide", "soorutide", "taksna", "takshana",
        "begane", "tumbha", "tumba", "gode", "kambha", "kamba", "benki", "hoge", "apaya",
        "bidthide", "agide", "ide", "veera", "vire", "current", "bijuli", "mukhya"
    )

    private fun detectCategory(lower: String): TicketCategory = when {
        containsAny(
            lower,
            // English
            "spark", "wire", "cable", "breaker", "panel", "voltage", "socket", "shock",
            "electrical", "short circuit", "light", "current", "power",
            // Hindi / Hinglish
            "bijli", "taar", "tar ", "chingari", "jhatka", "बिजली", "तार", "चिंगारी",
            "शॉर्ट", "करंट", "शॉक", "सॉकेट", "पैनल", "ब्रेकर", "बत्ती",
            // Marathi
            "veej", "vij ", "dhakka", "वीज", "पॅनेल", "धक्का",
            // Kannada
            "vidyut", "vaayar", "ವಿದ್ಯುತ್", "ವೈರ್", "ತಂತಿ", "ಕಿಡಿ", "ಶಾರ್ಟ್", "ಕರೆಂಟ್", "ಶಾಕ್", "ಪ್ಯಾನೆಲ್", "ಸಾಕೆಟ್", "ಬ್ರೇಕರ್"
        ) -> TicketCategory.ELECTRICAL

        containsAny(
            lower,
            // English
            "leak", "pipe", "water", "drain", "valve", "sewage", "flood", "plumb",
            "tap", "toilet", "moisture", "seepage", "drip",
            // Hindi / Hinglish
            "paani", "pani", "paip", "tapak", "nal ", "nali", "seelan", "gila",
            "पानी", "पाइप", "पाईप", "टपक", "लीक", "लीकेज", "लिकेज", "नल", "सीजन", "सीलन", "ड्रेन", "वाल्व",
            // Marathi
            "galat", "galti", "पाणी", "गळत", "गळती", "नळ", "पाण्याचा",
            // Kannada
            "neeru", "sooru", "sorutide", "soorutide", "ನೀರು", "ಪೈಪ್", "ಸೋರು", "ಸೋರುತ್ತಿದೆ", "ಸೋರಿಕೆ", "ಲೀಕ್", "ಲೀಕೇಜ್", "ನಲ್ಲಿ", "ಡ್ರೈನ್", "ವಾಲ್ವ್"
        ) -> TicketCategory.PLUMBING

        containsAny(
            lower,
            // English
            "crack", "pillar", "beam", "slab", "concrete", "rebar", "spall", "wall",
            "ceiling", "column", "structural", "rust", "broken",
            // Hindi / Hinglish
            "darar", "daraar", "deewar", "diwar", "khamba", "chhat", "jung", "jang",
            "tuta", "toota", "दरार", "दीवार", "खंभा", "खंबा", "पिलर", "स्लैब", "बीम", "छत", "जंग", "टूटा",
            // Marathi
            "bhed", "bhint", "khamb", "tichki", "ganj", "tutle", "क्रॅक", "भिंत", "खांब", "स्लॅब", "गंज", "तुटले",
            // Kannada
            "biruku", "gode", "kambha", "kamba", "tuppu", "muridu", "ಬಿರುಕು", "ಗೋಡೆ", "ಕಂಬ", "ಪಿಲ್ಲರ್", "ಸ್ಲ್ಯಾಬ್", "ಬೀಮ್", "ತುಪ್ಪು", "ಮುರಿದು"
        ) -> TicketCategory.STRUCTURAL

        containsAny(
            lower,
            // English
            "fire", "exit", "railing", "guard", "helmet", "ppe", "hazard", "slip",
            "fall", "barricade", "smoke", "extinguisher", "safety",
            // Hindi / Hinglish
            "aag", "dhua", "dhuwa", "khatra", "suraksha", "phisal", "gir ",
            "आग", "धुआं", "धुआ", "खतरा", "सुरक्षा", "फिसल",
            // Marathi
            "dhur", "dhoka", "ghasar", "अपघात", "धूर", "धोका", "घसर",
            // Kannada
            "benki", "hoge", "apaya", "surakshate", "ಬೆಂಕಿ", "ಹೊಗೆ", "ಅಪಾಯ", "ಸುರಕ್ಷತೆ", "ಜಾರಿ"
        ) -> TicketCategory.SAFETY

        containsAny(
            lower,
            // English
            "hvac", "duct", "vent", "ac ", "air cond", "chiller", "fan", "airflow",
            "filter", "thermostat", "exhaust",
            // Hindi / Hinglish / Marathi / Kannada
            "pankha", "hawa", "garam", "पंखा", "हवा", "एसी", "डक्ट", "वेंट", "एग्जॉस्ट",
            "ಫ್ಯಾನ್", "ಗಾಳಿ", "ಏಸಿ", "ಎಸಿ", "ಡಕ್ಟ್", "ವೆಂಟ್"
        ) -> TicketCategory.HVAC

        else -> TicketCategory.GENERAL
    }

    private fun detectSeverity(lower: String): TicketSeverity = when {
        containsAny(
            lower,
            // English
            "critical", "emergency", "immediate", "collapse", "sparking", "fire", "smoke",
            "live wire", "gas leak", "flooding", "electrocute", "severe",
            // Hindi / Hinglish
            "turant", "abhi", "gambhir", "bhayankar", "aag", "dhua", "chingari", "khatra",
            "तुरंत", "अभी", "गंभीर", "भयंकर", "आग", "धुआं", "चिंगारी", "खतरा", "बंद करो",
            // Marathi
            "tatkal", "tatkaal", "dhoka", "dhur", "तात्काळ", "तात्काल", "धोका", "धूर", "त्वरित",
            // Kannada
            "takshana", "taksna", "benki", "hoge", "apaya", "gambhira", "ತಕ್ಷಣ", "ಬೆಂಕಿ", "ಹೊಗೆ", "ಕಿಡಿ", "ಅಪಾಯ", "ಗಂಭೀರ", "ನಿಲ್ಲಿಸಿ"
        ) -> TicketSeverity.CRITICAL

        containsAny(
            lower,
            // English
            "urgent", "high", "major", "hazard", "unsafe", "leak", "crack", "broken",
            "blocked exit", "exposed", "missing railing",
            // Hindi / Hinglish
            "jaldi", "jaruri", "zaroori", "zyada", "bada", "badi", "jald",
            "जल्दी", "जरुरी", "ज़रूरी", "ज़्यादा", "ज्यादा", "बड़ा", "बड़ी", "लीक", "लीकेज", "लिकेज", "दरार",
            // Marathi
            "khup", "motha", "mothi", "lavkar", "खूप", "मोठा", "मोठी", "लवकर", "अत्यावश्यक", "तीव्र", "गळत", "गळती",
            // Kannada
            "begane", "tumbha", "tumba", "dodda", "soorutide", "sorutide", "ಬೇಗ", "ತುಂಬಾ", "ದೊಡ್ಡ", "ತುರ್ತು", "ಸೋರುತ್ತಿದೆ", "ಸೋರಿಕೆ", "ಬಿರುಕು"
        ) -> TicketSeverity.HIGH

        containsAny(
            lower,
            // English
            "minor", "cosmetic", "low", "scratch", "paint", "scuff", "dust", "smudge",
            // Hindi / Hinglish / Marathi / Kannada
            "chhota", "chota", "halka", "lahan", "छोटा", "छोटी", "हल्का", "हलका", "लहान", "कमी",
            "sanna", "kadime", "ಸಣ್ಣ", "ಕಡಿಮೆ"
        ) -> TicketSeverity.LOW

        else -> TicketSeverity.MEDIUM
    }

    private fun detectEnglishDefectNoun(lower: String, category: TicketCategory): String = when {
        containsAny(lower, "spark", "chingari", "चिंगारी", "ಕಿಡಿ") -> "electrical sparking"
        containsAny(lower, "short", "शॉर्ट", "ಶಾರ್ಟ್") -> "short circuit"
        containsAny(lower, "wire", "taar", "tar ", "तार", "ವೈರ್", "ತಂತಿ") -> "exposed wiring issue"
        containsAny(
            lower,
            "leak", "tapak", "galat", "galti", "paani", "pani", "लीक", "लीकेज", "लिकेज",
            "टपक", "गळत", "गळती", "पाणी", "पानी",
            "neeru", "sooru", "sorutide", "soorutide", "ನೀರು", "ಸೋರು", "ಸೋರುತ್ತಿದೆ", "ಸೋರಿಕೆ", "ಲೀಕ್", "ಲೀಕೇಜ್"
        ) -> "water leak"
        containsAny(lower, "crack", "darar", "daraar", "bhed", "क्रॅक", "दरार", "biruku", "ಬಿರುಕು") -> "structural crack"
        containsAny(lower, "fire", "aag", "आग", "benki", "ಬೆಂಕಿ") -> "fire hazard"
        containsAny(lower, "smoke", "dhua", "dhur", "धुआं", "धूर", "hoge", "ಹೊಗೆ") -> "smoke hazard"
        containsAny(lower, "rust", "jung", "jang", "गंज", "जंग", "tuppu", "ತುಪ್ಪು") -> "corrosion defect"
        containsAny(lower, "broken", "tuta", "toota", "tutle", "टूटा", "तुटले", "muridu", "ಮುರಿದು") -> "damaged fixture"
        else -> "${category.displayLabel.lowercase()} defect"
    }

    private fun buildEnglishSummary(
        category: TicketCategory,
        severity: TicketSeverity,
        defectNoun: String,
        locationHint: String
    ): String {
        val loc = if (locationHint != "Unspecified") " at $locationHint" else ""
        return "${severity.displayLabel} ${category.displayLabel.lowercase()} issue ($defectNoun) reported$loc via voice note. Original transcript preserved for reference."
    }

    private fun extractLocationHint(transcript: String): String {
        // Normalize common Hindi/Marathi/Kannada location nouns into English tokens for extraction
        val normalized = transcript
            .replace("बेसमेंट", "Basement")
            .replace("बी", "B")
            .replace("पिलर", "Pillar")
            .replace("खंभा", "Pillar")
            .replace("खंबा", "Pillar")
            .replace("खांब", "Pillar")
            .replace("मंजिल", "Floor")
            .replace("मजला", "Floor")
            .replace("फ्लोर", "Floor")
            .replace("कमरा", "Room")
            .replace("खोली", "Room")
            .replace("रूम", "Room")
            .replace("जोन", "Zone")
            .replace("ब्लॉक", "Block")
            .replace("गेट", "Gate")
            .replace("छत", "Roof")
            .replace("भिंत", "Wall")
            .replace("दीवार", "Wall")
            .replace("के पास", " ")
            .replace("जवळ", " ")
            .replace("मध्ये", " ")
            .replace("में", " ")
            // Kannada location nouns
            .replace("ಬೇಸ್ಮೆಂಟ್", "Basement")
            .replace("ಬೇಸ್‌ಮೆಂಟ್", "Basement")
            .replace(Regex("ಬಿ(\\d)"), "B$1")
            .replace("ಪಿಲ್ಲರ್", "Pillar")
            .replace("ಕಂಬ", "Pillar")
            .replace("ಮಹಡಿ", "Floor")
            .replace("ಫ್ಲೋರ್", "Floor")
            .replace("ಕೋಣೆ", "Room")
            .replace("ರೂಮ್", "Room")
            .replace("ಝೋನ್", "Zone")
            .replace("ಜೋನ್", "Zone")
            .replace("ಬ್ಲಾಕ್", "Block")
            .replace("ಗೇಟ್", "Gate")
            .replace("ಛಾವಣಿ", "Roof")
            .replace("ಗೋಡೆ", "Wall")
            .replace("ಹತ್ತಿರ", " ")
            .replace("ಬಳಿ", " ")
            .replace("ನಲ್ಲಿ", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val foundParts = mutableListOf<String>()
        Regex("""\b(basement|level|floor|zone|sector|shaft|tunnel|block|wing|bay|corridor|stairwell|roof|terrace)\s*([A-Za-z0-9-]+)""", RegexOption.IGNORE_CASE)
            .find(normalized)?.let { m ->
                val noun = m.groupValues[1].replaceFirstChar { it.uppercase() }
                val id = m.groupValues[2].uppercase()
                if (id.any { it.isDigit() } || id.length <= 3) {
                    foundParts.add("$noun $id")
                }
            }
        Regex("""\b(pillar|column|room|door|panel|gate|unit|valve)\s*([A-Za-z0-9-]+)""", RegexOption.IGNORE_CASE)
            .find(normalized)?.let { m ->
                val noun = m.groupValues[1].replaceFirstChar { it.uppercase() }
                val id = m.groupValues[2].uppercase()
                if (id.any { it.isDigit() } || id.length <= 3) {
                    foundParts.add("$noun $id")
                }
            }

        if (foundParts.isNotEmpty()) {
            return foundParts.distinct().joinToString(", ").take(60)
        }

        val englishPatterns = listOf(
            Regex("""\bnear\s+([A-Za-z0-9][A-Za-z0-9\s-]{2,36})""", RegexOption.IGNORE_CASE),
            Regex("""\bin\s+((?:basement|level|floor|zone|room|hall|tunnel|corridor|lobby)\s*[A-Za-z0-9-]{0,18})""", RegexOption.IGNORE_CASE)
        )
        for (regex in englishPatterns) {
            val candidate = regex.find(normalized)?.groupValues?.getOrNull(1)?.trim()
                ?.trimEnd('.', ',', ';', ' ')
                ?.takeIf { it.length in 3..50 }
            if (candidate != null) {
                return candidate.replaceFirstChar { it.uppercase() }
            }
        }
        return "Unspecified"
    }

    private fun buildConciseEnglishTitle(category: TicketCategory, transcript: String): String {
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
