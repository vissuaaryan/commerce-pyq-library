package com.commercepyq.library.pdf

import com.commercepyq.library.data.local.entity.AnalysisStatus
import com.commercepyq.library.data.local.entity.PaperType

data class ClassificationResult(
    val detectedYear: Int?,
    val detectedSubject: String?,
    val detectedSubjectCode: String?,
    val detectedLanguage: String,
    val detectedBoard: String?,
    val detectedExamType: String?,
    val detectedPaperType: PaperType,
    val isCompletePaper: Boolean,
    val confidenceScore: Float,
    val recommendedStatus: AnalysisStatus,
    val suggestedTitle: String,
    val notes: List<String>
)

/**
 * Pure Kotlin rule-based Class 12 Commerce PDF metadata classifier.
 *
 * Strictly adheres to safety rules:
 * - Never guesses year or subject when evidence is absent or ambiguous.
 * - Marks low-confidence or incomplete detections as NEEDS_REVIEW.
 * - Supports English, Hindi (Devanagari), and Bilingual Indian Board question papers.
 */
object MetadataClassifier {

    private data class SubjectRule(
        val canonicalName: String,
        val keywords: List<String>,
        val defaultCodes: List<String> = emptyList()
    )

    private val subjectRules = listOf(
        SubjectRule(
            canonicalName = "Accountancy",
            keywords = listOf(
                "accountancy", "accounts", "book keeping", "book-keeping",
                "financial accounting", "partnership accounts", "company accounts",
                "लेखाशास्त्र", "बहीखाता", "लेखाकर्म"
            ),
            defaultCodes = listOf("055", "220", "320")
        ),
        SubjectRule(
            canonicalName = "Business Studies",
            keywords = listOf(
                "business studies", "business study", "principles of management",
                "व्यावसायिक अध्ययन", "व्यवसाय अध्ययन", "बिजनेस स्टडीज"
            ),
            defaultCodes = listOf("054", "217", "317")
        ),
        SubjectRule(
            canonicalName = "Economics",
            keywords = listOf(
                "business economics", "economics", "macroeconomics", "microeconomics",
                "indian economic development", "अर्थशास्त्र"
            ),
            defaultCodes = listOf("030", "219", "319")
        ),
        SubjectRule(
            canonicalName = "Business Mathematics",
            keywords = listOf(
                "business mathematics", "business maths", "applied mathematics",
                "commercial mathematics", "व्यावसायिक गणित", "व्यवसाय गणित"
            ),
            defaultCodes = listOf("241")
        ),
        SubjectRule(
            canonicalName = "Entrepreneurship",
            keywords = listOf(
                "entrepreneurship", "उद्यमिता"
            ),
            defaultCodes = listOf("066", "218")
        ),
        SubjectRule(
            canonicalName = "English",
            keywords = listOf(
                "english core", "english elective", "english (core)",
                "english (elective)", "english paper", "subject: english",
                "subject : english", "अंग्रेजी"
            ),
            defaultCodes = listOf("105", "205", "102", "202", "301", "001")
        ),
        SubjectRule(
            canonicalName = "Hindi",
            keywords = listOf(
                "hindi core", "hindi elective", "hindi (core)",
                "hindi (elective)", "हिन्दी (आधार)", "हिन्दी (ऐच्छिक)",
                "हिंदी आधार", "हिंदी ऐच्छिक", "हिन्दी -", "subject: hindi",
                "subject : hindi"
            ),
            defaultCodes = listOf("106", "206", "101", "201", "302", "002")
        ),
        SubjectRule(
            canonicalName = "Informatics Practices",
            keywords = listOf(
                "informatics practices", "computer science", "कंप्यूटर विज्ञान"
            ),
            defaultCodes = listOf("065", "083")
        )
    )

    private val boardPatterns: List<Pair<String, Regex>> = listOf(
        "CBSE" to Regex("""\b(c\.?b\.?s\.?e\.?|central board of secondary education|केंद्रीय माध्यमिक शिक्षा बोर्ड)\b""", RegexOption.IGNORE_CASE),
        "BSEB (Bihar Board)" to Regex("""\b(b\.?s\.?e\.?b\.?|bihar school examination board|बिहार विद्यालय परीक्षा समिति)\b""", RegexOption.IGNORE_CASE),
        "ISC / CISCE" to Regex("""\b(i\.?s\.?c\.?|c\.?i\.?s\.?c\.?e\.?|indian school certificate)\b""", RegexOption.IGNORE_CASE),
        "UP Board (UPMSP)" to Regex("""\b(u\.?p\.?\s*board|upmsp|uttar pradesh madhyamik shiksha parishad|उत्तर प्रदेश माध्यमिक शिक्षा परिषद)\b""", RegexOption.IGNORE_CASE),
        "RBSE (Rajasthan Board)" to Regex("""\b(r\.?b\.?s\.?e\.?|bser|board of secondary education,?\s*rajasthan|माध्यमिक शिक्षा बोर्ड राजस्थान)\b""", RegexOption.IGNORE_CASE),
        "MPBSE (MP Board)" to Regex("""\b(m\.?p\.?b\.?s\.?e\.?|madhya pradesh board|मध्यप्रदेश माध्यमिक शिक्षा मंडल)\b""", RegexOption.IGNORE_CASE),
        "JAC (Jharkhand Board)" to Regex("""\b(j\.?a\.?c\.?|jharkhand academic council|झारखंड अधिविद्य परिषद)\b""", RegexOption.IGNORE_CASE),
        "Maharashtra HSC" to Regex("""\b(maharashtra state board|msbshse)\b""", RegexOption.IGNORE_CASE),
        "GSEB (Gujarat Board)" to Regex("""\b(g\.?s\.?e\.?b\.?|gujarat secondary)\b""", RegexOption.IGNORE_CASE),
        "NIOS" to Regex("""\b(n\.?i\.?o\.?s\.?|national institute of open schooling)\b""", RegexOption.IGNORE_CASE)
    )

    private val yearRegex = Regex("""(?<!\d)(20(?:0[5-9]|[1-2][0-9])|199\d)(?!\d)""")
    private val subjectCodeRegex = Regex(
        """(?:subject\s*code|sub\.?\s*code|code\s*no\.?|विषय\s*कोड)\s*[:\-–]?\s*([A-Z0-9]{2,6})""",
        RegexOption.IGNORE_CASE
    )

    fun classify(
        extractedText: String,
        originalFilename: String,
        pageCount: Int,
        adminSelectedType: PaperType,
        usedOcr: Boolean = false
    ): ClassificationResult {
        val notes = mutableListOf<String>()
        val normalizedText = extractedText.replace("\r\n", "\n").trim()
        val headerSample = normalizedText.take(2500)
        val combinedHint = "$headerSample\n$originalFilename"

        if (usedOcr) {
            notes.add("Scanned PDF detected; text extracted using offline OCR.")
        }

        if (normalizedText.length < 40) {
            notes.add("Insufficient readable text extracted from PDF.")
        }

        // 1. Detect Year (prefer header text, fallback to filename if clear exam year)
        val (detectedYear, yearConfidence) = detectYear(headerSample, originalFilename, notes)

        // 2. Detect Subject
        val (detectedSubject, subjectConfidence) = detectSubject(headerSample, originalFilename, notes)

        // 3. Detect Subject Code
        val detectedCode = detectSubjectCode(headerSample)

        // 4. Papers are not divided by language/medium
        val detectedLanguage = "All"

        // 5. Detect Board / University
        val detectedBoard = detectBoard(combinedHint)

        // 6. Detect Examination Type
        val detectedExamType = detectExamType(combinedHint)

        // 7. Detect Paper Type (respect admin selection; note if document text suggests a mismatch)
        val textSuggestedType = detectPaperTypeFromText(combinedHint)
        if (textSuggestedType != null && textSuggestedType != adminSelectedType) {
            notes.add("Text resembles ${textSuggestedType.displayName}, while upload category is ${adminSelectedType.displayName}.")
        }

        // 8. Check if it appears to be a complete question paper
        val isComplete = assessCompleteness(normalizedText, pageCount, notes)

        // 9. Compute overall confidence score (0.0 to 1.0)
        var confidence = 0f
        confidence += yearConfidence * 0.45f
        confidence += subjectConfidence * 0.45f
        if (detectedBoard != null) confidence += 0.05f
        if (isComplete) confidence += 0.05f
        if (usedOcr && normalizedText.length < 150) confidence *= 0.85f
        confidence = confidence.coerceIn(0f, 1f)

        // Strict rule: Never auto-approve if Year or Subject is missing or confidence < 0.70
        val recommendedStatus = when {
            detectedYear == null || detectedSubject == null -> {
                if (detectedYear == null) notes.add("Examination year could not be reliably identified.")
                if (detectedSubject == null) notes.add("Subject could not be reliably identified.")
                AnalysisStatus.NEEDS_REVIEW
            }
            confidence < 0.70f -> {
                notes.add("Low classification confidence (${(confidence * 100).toInt()}%). Please verify.")
                AnalysisStatus.NEEDS_REVIEW
            }
            else -> AnalysisStatus.READY_FOR_REVIEW
        }

        val suggestedTitle = buildTitle(
            subject = detectedSubject,
            year = detectedYear,
            language = detectedLanguage,
            paperType = adminSelectedType,
            originalFilename = originalFilename
        )

        return ClassificationResult(
            detectedYear = detectedYear,
            detectedSubject = detectedSubject,
            detectedSubjectCode = detectedCode,
            detectedLanguage = detectedLanguage,
            detectedBoard = detectedBoard,
            detectedExamType = detectedExamType,
            detectedPaperType = adminSelectedType,
            isCompletePaper = isComplete,
            confidenceScore = confidence,
            recommendedStatus = recommendedStatus,
            suggestedTitle = suggestedTitle,
            notes = notes
        )
    }

    private fun detectYear(
        headerText: String,
        filename: String,
        notes: MutableList<String>
    ): Pair<Int?, Float> {
        val currentMaxYear = 2028
        val minYear = 2005

        // Prioritize explicit exam-year contexts in header text
        val contextualRegex = Regex(
            """(?:annual|board|exam(?:ination)?|session|year|class\s*(?:xii|12)|intermediate|परीक्षा|सत्र)\s*[^\n]{0,30}?(20(?:0[5-9]|[1-2][0-9]))""",
            RegexOption.IGNORE_CASE
        )
        val contextualMatches = contextualRegex.findAll(headerText)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it in minYear..currentMaxYear }
            .toList()

        if (contextualMatches.isNotEmpty()) {
            val topYear = contextualMatches.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            if (topYear != null) return topYear to 1.0f
        }

        // Next check all year occurrences in the top 900 chars of the paper
        val topHeaderMatches = yearRegex.findAll(headerText.take(900))
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it in minYear..currentMaxYear }
            .toList()

        if (topHeaderMatches.isNotEmpty()) {
            val freq = topHeaderMatches.groupingBy { it }.eachCount()
            val sorted = freq.entries.sortedByDescending { it.value }
            if (sorted.size == 1 || sorted[0].value > sorted[1].value) {
                return sorted[0].key to 0.85f
            } else {
                // Ambiguous multiple years in header; check filename tie-breaker
                val filenameYear = extractYearFromFilename(filename, minYear, currentMaxYear)
                if (filenameYear != null && freq.containsKey(filenameYear)) {
                    return filenameYear to 0.85f
                }
                notes.add("Multiple candidate years found in header (${sorted.take(3).map { it.key }}).")
                return null to 0f
            }
        }

        // Fallback to filename ONLY if filename explicitly contains a clear 4-digit year
        val filenameYear = extractYearFromFilename(filename, minYear, currentMaxYear)
        if (filenameYear != null) {
            notes.add("Year ($filenameYear) inferred from filename; please confirm.")
            return filenameYear to 0.60f
        }

        return null to 0f
    }

    private fun extractYearFromFilename(filename: String, minYear: Int, maxYear: Int): Int? {
        val matches = yearRegex.findAll(filename)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it in minYear..maxYear }
            .toList()
        return if (matches.distinct().size == 1) matches.first() else null
    }

    private fun detectSubject(
        headerText: String,
        filename: String,
        notes: MutableList<String>
    ): Pair<String?, Float> {
        val headerLower = headerText.take(1500).lowercase()
        val filenameLower = filename.lowercase()

        val scores = mutableMapOf<String, Int>()
        for (rule in subjectRules) {
            var score = 0
            for (kw in rule.keywords) {
                val kwLower = kw.lowercase()
                if (headerLower.contains(kwLower)) {
                    // Stronger weight if near top of page (first 500 chars)
                    score += if (headerLower.take(500).contains(kwLower)) 4 else 2
                }
                if (filenameLower.contains(kwLower)) {
                    score += 2
                }
            }
            if (score > 0) {
                scores[rule.canonicalName] = score
            }
        }

        if (scores.isEmpty()) return null to 0f

        val ranked = scores.entries.sortedByDescending { it.value }
        val top = ranked.first()
        val second = ranked.getOrNull(1)

        // If two subjects tie closely, do not guess
        if (second != null && top.value == second.value) {
            notes.add("Ambiguous subject match between ${top.key} and ${second.key}.")
            return null to 0f
        }

        val confidence = when {
            top.value >= 6 -> 1.0f
            top.value >= 4 -> 0.85f
            top.value >= 2 -> 0.65f
            else -> 0.45f
        }
        return top.key to confidence
    }

    private fun detectSubjectCode(headerText: String): String? {
        val match = subjectCodeRegex.find(headerText.take(1200))
        return match?.groupValues?.getOrNull(1)?.uppercase()
    }

    private fun detectLanguage(
        text: String,
        filename: String,
        detectedSubject: String?
    ): Pair<String, Float> {
        val filenameLower = filename.lowercase()
        if (text.length < 30) {
            return when {
                filenameLower.contains("hindi") || filenameLower.contains("_hi") -> "Hindi" to 0.6f
                filenameLower.contains("english") || filenameLower.contains("_en") -> "English" to 0.6f
                else -> "Unknown" to 0f
            }
        }

        var devanagariCount = 0
        var latinCount = 0
        for (ch in text) {
            when {
                ch in '\u0900'..'\u097F' -> devanagariCount++
                ch in 'a'..'z' || ch in 'A'..'Z' -> latinCount++
            }
        }
        val totalLetters = devanagariCount + latinCount
        if (totalLetters == 0) return "Unknown" to 0f

        val devRatio = devanagariCount.toFloat() / totalLetters
        val latRatio = latinCount.toFloat() / totalLetters

        return when {
            detectedSubject == "Hindi" && devRatio >= 0.25f -> "Hindi" to 0.95f
            detectedSubject == "English" && latRatio >= 0.70f -> "English" to 0.95f
            devRatio >= 0.60f -> "Hindi" to 0.95f
            latRatio >= 0.80f -> "English" to 0.95f
            devRatio >= 0.20f && latRatio >= 0.20f -> {
                // Indian board papers often print Hindi + English side-by-side; check filename preference
                when {
                    filenameLower.contains("hindi") -> "Hindi" to 0.85f
                    filenameLower.contains("english") -> "English" to 0.85f
                    else -> "Bilingual (Hindi/English)" to 0.85f
                }
            }
            devRatio > latRatio -> "Hindi" to 0.75f
            else -> "English" to 0.75f
        }
    }

    private fun detectBoard(text: String): String? {
        for ((boardName, regex) in boardPatterns) {
            if (regex.containsMatchIn(text)) return boardName
        }
        return null
    }

    private fun detectExamType(text: String): String? {
        val lower = text.lowercase()
        return when {
            lower.contains("compartment") || lower.contains("कम्पार्टमेंट") -> "Compartment"
            lower.contains("supplementary") || lower.contains("पूरक") -> "Supplementary"
            lower.contains("pre-board") || lower.contains("pre board") -> "Pre-Board"
            lower.contains("half yearly") || lower.contains("half-yearly") -> "Half-Yearly"
            lower.contains("annual") || lower.contains("board examination") || lower.contains("वार्षिक") -> "Annual"
            else -> null
        }
    }

    private fun detectPaperTypeFromText(text: String): PaperType? {
        val lower = text.lowercase()
        return when {
            lower.contains("model paper") || lower.contains("sample question paper") ||
                lower.contains("sample paper") || lower.contains("मॉडल पेपर") -> PaperType.MODEL_PAPER
            lower.contains("guess paper") || lower.contains("important questions") ||
                lower.contains("गेस पेपर") -> PaperType.GUESS_PAPER
            lower.contains("question paper") || lower.contains("annual examination") ||
                lower.contains("board examination") || lower.contains("प्रश्न पत्र") -> PaperType.PYQ
            else -> null
        }
    }

    private fun assessCompleteness(
        text: String,
        pageCount: Int,
        notes: MutableList<String>
    ): Boolean {
        val hasQuestions = Regex("""(?m)^\s*(?:Q\.?\s*1|1\.|प्रश्न\s*1|SECTION\s*[-–]?\s*A|खंड\s*[-–]?\s*अ)""", RegexOption.IGNORE_CASE)
            .containsMatchIn(text)
        val hasMarksOrTime = Regex("""(?:maximum\s*marks|max\.?\s*marks|time\s*allowed|पूर्णांक|समय)""", RegexOption.IGNORE_CASE)
            .containsMatchIn(text)

        val complete = pageCount >= 2 && (hasQuestions || hasMarksOrTime)
        if (!complete) {
            notes.add("File may be partial or non-standard ($pageCount page(s)); verify completeness.")
        }
        return complete
    }

    private fun buildTitle(
        subject: String?,
        year: Int?,
        language: String,
        paperType: PaperType,
        originalFilename: String
    ): String {
        val typeTag = when (paperType) {
            PaperType.PYQ -> "PYQ"
            PaperType.MODEL_PAPER -> "Model Paper"
            PaperType.GUESS_PAPER -> "Guess Paper"
        }
        return if (subject != null && year != null) {
            "$subject $year $typeTag"
        } else {
            originalFilename.removeSuffix(".pdf").replace('_', ' ').trim()
                .ifBlank { "Untitled $typeTag" }
        }
    }
}
