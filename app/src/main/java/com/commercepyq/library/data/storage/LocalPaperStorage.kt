package com.commercepyq.library.data.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.commercepyq.library.data.local.entity.PaperType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

class LocalPaperStorage(private val context: Context) : PaperStorageProvider {

    private val rootDir: File
        get() = File(context.filesDir, "papers").apply { mkdirs() }

    private val stagingDir: File
        get() = File(rootDir, "_staging").apply { mkdirs() }

    private val assetCacheDir: File
        get() = File(context.cacheDir, "preloaded_pdf_cache").apply { mkdirs() }

    override suspend fun stageIncomingPdf(sourceUri: Uri): StoredPdfResult = withContext(Dispatchers.IO) {
        val originalName = queryDisplayName(sourceUri) ?: "paper_${System.currentTimeMillis()}.pdf"
        val safeName = FileHashUtils.sanitizeFilename(originalName)
        val uniqueStageFile = File(stagingDir, "${UUID.randomUUID()}_$safeName")

        val digest = MessageDigest.getInstance("SHA-256")
        var totalBytes = 0L

        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(uniqueStageFile).use { output ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                    digest.update(buffer, 0, read)
                    totalBytes += read
                }
            }
        } ?: throw IllegalStateException("Unable to read selected PDF file.")

        if (totalBytes <= 0L) {
            uniqueStageFile.delete()
            throw IllegalArgumentException("Selected PDF file is empty.")
        }

        val fileHash = digest.digest().joinToString("") { "%02x".format(it) }
        StoredPdfResult(
            absolutePath = uniqueStageFile.absolutePath,
            originalFilename = originalName,
            fileHash = fileHash,
            fileSizeBytes = totalBytes
        )
    }

    override suspend fun moveToOrganizedLocation(
        currentPath: String,
        originalFilename: String,
        paperType: PaperType,
        subjectName: String?,
        year: Int?,
        language: String?
    ): String = withContext(Dispatchers.IO) {
        // Pre-bundled asset PDFs remain in APK assets and are resolved on-demand
        if (currentPath.startsWith(ASSET_PREFIX)) {
            return@withContext currentPath
        }

        val sourceFile = File(currentPath)
        if (!sourceFile.exists()) return@withContext currentPath

        val typeFolder = paperType.folderName
        val subjectFolder = FileHashUtils.sanitizePathSegment(subjectName, "uncategorized")
        val yearFolder = year?.toString() ?: "unknown_year"

        // Organized strictly by Category -> Subject -> Year (no language division)
        val targetDir = File(rootDir, "$typeFolder/$subjectFolder/$yearFolder").apply {
            mkdirs()
        }

        val safeOriginal = FileHashUtils.sanitizeFilename(originalFilename)
        var targetFile = File(targetDir, safeOriginal)
        if (targetFile.absolutePath == sourceFile.absolutePath) {
            return@withContext sourceFile.absolutePath
        }

        // Preserve original filename while avoiding collisions for multiple papers in same category
        if (targetFile.exists()) {
            val stem = safeOriginal.removeSuffix(".pdf")
            var index = 1
            while (targetFile.exists()) {
                targetFile = File(targetDir, "${stem}_$index.pdf")
                index++
            }
        }

        val moved = sourceFile.renameTo(targetFile)
        if (!moved) {
            sourceFile.copyTo(targetFile, overwrite = true)
            sourceFile.delete()
        }
        targetFile.absolutePath
    }

    override suspend fun deletePdf(path: String): Boolean = withContext(Dispatchers.IO) {
        if (path.startsWith(ASSET_PREFIX)) {
            val cached = getCachedAssetFile(path)
            if (cached.exists()) cached.delete()
            return@withContext true
        }
        val file = File(path)
        if (file.exists()) file.delete() else true
    }

    override fun resolveFile(path: String): File? {
        if (path.startsWith(ASSET_PREFIX)) {
            return extractAssetToCache(path)
        }
        val file = File(path)
        return if (file.exists() && file.canRead()) file else null
    }

    private fun getCachedAssetFile(assetUri: String): File {
        val assetRelativePath = assetUri.removePrefix(ASSET_PREFIX)
        val fileName = FileHashUtils.sanitizeFilename(assetRelativePath.substringAfterLast('/'))
        return File(assetCacheDir, fileName)
    }

    private fun extractAssetToCache(assetUri: String): File? {
        val assetRelativePath = assetUri.removePrefix(ASSET_PREFIX)
        val cachedFile = getCachedAssetFile(assetUri)
        if (cachedFile.exists() && cachedFile.length() > 0L && cachedFile.canRead()) {
            return cachedFile
        }
        return runCatching {
            val tempFile = File(assetCacheDir, "${cachedFile.name}.${UUID.randomUUID()}.tmp")
            context.assets.open(assetRelativePath).use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output, bufferSize = 16384)
                }
            }
            if (!tempFile.renameTo(cachedFile)) {
                tempFile.copyTo(cachedFile, overwrite = true)
                tempFile.delete()
            }
            if (cachedFile.exists() && cachedFile.canRead()) cachedFile else null
        }.getOrNull()
    }

    override suspend fun exportToPublicDownloads(
        sourcePath: String,
        displayName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = resolveFile(sourcePath)
                ?: throw IllegalStateException("PDF file not found on device.")
            val safeName = FileHashUtils.sanitizeFilename(displayName)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/CommercePyqLibrary"
                    )
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create file in Downloads.")
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                } ?: throw IllegalStateException("Could not write to Downloads.")
                "Downloads/CommercePyqLibrary/$safeName"
            } else {
                val downloadsDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "CommercePyqLibrary"
                ).apply { mkdirs() }
                val dest = File(downloadsDir, safeName)
                sourceFile.copyTo(dest, overwrite = true)
                dest.absolutePath
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") {
            return uri.lastPathSegment
        }
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
    }

    companion object {
        const val ASSET_PREFIX = "asset://"
    }
}
