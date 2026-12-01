package com.commercepyq.library.ui.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Publish
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.commercepyq.library.data.local.entity.AnalysisStatus
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.local.entity.PaperWithSubject
import com.commercepyq.library.data.local.entity.SubjectEntity
import com.commercepyq.library.data.preferences.AppPreferences
import com.commercepyq.library.ui.components.EmptyStateCard
import com.commercepyq.library.ui.components.MetadataBadge
import com.commercepyq.library.ui.theme.StatusError
import com.commercepyq.library.ui.theme.StatusSuccess
import com.commercepyq.library.ui.theme.StatusWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    viewModel: AdminViewModel,
    onBack: () -> Unit,
    onOpenPaper: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var editingPaper by remember { mutableStateOf<PaperWithSubject?>(null) }
    var deletingPaper by remember { mutableStateOf<PaperWithSubject?>(null) }
    var replacingPaperId by remember { mutableStateOf<Long?>(null) }
    var showChangePinDialog by remember { mutableStateOf(false) }

    val multiPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.enqueuePdfUpload(uris)
        }
    }

    val singlePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.enqueuePdfUpload(listOf(uri))
        }
    }

    val replacePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val targetId = replacingPaperId
        if (uri != null && targetId != null) {
            viewModel.replacePaperPdf(targetId, uri)
        }
        replacingPaperId = null
    }

    LaunchedEffect(state.message) {
        state.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Admin Upload Panel") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.isAuthenticated) {
                        IconButton(onClick = { showChangePinDialog = true }) {
                            Icon(Icons.Outlined.Password, contentDescription = "Change Admin PIN")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!state.isAuthenticated) {
            AdminPinGate(
                isPinConfigured = state.isPinConfigured,
                error = state.pinError,
                onSubmitPin = viewModel::verifyPin,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Upload Target Category & Batch Upload Controls
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "1. Choose Target Category",
                                style = MaterialTheme.typography.titleMedium
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PaperType.entries) { type ->
                                    FilterChip(
                                        selected = state.selectedUploadType == type,
                                        onClick = { viewModel.selectUploadType(type) },
                                        label = { Text(type.displayName) }
                                    )
                                }
                            }

                            Text(
                                text = "2. Upload Question Paper PDFs",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { multiPdfLauncher.launch(arrayOf("application/pdf")) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.FileUpload, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Batch Upload")
                                }
                                OutlinedButton(
                                    onClick = { singlePdfLauncher.launch(arrayOf("application/pdf")) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.UploadFile, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Single PDF")
                                }
                            }
                            Text(
                                text = "Supports 100+ PDFs per batch. Text extraction + offline OCR run automatically. Only confirmed papers appear in the student library.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Live Batch Analysis Progress
                if (state.batchProgress.isRunning || state.batchProgress.total > 0) {
                    item {
                        BatchProgressCard(progress = state.batchProgress)
                    }
                }

                // Bulk Publish Ready Action & Filter Tabs
                item {
                    val readyCount = state.allPapers.count {
                        !it.paper.isPublished && it.paper.analysisStatus == AnalysisStatus.READY_FOR_REVIEW
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Review Queue (${state.allPapers.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (readyCount > 0) {
                                TextButton(onClick = viewModel::bulkPublishReadyPapers) {
                                    Icon(Icons.Outlined.Publish, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Publish Ready ($readyCount)")
                                }
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AdminQueueFilter.entries) { filter ->
                                FilterChip(
                                    selected = state.selectedFilter == filter,
                                    onClick = { viewModel.selectQueueFilter(filter) },
                                    label = { Text(filter.label) }
                                )
                            }
                        }
                    }
                }

                if (state.filteredPapers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No Papers in This Queue",
                            subtitle = "Upload PDFs above to analyze, review, and publish them."
                        )
                    }
                } else {
                    items(state.filteredPapers, key = { it.paper.id }) { item ->
                        AdminPaperCard(
                            item = item,
                            onPreview = { onOpenPaper(item.paper.id) },
                            onEdit = { editingPaper = item },
                            onPublishToggle = {
                                if (item.paper.isPublished) {
                                    viewModel.unpublishPaper(item.paper.id)
                                } else {
                                    viewModel.publishPaper(item.paper.id)
                                }
                            },
                            onReplace = {
                                replacingPaperId = item.paper.id
                                replacePdfLauncher.launch(arrayOf("application/pdf"))
                            },
                            onDelete = { deletingPaper = item }
                        )
                    }
                }
            }
        }
    }

    editingPaper?.let { item ->
        EditMetadataDialog(
            item = item,
            existingSubjects = state.subjects,
            onDismiss = { editingPaper = null },
            onSave = { title, year, subjectName, subjectCode, type, board, examType, complete, publish ->
                viewModel.saveMetadata(
                    paperId = item.paper.id,
                    title = title,
                    year = year,
                    subjectName = subjectName,
                    subjectCode = subjectCode,
                    paperType = type,
                    boardName = board,
                    examType = examType,
                    isCompletePaper = complete,
                    publishImmediately = publish
                )
                editingPaper = null
            }
        )
    }

    deletingPaper?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingPaper = null },
            title = { Text("Delete Paper?") },
            text = { Text("This will permanently delete \"${item.paper.title}\" and its PDF file.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePaper(item.paper.id)
                        deletingPaper = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingPaper = null }) { Text("Cancel") }
            }
        )
    }

    if (showChangePinDialog) {
        ChangePinDialog(
            onDismiss = { showChangePinDialog = false },
            onSavePin = { newPin ->
                viewModel.updateAdminPin(newPin)
                showChangePinDialog = false
            }
        )
    }
}

@Composable
private fun AdminPinGate(
    isPinConfigured: Boolean,
    error: String?,
    onSubmitPin: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var pinInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text("Admin Access Required", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isPinConfigured) {
                "Enter your Admin PIN to manage and publish question papers."
            } else {
                "Default first-time PIN is ${AppPreferences.DEFAULT_ADMIN_PIN}. You can change it after unlocking."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(18.dp))
        OutlinedTextField(
            value = pinInput,
            onValueChange = { pinInput = it.filter(Char::isDigit).take(8) },
            label = { Text("Admin PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = { onSubmitPin(pinInput) },
            enabled = pinInput.length >= 4,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Unlock Admin Panel")
        }
    }
}

@Composable
private fun BatchProgressCard(progress: BatchProgressState) {
    val fraction = if (progress.total > 0) progress.current.toFloat() / progress.total else 0f
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (progress.isRunning) {
                    "Analyzing PDFs: ${progress.current} / ${progress.total}"
                } else {
                    "Last Batch Completed: ${progress.current} / ${progress.total}"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Analyzed: ${progress.analyzedCount}  •  Duplicates skipped: ${progress.duplicateCount}  •  Errors: ${progress.errorCount}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminPaperCard(
    item: PaperWithSubject,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onPublishToggle: () -> Unit,
    onReplace: () -> Unit,
    onDelete: () -> Unit
) {
    val paper = item.paper
    val statusColor = when (paper.analysisStatus) {
        AnalysisStatus.PUBLISHED -> StatusSuccess
        AnalysisStatus.READY_FOR_REVIEW -> MaterialTheme.colorScheme.primary
        AnalysisStatus.NEEDS_REVIEW -> StatusWarning
        AnalysisStatus.FAILED, AnalysisStatus.DUPLICATE -> StatusError
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = paper.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                MetadataBadge(
                    text = paper.analysisStatus.displayLabel,
                    containerColor = statusColor.copy(alpha = 0.14f),
                    contentColor = statusColor
                )
            }

            Text(
                text = "File: ${paper.originalFilename}  •  Confidence: ${(paper.confidenceScore * 100).toInt()}%${if (paper.usedOcr) " (OCR)" else ""}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MetadataBadge(
                    text = paper.paperType.displayName,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                MetadataBadge(
                    text = item.subject?.subjectName ?: "Subject: Missing",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                MetadataBadge(
                    text = paper.year?.toString() ?: "Year: Missing",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            paper.analysisNotes?.let { notes ->
                Text(
                    text = notes,
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusWarning
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    IconButton(onClick = onPreview) {
                        Icon(Icons.Outlined.Visibility, contentDescription = "Preview PDF")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit Metadata")
                    }
                    IconButton(onClick = onReplace) {
                        Icon(Icons.Outlined.SwapHoriz, contentDescription = "Replace PDF")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete Paper", tint = StatusError)
                    }
                }

                if (paper.isPublished) {
                    OutlinedButton(onClick = onPublishToggle) {
                        Text("Unpublish")
                    }
                } else {
                    Button(
                        onClick = onPublishToggle,
                        enabled = paper.subjectId != null && paper.year != null
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publish")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditMetadataDialog(
    item: PaperWithSubject,
    existingSubjects: List<SubjectEntity>,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        year: Int?,
        subjectName: String?,
        subjectCode: String?,
        paperType: PaperType,
        boardName: String?,
        examType: String?,
        isCompletePaper: Boolean,
        publishImmediately: Boolean
    ) -> Unit
) {
    val paper = item.paper
    var title by remember { mutableStateOf(paper.title) }
    var yearText by remember { mutableStateOf(paper.year?.toString().orEmpty()) }
    var subjectName by remember { mutableStateOf(item.subject?.subjectName.orEmpty()) }
    var subjectCode by remember { mutableStateOf(item.subject?.subjectCode.orEmpty()) }
    var boardName by remember { mutableStateOf(paper.boardName.orEmpty()) }
    var examType by remember { mutableStateOf(paper.examType.orEmpty()) }
    var paperType by remember { mutableStateOf(paper.paperType) }
    var isComplete by remember { mutableStateOf(paper.isCompletePaper) }

    val quickSubjects = remember(existingSubjects) {
        (listOf(
            "Accountancy", "Business Studies", "Economics",
            "Business Mathematics", "English", "Hindi", "Entrepreneurship"
        ) + existingSubjects.map { it.subjectName }).distinct()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review & Correct Metadata") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Paper Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subjectName,
                    onValueChange = { subjectName = it },
                    label = { Text("Subject (or type new subject)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickSubjects) { suggestion ->
                        FilterChip(
                            selected = subjectName.equals(suggestion, ignoreCase = true),
                            onClick = { subjectName = suggestion },
                            label = { Text(suggestion) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Year") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = subjectCode,
                        onValueChange = { subjectCode = it },
                        label = { Text("Subject Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaperType.entries) { type ->
                        FilterChip(
                            selected = paperType == type,
                            onClick = { paperType = type },
                            label = { Text(type.displayName) }
                        )
                    }
                }
                OutlinedTextField(
                    value = boardName,
                    onValueChange = { boardName = it },
                    label = { Text("Board / University (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = examType,
                    onValueChange = { examType = it },
                    label = { Text("Exam Type (Annual / Compartment)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isComplete, onCheckedChange = { isComplete = it })
                    Text("Complete question paper", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = {
                        onSave(
                            title, yearText.toIntOrNull(), subjectName, subjectCode,
                            paperType, boardName, examType, isComplete, false
                        )
                    }
                ) { Text("Save") }
                Button(
                    onClick = {
                        onSave(
                            title, yearText.toIntOrNull(), subjectName, subjectCode,
                            paperType, boardName, examType, isComplete, true
                        )
                    }
                ) { Text("Save & Publish") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ChangePinDialog(
    onDismiss: () -> Unit,
    onSavePin: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Admin PIN") },
        text = {
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter(Char::isDigit).take(8) },
                label = { Text("New PIN (4–8 digits)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true
            )
        },
        confirmButton = {
            Button(onClick = { onSavePin(pin) }, enabled = pin.length >= 4) {
                Text("Update PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
