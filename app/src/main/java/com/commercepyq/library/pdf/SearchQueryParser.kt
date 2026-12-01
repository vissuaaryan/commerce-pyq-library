package com.commercepyq.library.pdf

import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.local.entity.PaperWithSubject

data class ParsedSearchQuery(
    val year: Int? = null,
    val paperType: PaperType? = null,
    val remainingTokens: List<String> = emptyList()
)

/**
 * Parses natural queries such as:
 * - "Accountancy 2025"
 * - "Economics 2023"
 * - "Hindi 2024" (matches Hindi subject papers)
 * - "English 2018" (matches English subject papers)
 * - "All 2022 papers"
 */
object SearchQueryParser {

    private val stopWords = setOf("all", "paper", "papers", "pdf", "pdfs", "class", "12", "xii", "of", "for", "in")
    private val yearRegex = Regex("""^(199\d|20[0-2]\d)$""")

    fun parse(rawQuery: String): ParsedSearchQuery {
        val tokens = rawQuery.trim()
            .lowercase()
            .split(Regex("""[\s,/\-_]+"""))
            .filter { it.isNotBlank() }

        var year: Int? = null
        var paperType: PaperType? = null
        val remaining = mutableListOf<String>()

        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            val next = tokens.getOrNull(i + 1)

            when {
                year == null && yearRegex.matches(token) -> {
                    year = token.toIntOrNull()
                }
                paperType == null && token in setOf("pyq", "pyqs", "previous") -> {
                    paperType = PaperType.PYQ
                }
                paperType == null && token == "model" -> {
                    paperType = PaperType.MODEL_PAPER
                    if (next == "paper" || next == "papers") i++
                }
                paperType == null && token == "guess" -> {
                    paperType = PaperType.GUESS_PAPER
                    if (next == "paper" || next == "papers") i++
                }
                token in stopWords -> {
                    // Ignore filler words like "all", "papers"
                }
                else -> remaining.add(token)
            }
            i++
        }

        return ParsedSearchQuery(
            year = year,
            paperType = paperType,
            remainingTokens = remaining
        )
    }

    fun matches(
        item: PaperWithSubject,
        rawQuery: String,
        filterType: PaperType? = null,
        filterSubjectId: Long? = null,
        filterYear: Int? = null
    ): Boolean {
        val paper = item.paper
        if (!paper.isPublished) return false

        // Explicit chip filters take precedence
        if (filterType != null && paper.paperType != filterType) return false
        if (filterSubjectId != null && paper.subjectId != filterSubjectId) return false
        if (filterYear != null && paper.year != filterYear) return false

        if (rawQuery.isBlank()) return true

        val parsed = parse(rawQuery)
        if (parsed.year != null && paper.year != parsed.year) return false
        if (parsed.paperType != null && paper.paperType != parsed.paperType) return false

        if (parsed.remainingTokens.isEmpty()) return true

        val searchableCorpus = buildString {
            append(paper.title).append(' ')
            append(item.subject?.subjectName.orEmpty()).append(' ')
            append(item.subject?.subjectCode.orEmpty()).append(' ')
            append(paper.boardName.orEmpty()).append(' ')
            append(paper.examType.orEmpty()).append(' ')
            append(paper.originalFilename).append(' ')
            append(paper.year?.toString().orEmpty())
        }.lowercase()

        return parsed.remainingTokens.all { token -> searchableCorpus.contains(token) }
    }
}
