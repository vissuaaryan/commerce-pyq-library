package com.commercepyq.library.pdf

import com.commercepyq.library.data.local.entity.AnalysisStatus
import com.commercepyq.library.data.local.entity.PaperType
import java.io.File

data class PdfAnalysisOutput(
    val classification: ClassificationResult,
    val pageCount: Int,
    val usedOcr: Boolean,
    val isValidPdf: Boolean,
    val errorMessage: String? = null
)

class PdfAnalysisEngine(
    private val textExtractor: PdfTextExtractor,
    private val ocrEngine: OcrEngine
) {
    /**
     * Full automatic pipeline:
     * 1. Extract embedded text via PDFBox-Android.
     * 2. If text is sparse (< 80 non-whitespace chars), treat as scanned PDF and run offline ML Kit OCR.
     * 3. Run rule-based MetadataClassifier without ever guessing uncertain fields.
     */
    suspend fun analyzePdf(
        pdfFile: File,
        originalFilename: String,
        adminSelectedType: PaperType
    ): PdfAnalysisOutput {
        val extracted = textExtractor.extractText(pdfFile)
        if (!extracted.isValidPdf) {
            val failedResult = ClassificationResult(
                detectedYear = null,
                detectedSubject = null,
                detectedSubjectCode = null,
                detectedLanguage = "Unknown",
                detectedBoard = null,
                detectedExamType = null,
                detectedPaperType = adminSelectedType,
                isCompletePaper = false,
                confidenceScore = 0f,
                recommendedStatus = AnalysisStatus.FAILED,
                suggestedTitle = originalFilename.removeSuffix(".pdf"),
                notes = listOf(extracted.errorMessage ?: "Invalid or unreadable PDF file.")
            )
            return PdfAnalysisOutput(
                classification = failedResult,
                pageCount = 0,
                usedOcr = false,
                isValidPdf = false,
                errorMessage = extracted.errorMessage
            )
        }

        val meaningfulChars = extracted.text.count { !it.isWhitespace() }
        var finalText = extracted.text
        var usedOcr = false

        if (meaningfulChars < 80) {
            val ocrText = ocrEngine.extractTextViaOcr(pdfFile, maxPages = 2)
            if (ocrText.isNotBlank()) {
                finalText = "$finalText\n$ocrText".trim()
                usedOcr = true
            }
        }

        val classification = MetadataClassifier.classify(
            extractedText = finalText,
            originalFilename = originalFilename,
            pageCount = extracted.pageCount,
            adminSelectedType = adminSelectedType,
            usedOcr = usedOcr
        )

        return PdfAnalysisOutput(
            classification = classification,
            pageCount = extracted.pageCount,
            usedOcr = usedOcr,
            isValidPdf = true
        )
    }
}
