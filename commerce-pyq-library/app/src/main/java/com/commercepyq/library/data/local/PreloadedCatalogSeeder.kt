package com.commercepyq.library.data.local

import android.content.Context
import android.util.Log
import com.commercepyq.library.data.local.dao.PaperDao
import com.commercepyq.library.data.local.entity.AnalysisStatus
import com.commercepyq.library.data.local.entity.PaperEntity
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.repository.PaperRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Seeds the pre-bundled Bihar Board Class 12 Commerce PYQ catalog (2015-2025)
 * from assets/preloaded_catalog.json into Room on first launch.
 *
 * Idempotent via SHA-256 hash checks: existing papers, user reading progress,
 * and admin-uploaded Model/Guess/PYQ papers are never overwritten.
 */
class PreloadedCatalogSeeder(
    private val context: Context,
    private val repository: PaperRepository,
    private val paperDao: PaperDao
) {
    private val seedMutex = Mutex()

    suspend fun seedIfNeeded() = withContext(Dispatchers.IO) {
        seedMutex.withLock {
            runCatching {
                val jsonText = context.assets.open(CATALOG_ASSET_NAME)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }

                val root = JSONObject(jsonText)
                val papersArray = root.optJSONArray("papers") ?: return@withLock

                // Descending timestamps so newest year (2025) surfaces first in Recently Added
                val baseTimestamp = System.currentTimeMillis()
                var insertedCount = 0

                for (i in 0 until papersArray.length()) {
                    val obj = papersArray.getJSONObject(i)
                    val fileHash = obj.optString("fileHash").trim()
                    if (fileHash.isEmpty()) continue

                    // Skip if already seeded or uploaded
                    if (paperDao.findByFileHash(fileHash) != null) continue

                    val subjectName = obj.optString("subjectName").trim()
                    val subjectCode = obj.optString("subjectCode").trim().ifBlank { null }
                    val subject = if (subjectName.isNotEmpty()) {
                        repository.getOrCreateSubject(subjectName, subjectCode)
                    } else null

                    val paperType = runCatching {
                        PaperType.valueOf(obj.optString("paperType", PaperType.PYQ.name))
                    }.getOrDefault(PaperType.PYQ)

                    val entity = PaperEntity(
                        title = obj.optString("title").trim(),
                        year = obj.optInt("year").takeIf { it > 0 },
                        subjectId = subject?.id,
                        language = "All",
                        paperType = paperType,
                        boardName = obj.optString("boardName").trim().ifBlank { null },
                        examType = obj.optString("examType").trim().ifBlank { null },
                        isCompletePaper = obj.optBoolean("isCompletePaper", true),
                        pdfPath = obj.optString("assetPath").trim(),
                        originalFilename = obj.optString("originalFilename").trim(),
                        fileHash = fileHash,
                        uploadDate = baseTimestamp - (i * 1_000L),
                        analysisStatus = AnalysisStatus.PUBLISHED,
                        confidenceScore = 1.0f,
                        analysisNotes = null,
                        usedOcr = false,
                        pageCount = obj.optInt("pageCount", 0),
                        lastReadPage = 0,
                        isPublished = true
                    )
                    paperDao.insert(entity)
                    insertedCount++
                }

                if (insertedCount > 0) {
                    Log.i(TAG, "Preloaded $insertedCount bundled question papers into library.")
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to seed preloaded catalog", err)
            }
        }
    }

    companion object {
        private const val TAG = "PreloadedCatalogSeeder"
        private const val CATALOG_ASSET_NAME = "preloaded_catalog.json"
    }
}
