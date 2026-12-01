package com.commercepyq.library

import com.commercepyq.library.data.local.entity.AnalysisStatus
import com.commercepyq.library.data.local.entity.PaperEntity
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.local.entity.PaperWithSubject
import com.commercepyq.library.data.local.entity.SubjectEntity
import com.commercepyq.library.pdf.SearchQueryParser
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryParserTest {

    private fun samplePaper(
        subject: String,
        year: Int,
        code: String = "220",
        type: PaperType = PaperType.PYQ,
        published: Boolean = true
    ): PaperWithSubject {
        val subj = SubjectEntity(id = 1, subjectName = subject, subjectCode = code)
        val paper = PaperEntity(
            id = 1,
            title = "$subject $year",
            year = year,
            subjectId = subj.id,
            language = "All",
            paperType = type,
            boardName = "BSEB (Bihar Board)",
            pdfPath = "asset://preloaded_pdfs/sample.pdf",
            originalFilename = "sample.pdf",
            fileHash = "abc123",
            analysisStatus = if (published) AnalysisStatus.PUBLISHED else AnalysisStatus.READY_FOR_REVIEW,
            isPublished = published
        )
        return PaperWithSubject(paper = paper, subject = subj)
    }

    @Test
    fun matchesAccountancy2025() {
        val acc2025 = samplePaper("Accountancy", 2025, "220")
        val acc2022 = samplePaper("Accountancy", 2022, "220")

        assertTrue(SearchQueryParser.matches(acc2025, "Accountancy 2025"))
        assertFalse(SearchQueryParser.matches(acc2022, "Accountancy 2025"))
    }

    @Test
    fun matchesHindiAndEnglishAsSubjects() {
        val hindi2023 = samplePaper("Hindi", 2023, "106/206")
        val english2023 = samplePaper("English", 2023, "105/205")
        val econ2023 = samplePaper("Economics", 2023, "219")

        assertTrue(SearchQueryParser.matches(hindi2023, "Hindi 2023"))
        assertFalse(SearchQueryParser.matches(econ2023, "Hindi 2023"))
        assertTrue(SearchQueryParser.matches(english2023, "English 2023"))
        assertFalse(SearchQueryParser.matches(hindi2023, "English 2023"))
    }

    @Test
    fun matchesAll2022PapersAndExcludesUnpublished() {
        val pub2022 = samplePaper("Business Studies", 2022, "217", published = true)
        val draft2022 = samplePaper("Business Studies", 2022, "217", published = false)

        assertTrue(SearchQueryParser.matches(pub2022, "All 2022 papers"))
        assertFalse(SearchQueryParser.matches(draft2022, "All 2022 papers"))
    }
}
