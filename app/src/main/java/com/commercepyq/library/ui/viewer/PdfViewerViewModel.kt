package com.commercepyq.library.ui.viewer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.commercepyq.library.data.local.entity.PaperWithSubject
import com.commercepyq.library.data.repository.PaperRepository
import com.commercepyq.library.pdf.PdfSearchHit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class PdfViewerUiState(
    val paperWithSubject: PaperWithSubject? = null,
    val resolvedPdfPath: String? = null,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val initialRestorePage: Int = 0,
    val zoomScale: Float = 1.0f,
    val isFullScreen: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val searchVisible: Boolean = false,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchHits: List<PdfSearchHit> = emptyList(),
    val activeHitIndex: Int = 0,
    val statusMessage: String? = null
)

class PdfViewerViewModel(
    private val paperId: Long,
    private val repository: PaperRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfViewerUiState())
    val uiState: StateFlow<PdfViewerUiState> = _uiState.asStateFlow()

    private val renderMutex = Mutex()
    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null

    // Budget-phone friendly LRU cache (~24 MB max) so scrolling stays smooth without OOM
    private val bitmapCache = object : LruCache<Int, Bitmap>(24 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount / 1024
    }

    init {
        loadPaper()
    }

    private fun loadPaper() {
        viewModelScope.launch {
            val item = repository.observePaperWithSubject(paperId).firstOrNull()
            if (item == null) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Paper record not found.") }
                return@launch
            }

            val file = repository.resolvePdfFile(item.paper.pdfPath)
            if (file == null || !file.exists()) {
                _uiState.update {
                    it.copy(
                        paperWithSubject = item,
                        isLoading = false,
                        errorMessage = "PDF file is missing on device storage."
                    )
                }
                return@launch
            }

            val openResult = withContext(Dispatchers.IO) {
                runCatching {
                    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(pfd)
                    fileDescriptor = pfd
                    pdfRenderer = renderer
                    renderer.pageCount
                }
            }

            openResult.fold(
                onSuccess = { count ->
                    val savedPage = item.paper.lastReadPage.coerceIn(0, maxOf(0, count - 1))
                    _uiState.update {
                        it.copy(
                            paperWithSubject = item,
                            resolvedPdfPath = file.absolutePath,
                            pageCount = count,
                            currentPage = savedPage,
                            initialRestorePage = savedPage,
                            isLoading = false,
                            errorMessage = if (count == 0) "PDF has no readable pages." else null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            paperWithSubject = item,
                            resolvedPdfPath = file.absolutePath,
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to open PDF."
                        )
                    }
                }
            )
        }
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? {
        bitmapCache.get(pageIndex)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return withContext(Dispatchers.IO) {
            renderMutex.withLock {
                bitmapCache.get(pageIndex)?.let { cached ->
                    if (!cached.isRecycled) return@withLock cached
                }
                val renderer = pdfRenderer ?: return@withLock null
                if (pageIndex !in 0 until renderer.pageCount) return@withLock null
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val width = targetWidthPx.coerceIn(720, 1800)
                        val aspect = page.height.toFloat() / maxOf(page.width, 1)
                        val height = (width * aspect).toInt().coerceAtLeast(300)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmapCache.put(pageIndex, bitmap)
                        bitmap
                    }
                }.getOrNull()
            }
        }
    }

    fun onPageChanged(pageIndex: Int) {
        val total = _uiState.value.pageCount
        if (total <= 0) return
        val clamped = pageIndex.coerceIn(0, total - 1)
        if (clamped == _uiState.value.currentPage) return
        _uiState.update { it.copy(currentPage = clamped) }
        viewModelScope.launch {
            repository.updateLastReadPage(paperId, clamped)
        }
    }

    fun zoomIn() {
        _uiState.update { it.copy(zoomScale = (it.zoomScale + 0.35f).coerceAtMost(3.0f)) }
    }

    fun zoomOut() {
        _uiState.update { it.copy(zoomScale = (it.zoomScale - 0.35f).coerceAtLeast(1.0f)) }
    }

    fun setZoom(scale: Float) {
        _uiState.update { it.copy(zoomScale = scale.coerceIn(1.0f, 3.0f)) }
    }

    fun toggleFullScreen() {
        _uiState.update { it.copy(isFullScreen = !it.isFullScreen) }
    }

    fun toggleSearchBar() {
        _uiState.update {
            val next = !it.searchVisible
            if (!next) {
                it.copy(searchVisible = false, searchQuery = "", searchHits = emptyList(), activeHitIndex = 0)
            } else {
                it.copy(searchVisible = true)
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun runInPdfSearch(onJumpToPage: (Int) -> Unit) {
        val path = _uiState.value.paperWithSubject?.paper?.pdfPath ?: return
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            val hits = repository.searchInsidePdf(path, query)
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchHits = hits,
                    activeHitIndex = 0,
                    statusMessage = if (hits.isEmpty()) "No text matches found (PDF may be scanned)." else null
                )
            }
            if (hits.isNotEmpty()) {
                onJumpToPage(hits.first().pageIndex)
            }
        }
    }

    fun jumpNextSearchHit(onJumpToPage: (Int) -> Unit) {
        val hits = _uiState.value.searchHits
        if (hits.isEmpty()) return
        val next = (_uiState.value.activeHitIndex + 1) % hits.size
        _uiState.update { it.copy(activeHitIndex = next) }
        onJumpToPage(hits[next].pageIndex)
    }

    fun jumpPrevSearchHit(onJumpToPage: (Int) -> Unit) {
        val hits = _uiState.value.searchHits
        if (hits.isEmpty()) return
        val prev = if (_uiState.value.activeHitIndex - 1 < 0) hits.lastIndex else _uiState.value.activeHitIndex - 1
        _uiState.update { it.copy(activeHitIndex = prev) }
        onJumpToPage(hits[prev].pageIndex)
    }

    fun downloadPdf() {
        val paper = _uiState.value.paperWithSubject?.paper ?: return
        viewModelScope.launch {
            val result = repository.exportToDownloads(paper.pdfPath, paper.originalFilename)
            _uiState.update {
                it.copy(
                    statusMessage = result.fold(
                        onSuccess = { dest -> "Saved to $dest" },
                        onFailure = { err -> "Download failed: ${err.message}" }
                    )
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        bitmapCache.evictAll()
        runCatching { pdfRenderer?.close() }
        runCatching { fileDescriptor?.close() }
    }

    companion object {
        fun factory(paperId: Long, repository: PaperRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PdfViewerViewModel(paperId, repository) as T
                }
            }
    }
}
