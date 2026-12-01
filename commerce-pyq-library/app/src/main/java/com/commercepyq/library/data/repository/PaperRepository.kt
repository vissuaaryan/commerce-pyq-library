package com.commercepyq.library.data.repository

import android.net.Uri
import com.commercepyq.library.data.local.dao.PaperDao
import com.commercepyq.library.data.local.dao.SubjectDao
import com.commercepyq.library.data.local.entity.AnalysisStatus
import com.commercepyq.library.data.local.entity.PaperEntity
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.local.entity.PaperWithSubject
import com.commercepyq.library.data.local.entity.SubjectEntity
import com.commercepyq.library.data.local.entity.SubjectWithCount
import com.commercepyq.library.data.local.entity.YearWithCount
import com.commercepyq.library.data.storage.PaperStorageProvider
import com.commercepyq.library.pdf.PdfAnalysisEngine
import com.commercepyq.library.pdf.PdfSearchHit
import com.commercepyq.library.pdf.PdfTextExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

sealed class IngestResult {
    data class Analyzed(val paperId: Long, val status: AnalysisStatus) : IngestResult()
    data class Duplicate(val existingPaperId: Long, val originalFilename: String) : IngestResult()
    data class Error(val filename: String, val reason: String) : IngestResult()
}

class PaperRepository(
    private val subjectDao: SubjectDao,
    private val paperDao: PaperDao,
    private val storage: PaperStorageProvider,
    private val analysisEngine: PdfAnalysisEngine,
    private val textExtractor: PdfTextExtractor
) {
    // --- Student Library Flows (Strictly Published Only, Strictly Dynamic) ---

    fun observePublishedCount(paperType: PaperType): Flow<Int> =
        paperDao.observePublishedCountByType(paperType)

    fun observeAvailableSubjects(paperType: PaperType): Flow<List<SubjectWithCount>> =
        subjectDao.observeAvailableSubjectsByType(paperType)

    fun observeAllAvailableSubjects(): Flow<List<SubjectWithCount>> =
        subjectDao.observeAllAvailableSubjects()

    fun observeAvailableYears(paperType: PaperType, subjectId: Long): Flow<List<YearWithCount>> =
        paperDao.observeAvailableYears(paperType, subjectId)

    fun observePublishedPapers(
        paperType: PaperType,
        subjectId: Long,
        year: Int
    ): Flow<List<PaperWithSubject>> =
        paperDao.observePublishedPapersForSelection(paperType, subjectId, year)

    fun observeRecentlyAdded(limit: Int = 8): Flow<List<PaperWithSubject>> =
        paperDao.observeRecentlyAddedPublished(limit)

    fun observeAllPublishedPapers(): Flow<List<PaperWithSubject>> =
        paperDao.observeAllPublishedPapers()

    fun observeAllPublishedYears(): Flow<List<Int>> =
        paperDao.observeAllPublishedYears()

    fun observePaperWithSubject(paperId: Long): Flow<PaperWithSubject?> =
        paperDao.observePaperWithSubject(paperId)

    // --- Admin Flows ---

    fun observeAllPapersForAdmin(): Flow<List<PaperWithSubject>> =
        paperDao.observeAllPapersForAdmin()

    fun observeAllSubjects(): Flow<List<SubjectEntity>> =
        subjectDao.observeAllSubjects()

    suspend fun getOrCreateSubject(name: String, code: String? = null): SubjectEntity {
        val trimmed = name.trim()
        val existing = subjectDao.findByName(trimmed)
        if (existing != null) {
            if (!code.isNullOrBlank() && existing.subjectCode.isNullOrBlank()) {
                val updated = existing.copy(subjectCode = code.trim())
                subjectDao.update(updated)
                return updated
            }
            return existing
        }
        val newId = subjectDao.insert(SubjectEntity(subjectName = trimmed, subjectCode = code?.trim()))
        return if (newId > 0) {
            SubjectEntity(id = newId, subjectName = trimmed, subjectCode = code?.trim())
        } else {
            subjectDao.findByName(trimmed)!!
        }
    }

    /**
     * Stages an uploaded PDF, checks SHA-256 for duplicates, runs automatic PDF/OCR analysis,
     * moves the file to its organized folder, and saves metadata as unpublished for admin review.
     */
    suspend fun ingestAndAnalyzePdf(sourceUri: Uri, targetPaperType: PaperType): IngestResult {
        val staged = try {
            storage.stageIncomingPdf(sourceUri)
        } catch (e: Exception) {
            return IngestResult.Error(
                filename = sourceUri.lastPathSegment ?: "unknown.pdf",
                reason = e.message ?: "Failed to read PDF."
            )
        }

        // Duplicate detection via SHA-256
        val duplicate = paperDao.findByFileHash(staged.fileHash)
        if (duplicate != null) {
            storage.deletePdf(staged.absolutePath)
            return IngestResult.Duplicate(
                existingPaperId = duplicate.id,
                originalFilename = staged.originalFilename
            )
        }

        // Insert initial ANALYZING record so Admin UI reflects live progress
        val initialId = paperDao.insert(
            PaperEntity(
                title = staged.originalFilename.removeSuffix(".pdf"),
                language = "All",
                paperType = targetPaperType,
                pdfPath = staged.absolutePath,
                originalFilename = staged.originalFilename,
                fileHash = staged.fileHash,
                analysisStatus = AnalysisStatus.ANALYZING,
                isPublished = false
            )
        )

        val stagedFile = File(staged.absolutePath)
        val analysis = analysisEngine.analyzePdf(
            pdfFile = stagedFile,
            originalFilename = staged.originalFilename,
            adminSelectedType = targetPaperType
        )
        val cls = analysis.classification

        val subjectEntity = cls.detectedSubject?.let { detectedName ->
            getOrCreateSubject(detectedName, cls.detectedSubjectCode)
        }

        val organizedPath = storage.moveToOrganizedLocation(
            currentPath = staged.absolutePath,
            originalFilename = staged.originalFilename,
            paperType = targetPaperType,
            subjectName = subjectEntity?.subjectName,
            year = cls.detectedYear,
            language = null
        )

        val updatedPaper = PaperEntity(
            id = initialId,
            title = cls.suggestedTitle,
            year = cls.detectedYear,
            subjectId = subjectEntity?.id,
            language = "All",
            paperType = targetPaperType,
            boardName = cls.detectedBoard,
            examType = cls.detectedExamType,
            isCompletePaper = cls.isCompletePaper,
            pdfPath = organizedPath,
            originalFilename = staged.originalFilename,
            fileHash = staged.fileHash,
            analysisStatus = cls.recommendedStatus,
            confidenceScore = cls.confidenceScore,
            analysisNotes = cls.notes.joinToString(" • ").ifBlank { null },
            usedOcr = analysis.usedOcr,
            pageCount = analysis.pageCount,
            lastReadPage = 0,
            isPublished = false
        )
        paperDao.update(updatedPaper)

        return IngestResult.Analyzed(paperId = initialId, status = cls.recommendedStatus)
    }

    suspend fun updatePaperMetadata(
        paperId: Long,
        title: String,
        year: Int?,
        subjectName: String?,
        subjectCode: String?,
        paperType: PaperType,
        boardName: String?,
        examType: String?,
        isCompletePaper: Boolean,
        publishImmediately: Boolean = false
    ): Result<Unit> = runCatching {
        val existing = paperDao.getById(paperId) ?: error("Paper not found.")
        val subjectEntity = if (!subjectName.isNullOrBlank()) {
            getOrCreateSubject(subjectName, subjectCode)
        } else null

        if (publishImmediately) {
            require(subjectEntity != null) { "Please assign a Subject before publishing." }
            require(year != null) { "Please assign an Examination Year before publishing." }
        }

        val organizedPath = storage.moveToOrganizedLocation(
            currentPath = existing.pdfPath,
            originalFilename = existing.originalFilename,
            paperType = paperType,
            subjectName = subjectEntity?.subjectName,
            year = year,
            language = null
        )

        val newStatus = when {
            publishImmediately -> AnalysisStatus.PUBLISHED
            subjectEntity != null && year != null -> AnalysisStatus.READY_FOR_REVIEW
            else -> AnalysisStatus.NEEDS_REVIEW
        }

        paperDao.update(
            existing.copy(
                title = title.trim().ifBlank { existing.originalFilename.removeSuffix(".pdf") },
                year = year,
                subjectId = subjectEntity?.id,
                language = "All",
                paperType = paperType,
                boardName = boardName?.trim()?.ifBlank { null },
                examType = examType?.trim()?.ifBlank { null },
                isCompletePaper = isCompletePaper,
                pdfPath = organizedPath,
                analysisStatus = newStatus,
                isPublished = if (publishImmediately) true else existing.isPublished
            )
        )
    }

    suspend fun publishPaper(paperId: Long): Result<Unit> = runCatching {
        val paper = paperDao.getById(paperId) ?: error("Paper not found.")
        require(paper.subjectId != null) { "Assign a subject before publishing." }
        require(paper.year != null) { "Assign a year before publishing." }
        paperDao.update(
            paper.copy(
                isPublished = true,
                analysisStatus = AnalysisStatus.PUBLISHED
            )
        )
    }

    suspend fun unpublishPaper(paperId: Long) {
        val paper = paperDao.getById(paperId) ?: return
        paperDao.update(
            paper.copy(
                isPublished = false,
                analysisStatus = AnalysisStatus.READY_FOR_REVIEW
            )
        )
    }

    suspend fun replacePaperPdf(paperId: Long, newSourceUri: Uri): Result<Unit> = runCatching {
        val existing = paperDao.getById(paperId) ?: error("Paper not found.")
        val staged = storage.stageIncomingPdf(newSourceUri)
        val duplicate = paperDao.findByFileHash(staged.fileHash)
        if (duplicate != null && duplicate.id != paperId) {
            storage.deletePdf(staged.absolutePath)
            error("This PDF already exists in the library (${duplicate.title}).")
        }

        val subjectName = existing.subjectId?.let { subjectDao.getById(it)?.subjectName }
        val newOrganizedPath = storage.moveToOrganizedLocation(
            currentPath = staged.absolutePath,
            originalFilename = staged.originalFilename,
            paperType = existing.paperType,
            subjectName = subjectName,
            year = existing.year,
            language = null
        )

        // Delete old PDF file if path differs
        if (existing.pdfPath != newOrganizedPath) {
            storage.deletePdf(existing.pdfPath)
        }

        val extracted = textExtractor.extractText(File(newOrganizedPath), maxPagesToRead = 1)
        paperDao.update(
            existing.copy(
                pdfPath = newOrganizedPath,
                originalFilename = staged.originalFilename,
                fileHash = staged.fileHash,
                pageCount = extracted.pageCount,
                lastReadPage = 0,
                uploadDate = System.currentTimeMillis()
            )
        )
    }

    suspend fun deletePaper(paperId: Long) {
        val paper = paperDao.getById(paperId) ?: return
        storage.deletePdf(paper.pdfPath)
        paperDao.delete(paper)
    }

    // --- PDF Viewer Helpers ---

    suspend fun resolvePdfFile(pdfPath: String): File? = withContext(Dispatchers.IO) {
        storage.resolveFile(pdfPath)
    }

    suspend fun updateLastReadPage(paperId: Long, pageIndex: Int) {
        paperDao.updateLastReadPage(paperId, pageIndex)
    }

    suspend fun searchInsidePdf(pdfPath: String, query: String): List<PdfSearchHit> {
        val file = resolvePdfFile(pdfPath) ?: return emptyList()
        return textExtractor.searchInPdf(file, query)
    }

    suspend fun exportToDownloads(pdfPath: String, displayName: String): Result<String> {
        return storage.exportToPublicDownloads(pdfPath, displayName)
    }
}
