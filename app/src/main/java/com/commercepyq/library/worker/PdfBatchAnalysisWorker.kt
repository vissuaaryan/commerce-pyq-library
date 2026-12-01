package com.commercepyq.library.worker

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.commercepyq.library.CommercePyqApp
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.repository.IngestResult
import java.io.File
import java.util.UUID

/**
 * Background WorkManager worker for ingesting and analyzing batches of 1 to 500+ PDFs.
 * Stores URI lists in a cache manifest file so large batches never hit WorkManager's 10KB Data limit.
 */
class PdfBatchAnalysisWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val manifestPath = inputData.getString(KEY_MANIFEST_PATH) ?: return Result.failure()
        val paperType = PaperType.fromNameOrDefault(inputData.getString(KEY_PAPER_TYPE))
        val manifestFile = File(manifestPath)
        if (!manifestFile.exists()) return Result.failure()

        val uriStrings = manifestFile.readLines().map { it.trim() }.filter { it.isNotEmpty() }
        if (uriStrings.isEmpty()) {
            manifestFile.delete()
            return Result.success()
        }

        val repository = (applicationContext as CommercePyqApp).container.paperRepository
        val total = uriStrings.size
        var processed = 0
        var analyzedCount = 0
        var duplicateCount = 0
        var errorCount = 0

        setProgress(
            workDataOf(
                KEY_PROGRESS_CURRENT to 0,
                KEY_PROGRESS_TOTAL to total,
                KEY_ANALYZED_COUNT to 0,
                KEY_DUPLICATE_COUNT to 0,
                KEY_ERROR_COUNT to 0
            )
        )

        for (uriStr in uriStrings) {
            if (isStopped) break
            val uri = Uri.parse(uriStr)
            when (repository.ingestAndAnalyzePdf(uri, paperType)) {
                is IngestResult.Analyzed -> analyzedCount++
                is IngestResult.Duplicate -> duplicateCount++
                is IngestResult.Error -> errorCount++
            }
            processed++
            setProgress(
                workDataOf(
                    KEY_PROGRESS_CURRENT to processed,
                    KEY_PROGRESS_TOTAL to total,
                    KEY_ANALYZED_COUNT to analyzedCount,
                    KEY_DUPLICATE_COUNT to duplicateCount,
                    KEY_ERROR_COUNT to errorCount
                )
            )
        }

        manifestFile.delete()

        return Result.success(
            workDataOf(
                KEY_PROGRESS_CURRENT to processed,
                KEY_PROGRESS_TOTAL to total,
                KEY_ANALYZED_COUNT to analyzedCount,
                KEY_DUPLICATE_COUNT to duplicateCount,
                KEY_ERROR_COUNT to errorCount
            )
        )
    }

    companion object {
        const val WORK_NAME = "commerce_pyq_batch_analysis"
        const val KEY_MANIFEST_PATH = "manifest_path"
        const val KEY_PAPER_TYPE = "paper_type"
        const val KEY_PROGRESS_CURRENT = "progress_current"
        const val KEY_PROGRESS_TOTAL = "progress_total"
        const val KEY_ANALYZED_COUNT = "analyzed_count"
        const val KEY_DUPLICATE_COUNT = "duplicate_count"
        const val KEY_ERROR_COUNT = "error_count"

        fun createWorkRequest(
            context: Context,
            uris: List<Uri>,
            paperType: PaperType
        ): OneTimeWorkRequest {
            val batchDir = File(context.cacheDir, "batch_jobs").apply { mkdirs() }
            val manifestFile = File(batchDir, "batch_${UUID.randomUUID()}.txt")
            manifestFile.writeText(uris.joinToString("\n") { it.toString() })

            val data: Data = workDataOf(
                KEY_MANIFEST_PATH to manifestFile.absolutePath,
                KEY_PAPER_TYPE to paperType.name
            )
            return OneTimeWorkRequestBuilder<PdfBatchAnalysisWorker>()
                .setInputData(data)
                .build()
        }
    }
}
