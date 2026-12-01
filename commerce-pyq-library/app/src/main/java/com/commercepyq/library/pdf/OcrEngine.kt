package com.commercepyq.library.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Offline on-device OCR engine for scanned PDFs.
 * Renders the first [maxPages] pages via Android's native PdfRenderer at a budget-friendly
 * resolution and runs both ML Kit Latin (English) and Devanagari (Hindi) recognizers.
 */
class OcrEngine {

    suspend fun extractTextViaOcr(pdfFile: File, maxPages: Int = 2): String =
        withContext(Dispatchers.IO) {
            if (!pdfFile.exists()) return@withContext ""
            val latinRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val devanagariRecognizer =
                TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())

            val collected = StringBuilder()
            var pfd: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null

            try {
                pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd)
                val pagesToScan = minOf(renderer.pageCount, maxPages)

                for (pageIndex in 0 until pagesToScan) {
                    val bitmap = renderPageToBitmap(renderer, pageIndex)
                    try {
                        val image = InputImage.fromBitmap(bitmap, 0)
                        val latinText = runCatching { latinRecognizer.process(image).await().text }
                            .getOrDefault("")
                        val devanagariText = runCatching { devanagariRecognizer.process(image).await().text }
                            .getOrDefault("")

                        if (latinText.isNotBlank()) {
                            collected.appendLine(latinText)
                        }
                        if (devanagariText.isNotBlank() && containsDevanagari(devanagariText)) {
                            collected.appendLine(devanagariText)
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }
            } catch (_: Exception) {
                // Return whatever text was recovered before failure
            } finally {
                runCatching { renderer?.close() }
                runCatching { pfd?.close() }
                runCatching { latinRecognizer.close() }
                runCatching { devanagariRecognizer.close() }
            }

            collected.toString().trim()
        }

    private fun renderPageToBitmap(renderer: PdfRenderer, pageIndex: Int): Bitmap {
        renderer.openPage(pageIndex).use { page ->
            // Target ~1200px width for crisp OCR without excessive RAM on budget phones
            val scale = (1200f / maxOf(page.width, 1)).coerceIn(1.0f, 2.0f)
            val width = (page.width * scale).toInt().coerceAtLeast(300)
            val height = (page.height * scale).toInt().coerceAtLeast(300)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            return bitmap
        }
    }

    private fun containsDevanagari(text: String): Boolean {
        return text.any { it in '\u0900'..'\u097F' }
    }
}
