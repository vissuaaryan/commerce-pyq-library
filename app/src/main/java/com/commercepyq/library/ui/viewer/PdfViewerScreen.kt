package com.commercepyq.library.ui.viewer

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    viewModel: PdfViewerViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var offsetX by remember { mutableFloatStateOf(0f) }

    // Restore last reading position once pages are loaded
    LaunchedEffect(state.pageCount, state.initialRestorePage) {
        if (state.pageCount > 0 && state.initialRestorePage in 0 until state.pageCount) {
            listState.scrollToItem(state.initialRestorePage)
        }
    }

    // Track current visible page and persist reading position
    LaunchedEffect(listState, state.pageCount) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { page ->
                if (state.pageCount > 0) {
                    viewModel.onPageChanged(page)
                }
            }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val jumpToPage: (Int) -> Unit = { targetPage ->
        if (targetPage in 0 until state.pageCount) {
            scope.launch {
                listState.animateScrollToItem(targetPage)
                viewModel.onPageChanged(targetPage)
            }
        }
    }

    val sharePdf: () -> Unit = {
        state.paperWithSubject?.paper?.let { paper ->
            val file = state.resolvedPdfPath?.let { File(it) } ?: File(paper.pdfPath)
            if (file.exists()) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, paper.title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share Question Paper"))
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (!state.isFullScreen) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = state.paperWithSubject?.paper?.title ?: "PDF Reader",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.pageCount > 0) {
                                Text(
                                    text = "Page ${state.currentPage + 1} of ${state.pageCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::toggleSearchBar) {
                            Icon(Icons.Outlined.Search, contentDescription = "Search in PDF")
                        }
                        IconButton(onClick = viewModel::downloadPdf) {
                            Icon(Icons.Outlined.Download, contentDescription = "Download PDF")
                        }
                        IconButton(onClick = sharePdf) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share PDF")
                        }
                        IconButton(onClick = viewModel::toggleFullScreen) {
                            Icon(Icons.Outlined.Fullscreen, contentDescription = "Full screen")
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (!state.isFullScreen && state.pageCount > 0) {
                Surface(tonalElevation = 3.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        if (state.pageCount > 1) {
                            Slider(
                                value = state.currentPage.toFloat(),
                                onValueChange = { jumpToPage(it.toInt()) },
                                valueRange = 0f..(state.pageCount - 1).toFloat(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { jumpToPage(state.currentPage - 1) },
                                    enabled = state.currentPage > 0
                                ) {
                                    Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous page")
                                }
                                Text(
                                    text = "${state.currentPage + 1} / ${state.pageCount}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                IconButton(
                                    onClick = { jumpToPage(state.currentPage + 1) },
                                    enabled = state.currentPage < state.pageCount - 1
                                ) {
                                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next page")
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        viewModel.zoomOut()
                                        if (state.zoomScale <= 1.35f) offsetX = 0f
                                    },
                                    enabled = state.zoomScale > 1.0f
                                ) {
                                    Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out")
                                }
                                Text(
                                    text = "${(state.zoomScale * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                IconButton(
                                    onClick = viewModel::zoomIn,
                                    enabled = state.zoomScale < 3.0f
                                ) {
                                    Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in")
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                state.errorMessage != null -> {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                }
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // In-PDF Search Bar
                        if (state.searchVisible && !state.isFullScreen) {
                            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = state.searchQuery,
                                        onValueChange = viewModel::onSearchQueryChange,
                                        placeholder = { Text("Search text in PDF...") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    IconButton(onClick = { viewModel.runInPdfSearch(jumpToPage) }) {
                                        Icon(Icons.Outlined.Search, contentDescription = "Find")
                                    }
                                    if (state.searchHits.isNotEmpty()) {
                                        Text(
                                            text = "${state.activeHitIndex + 1}/${state.searchHits.size}",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        IconButton(onClick = { viewModel.jumpPrevSearchHit(jumpToPage) }) {
                                            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous hit")
                                        }
                                        IconButton(onClick = { viewModel.jumpNextSearchHit(jumpToPage) }) {
                                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next hit")
                                        }
                                    }
                                    IconButton(onClick = viewModel::toggleSearchBar) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Close search")
                                    }
                                }
                            }
                        }

                        val screenWidthPx = with(LocalDensity.current) {
                            LocalConfiguration.current.screenWidthDp.dp.roundToPx()
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        if (zoom != 1f) {
                                            val updated = (state.zoomScale * zoom).coerceIn(1.0f, 3.0f)
                                            viewModel.setZoom(updated)
                                            if (updated <= 1.01f) offsetX = 0f
                                        }
                                        if (state.zoomScale > 1.05f) {
                                            val maxOffset = (screenWidthPx * (state.zoomScale - 1f)) / 2f
                                            offsetX = (offsetX + pan.x).coerceIn(-maxOffset, maxOffset)
                                        }
                                    }
                                }
                                .graphicsLayer {
                                    scaleX = state.zoomScale
                                    scaleY = state.zoomScale
                                    translationX = offsetX
                                },
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.pageCount, key = { it }) { pageIndex ->
                                PdfPageItem(
                                    pageIndex = pageIndex,
                                    targetWidthPx = (screenWidthPx * 1.4f).toInt(),
                                    renderPage = viewModel::renderPage
                                )
                            }
                        }
                    }

                    if (state.isFullScreen) {
                        FilledTonalIconButton(
                            onClick = viewModel::toggleFullScreen,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                        ) {
                            Icon(Icons.Outlined.FullscreenExit, contentDescription = "Exit full screen")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageItem(
    pageIndex: Int,
    targetWidthPx: Int,
    renderPage: suspend (Int, Int) -> Bitmap?
) {
    var bitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(pageIndex, targetWidthPx) {
        bitmap = renderPage(pageIndex, targetWidthPx)
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        val currentBitmap = bitmap
        if (currentBitmap != null && !currentBitmap.isRecycled) {
            val aspect = currentBitmap.width.toFloat() / maxOf(currentBitmap.height, 1)
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Loading page ${pageIndex + 1}...",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.DarkGray
                    )
                }
            }
        }
    }
}
