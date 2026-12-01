package com.commercepyq.library.pdf

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ExtractedPdfText(
    val text: String,
    val pageCount: Int,
    val isValidPdf: Boolean,
    val errorMessage: String? = null
)

data class PdfSearchHit(
    val pageIndex: Int, // 0-based
    val snippet: String
)

class PdfTextExtractor {

    /**
     * Extracts text from the first [maxPagesToRead] pages (cover/header + initial questions)
     * plus the last page if multi-page, keeping memory low on budget Android phones.
     */
    suspend fun extractText(pdfFile: File, maxPagesToRead: Int = 3): ExtractedPdfText =
        withContext(Dispatchers.IO) {
            if (!pdfFile.exists() || pdfFile.length() == 0L) {
                return@withContext ExtractedPdfText(
                    text = "",
                    pageCount = 0,
                    isValidPdf = false,
                    errorMessage = "File is missing or empty."
                )
            }
            try {
                PDDocument.load(pdfFile).use { document ->
                    val pageCount = document.numberOfPages
                    if (pageCount <= 0) {
                        return@withContext ExtractedPdfText(
                            text = "",
                            pageCount = 0,
                            isValidPdf = false,
                            errorMessage = "PDF contains zero pages."
                        )
                    }
                    val stripper = PDFTextStripper().apply {
                        sortByPosition = true
                        startPage = 1
                        endPage = minOf(pageCount, maxPagesToRead)
                    }
                    val headText = stripper.getText(document).orEmpty()

                    val combined = if (pageCount > maxPagesToRead) {
                        stripper.startPage = pageCount
                        stripper.endPage = pageCount
                        val tailText = stripper.getText(document).orEmpty()
                        "$headText\n$tailText"
                    } else {
                        headText
                    }

                    ExtractedPdfText(
                        text = combined.trim(),
                        pageCount = pageCount,
                        isValidPdf = true
                    )
                }
            } catch (e: Exception) {
                ExtractedPdfText(
                    text = "",
                    pageCount = 0,
                    isValidPdf = false,
                    errorMessage = e.message ?: "Corrupted or password-protected PDF."
                )
            }
        }

    /**
     * Searches for [query] across all pages of a searchable PDF and returns matching 0-based page indices.
     */
    suspend fun searchInPdf(pdfFile: File, query: String): List<PdfSearchHit> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty() || !pdfFile.exists()) return@withContext emptyList()
            val hits = mutableListOf<PdfSearchHit>()
            try {
                PDDocument.load(pdfFile).use { document ->
                    val stripper = PDFTextStripper().apply { sortByPosition = true }
                    val total = document.numberOfPages
                    for (page in 1..total) {
                        stripper.startPage = page
                        stripper.endPage = page
                        val pageText = stripper.getText(document).orEmpty()
                        val idx = pageText.indexOf(trimmed, ignoreCase = true)
                        if (idx >= 0) {
                            val start = maxOf(0, idx - 40)
                            val end = minOf(pageText.length, idx + trimmed.length + 60)
                            val snippet = pageText.substring(start, end)
                                .replace(Regex("\\s+"), " ")
                                .trim()
                            hits.add(PdfSearchHit(pageIndex = page - 1, snippet = snippet))
                        }
                    }
                }
            } catch (_: Exception) {
                // Non-searchable or locked PDF returns empty list gracefully
            }
            hits
        }
}
