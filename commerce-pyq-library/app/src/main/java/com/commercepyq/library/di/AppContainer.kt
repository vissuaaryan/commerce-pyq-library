package com.commercepyq.library.di

import android.content.Context
import com.commercepyq.library.data.local.AppDatabase
import com.commercepyq.library.data.local.PreloadedCatalogSeeder
import com.commercepyq.library.data.preferences.AppPreferences
import com.commercepyq.library.data.repository.PaperRepository
import com.commercepyq.library.data.storage.LocalPaperStorage
import com.commercepyq.library.data.storage.PaperStorageProvider
import com.commercepyq.library.pdf.OcrEngine
import com.commercepyq.library.pdf.PdfAnalysisEngine
import com.commercepyq.library.pdf.PdfTextExtractor

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val preferences: AppPreferences by lazy { AppPreferences(appContext) }
    val storageProvider: PaperStorageProvider by lazy { LocalPaperStorage(appContext) }
    val textExtractor: PdfTextExtractor by lazy { PdfTextExtractor() }
    val ocrEngine: OcrEngine by lazy { OcrEngine() }
    val analysisEngine: PdfAnalysisEngine by lazy {
        PdfAnalysisEngine(textExtractor = textExtractor, ocrEngine = ocrEngine)
    }

    val paperRepository: PaperRepository by lazy {
        PaperRepository(
            subjectDao = database.subjectDao(),
            paperDao = database.paperDao(),
            storage = storageProvider,
            analysisEngine = analysisEngine,
            textExtractor = textExtractor
        )
    }

    val catalogSeeder: PreloadedCatalogSeeder by lazy {
        PreloadedCatalogSeeder(
            context = appContext,
            repository = paperRepository,
            paperDao = database.paperDao()
        )
    }
}
