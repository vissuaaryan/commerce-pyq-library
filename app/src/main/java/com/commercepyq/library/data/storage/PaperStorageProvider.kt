package com.commercepyq.library.data.storage

import android.net.Uri
import com.commercepyq.library.data.local.entity.PaperType
import java.io.File

data class StoredPdfResult(
    val absolutePath: String,
    val originalFilename: String,
    val fileHash: String,
    val fileSizeBytes: Long
)

/**
 * Abstraction over PDF file storage.
 * Initial implementation uses organized local internal storage.
 * Future cloud backends (Firebase Storage, S3, Supabase) can implement this interface
 * without changing ViewModels, WorkManager workers, or UI layers.
 */
interface PaperStorageProvider {
    suspend fun stageIncomingPdf(sourceUri: Uri): StoredPdfResult
    suspend fun moveToOrganizedLocation(
        currentPath: String,
        originalFilename: String,
        paperType: PaperType,
        subjectName: String?,
        year: Int?,
        language: String?
    ): String
    suspend fun deletePdf(path: String): Boolean
    fun resolveFile(path: String): File?
    suspend fun exportToPublicDownloads(sourcePath: String, displayName: String): Result<String>
}
