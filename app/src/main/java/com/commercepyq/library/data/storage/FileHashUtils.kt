package com.commercepyq.library.data.storage

import java.io.InputStream
import java.security.MessageDigest

object FileHashUtils {

    fun computeSha256(inputStream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        var bytesRead: Int
        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
            digest.update(buffer, 0, bytesRead)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun computeSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sanitizePathSegment(raw: String?, fallback: String = "unspecified"): String {
        if (raw.isNullOrBlank()) return fallback
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9._\\-\\s]"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('_')
        return if (cleaned.isBlank()) fallback else cleaned.take(64)
    }

    fun sanitizeFilename(raw: String?): String {
        val base = raw?.trim()?.substringAfterLast('/')?.substringAfterLast('\\')
            ?.replace(Regex("[^a-zA-Z0-9._\\-\\s()]"), "_")
            ?.trim()
            .orEmpty()
        val withName = if (base.isBlank()) "paper_${System.currentTimeMillis()}.pdf" else base
        return if (withName.lowercase().endsWith(".pdf")) withName else "$withName.pdf"
    }
}
