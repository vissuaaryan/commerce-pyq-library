package com.commercepyq.library

import com.commercepyq.library.data.local.entity.AnalysisStatus
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.pdf.MetadataClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetadataClassifierTest {

    @Test
    fun classifiesAccountancy2021PyqWithoutLanguageSuffix() {
        val sampleText = """
            CENTRAL BOARD OF SECONDARY EDUCATION
            CLASS XII ANNUAL EXAMINATION 2021
            SUBJECT: ACCOUNTANCY
            Subject Code: 055
            Time Allowed: 3 Hours    Maximum Marks: 80
            SECTION A
            Q.1 Distinguish between Fixed Capital Account and Fluctuating Capital Account.
        """.trimIndent()

        val result = MetadataClassifier.classify(
            extractedText = sampleText,
            originalFilename = "paper_01.pdf",
            pageCount = 12,
            adminSelectedType = PaperType.PYQ
        )

        assertEquals(2021, result.detectedYear)
        assertEquals("Accountancy", result.detectedSubject)
        assertEquals("055", result.detectedSubjectCode)
        assertEquals("All", result.detectedLanguage)
        assertEquals("CBSE", result.detectedBoard)
        assertEquals("Annual", result.detectedExamType)
        assertEquals("Accountancy 2021 PYQ", result.suggestedTitle)
        assertTrue(result.isCompletePaper)
        assertEquals(AnalysisStatus.READY_FOR_REVIEW, result.recommendedStatus)
        assertTrue(result.confidenceScore >= 0.85f)
    }

    @Test
    fun classifiesBsebEconomics2023Pyq() {
        val sampleText = """
            बिहार विद्यालय परीक्षा समिति (BSEB)
            इंटरमीडिएट वार्षिक परीक्षा 2023
            विषय: अर्थशास्त्र (ECONOMICS)
            विषय कोड: 219
            समय: 3 घंटे 15 मिनट    पूर्णांक: 100
            खंड - अ
            प्रश्न 1. व्यष्टि अर्थशास्त्र और समष्टि अर्थशास्त्र में अंतर स्पष्ट करें।
            मुद्रा के प्रमुख कार्यों का वर्णन कीजिए।
        """.trimIndent()

        val result = MetadataClassifier.classify(
            extractedText = sampleText,
            originalFilename = "paper_02.pdf",
            pageCount = 10,
            adminSelectedType = PaperType.PYQ
        )

        assertEquals(2023, result.detectedYear)
        assertEquals("Economics", result.detectedSubject)
        assertEquals("219", result.detectedSubjectCode)
        assertEquals("All", result.detectedLanguage)
        assertEquals("BSEB (Bihar Board)", result.detectedBoard)
        assertEquals("Economics 2023 PYQ", result.suggestedTitle)
        assertEquals(AnalysisStatus.READY_FOR_REVIEW, result.recommendedStatus)
    }

    @Test
    fun marksNeedsReviewWhenYearAndSubjectAreMissing() {
        val unclearText = """
            General Instructions: Read all questions carefully before writing your answers.
            Write legibly and draw neat diagrams wherever necessary.
        """.trimIndent()

        val result = MetadataClassifier.classify(
            extractedText = unclearText,
            originalFilename = "scan_009.pdf",
            pageCount = 4,
            adminSelectedType = PaperType.PYQ,
            usedOcr = true
        )

        assertNull(result.detectedYear)
        assertNull(result.detectedSubject)
        assertEquals(AnalysisStatus.NEEDS_REVIEW, result.recommendedStatus)
        assertTrue(result.notes.isNotEmpty())
    }

    @Test
    fun marksNeedsReviewOnInsufficientTextFromCorruptOrBlankScan() {
        val result = MetadataClassifier.classify(
            extractedText = "   ",
            originalFilename = "blank_scan.pdf",
            pageCount = 1,
            adminSelectedType = PaperType.MODEL_PAPER,
            usedOcr = true
        )

        assertNull(result.detectedYear)
        assertNull(result.detectedSubject)
        assertFalse(result.isCompletePaper)
        assertEquals(AnalysisStatus.NEEDS_REVIEW, result.recommendedStatus)
        assertEquals(PaperType.MODEL_PAPER, result.detectedPaperType)
    }
}
