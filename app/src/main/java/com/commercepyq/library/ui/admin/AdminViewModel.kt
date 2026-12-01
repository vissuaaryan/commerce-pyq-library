package com.commercepyq.library.ui.admin

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.commercepyq.library.data.local.entity.AnalysisStatus
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.local.entity.PaperWithSubject
import com.commercepyq.library.data.local.entity.SubjectEntity
import com.commercepyq.library.data.preferences.AppPreferences
import com.commercepyq.library.data.repository.PaperRepository
import com.commercepyq.library.worker.PdfBatchAnalysisWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BatchProgressState(
    val isRunning: Boolean = false,
    val current: Int = 0,
    val total: Int = 0,
    val analyzedCount: Int = 0,
    val duplicateCount: Int = 0,
    val errorCount: Int = 0
)

enum class AdminQueueFilter(val label: String) {
    ALL("All"),
    NEEDS_REVIEW("Needs Review"),
    READY("Ready"),
    PUBLISHED("Published")
}

data class AdminUiState(
    val isAuthenticated: Boolean = false,
    val isPinConfigured: Boolean = false,
    val pinError: String? = null,
    val selectedUploadType: PaperType = PaperType.PYQ,
    val selectedFilter: AdminQueueFilter = AdminQueueFilter.ALL,
    val allPapers: List<PaperWithSubject> = emptyList(),
    val filteredPapers: List<PaperWithSubject> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val batchProgress: BatchProgressState = BatchProgressState(),
    val message: String? = null
)

class AdminViewModel(
    private val appContext: Context,
    private val repository: PaperRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val workManager = WorkManager.getInstance(appContext)
    private val localState = MutableStateFlow(AdminLocalState())

    private data class AdminLocalState(
        val isAuthenticated: Boolean = false,
        val pinError: String? = null,
        val selectedUploadType: PaperType = PaperType.PYQ,
        val selectedFilter: AdminQueueFilter = AdminQueueFilter.ALL,
        val message: String? = null
    )

    private val batchWorkFlow = workManager
        .getWorkInfosForUniqueWorkFlow(PdfBatchAnalysisWorker.WORK_NAME)

    val uiState: StateFlow<AdminUiState> = combine(
        localState,
        preferences.isAdminPinConfigured,
        repository.observeAllPapersForAdmin(),
        repository.observeAllSubjects(),
        batchWorkFlow
    ) { local, isPinConfigured, papers, subjects, workInfos ->
        val activeWork = workInfos.firstOrNull { !it.state.isFinished } ?: workInfos.firstOrNull()
        val data = if (activeWork?.state == WorkInfo.State.RUNNING) activeWork.progress else activeWork?.outputData
        val progress = BatchProgressState(
            isRunning = activeWork?.state == WorkInfo.State.RUNNING || activeWork?.state == WorkInfo.State.ENQUEUED,
            current = data?.getInt(PdfBatchAnalysisWorker.KEY_PROGRESS_CURRENT, 0) ?: 0,
            total = data?.getInt(PdfBatchAnalysisWorker.KEY_PROGRESS_TOTAL, 0) ?: 0,
            analyzedCount = data?.getInt(PdfBatchAnalysisWorker.KEY_ANALYZED_COUNT, 0) ?: 0,
            duplicateCount = data?.getInt(PdfBatchAnalysisWorker.KEY_DUPLICATE_COUNT, 0) ?: 0,
            errorCount = data?.getInt(PdfBatchAnalysisWorker.KEY_ERROR_COUNT, 0) ?: 0
        )

        val filtered = when (local.selectedFilter) {
            AdminQueueFilter.ALL -> papers
            AdminQueueFilter.NEEDS_REVIEW -> papers.filter {
                !it.paper.isPublished &&
                    (it.paper.analysisStatus == AnalysisStatus.NEEDS_REVIEW ||
                        it.paper.analysisStatus == AnalysisStatus.FAILED)
            }
            AdminQueueFilter.READY -> papers.filter {
                !it.paper.isPublished && it.paper.analysisStatus == AnalysisStatus.READY_FOR_REVIEW
            }
            AdminQueueFilter.PUBLISHED -> papers.filter { it.paper.isPublished }
        }

        AdminUiState(
            isAuthenticated = local.isAuthenticated,
            isPinConfigured = isPinConfigured,
            pinError = local.pinError,
            selectedUploadType = local.selectedUploadType,
            selectedFilter = local.selectedFilter,
            allPapers = papers,
            filteredPapers = filtered,
            subjects = subjects,
            batchProgress = progress,
            message = local.message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AdminUiState()
    )

    fun verifyPin(pin: String) {
        viewModelScope.launch {
            val ok = preferences.verifyAdminPin(pin)
            if (ok) {
                localState.update { it.copy(isAuthenticated = true, pinError = null) }
            } else {
                localState.update { it.copy(pinError = "Incorrect Admin PIN. Try again.") }
            }
        }
    }

    fun updateAdminPin(newPin: String) {
        val trimmed = newPin.trim()
        if (trimmed.length < 4) {
            setMessage("PIN must be at least 4 digits.")
            return
        }
        viewModelScope.launch {
            preferences.setAdminPin(trimmed)
            setMessage("Admin PIN updated securely.")
        }
    }

    fun selectUploadType(type: PaperType) {
        localState.update { it.copy(selectedUploadType = type) }
    }

    fun selectQueueFilter(filter: AdminQueueFilter) {
        localState.update { it.copy(selectedFilter = filter) }
    }

    fun enqueuePdfUpload(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val targetType = localState.value.selectedUploadType
        val request = PdfBatchAnalysisWorker.createWorkRequest(appContext, uris, targetType)
        workManager.enqueueUniqueWork(
            PdfBatchAnalysisWorker.WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
        setMessage("Queued ${uris.size} PDF${if (uris.size == 1) "" else "s"} for automatic analysis (${targetType.displayName}).")
    }

    fun saveMetadata(
        paperId: Long,
        title: String,
        year: Int?,
        subjectName: String?,
        subjectCode: String?,
        paperType: PaperType,
        boardName: String?,
        examType: String?,
        isCompletePaper: Boolean,
        publishImmediately: Boolean
    ) {
        viewModelScope.launch {
            val result = repository.updatePaperMetadata(
                paperId = paperId,
                title = title,
                year = year,
                subjectName = subjectName,
                subjectCode = subjectCode,
                paperType = paperType,
                boardName = boardName,
                examType = examType,
                isCompletePaper = isCompletePaper,
                publishImmediately = publishImmediately
            )
            setMessage(
                result.fold(
                    onSuccess = { if (publishImmediately) "Saved and published to student library." else "Metadata updated." },
                    onFailure = { err -> err.message ?: "Failed to update paper." }
                )
            )
        }
    }

    fun publishPaper(paperId: Long) {
        viewModelScope.launch {
            val result = repository.publishPaper(paperId)
            setMessage(
                result.fold(
                    onSuccess = { "Paper published to student library." },
                    onFailure = { err -> err.message ?: "Cannot publish paper." }
                )
            )
        }
    }

    fun bulkPublishReadyPapers() {
        viewModelScope.launch {
            val ready = uiState.value.allPapers.filter {
                !it.paper.isPublished &&
                    it.paper.analysisStatus == AnalysisStatus.READY_FOR_REVIEW &&
                    it.paper.subjectId != null &&
                    it.paper.year != null
            }
            var count = 0
            for (item in ready) {
                if (repository.publishPaper(item.paper.id).isSuccess) count++
            }
            setMessage("Published $count verified paper${if (count == 1) "" else "s"} to student library.")
        }
    }

    fun unpublishPaper(paperId: Long) {
        viewModelScope.launch {
            repository.unpublishPaper(paperId)
            setMessage("Paper hidden from student library.")
        }
    }

    fun replacePaperPdf(paperId: Long, newUri: Uri) {
        viewModelScope.launch {
            val result = repository.replacePaperPdf(paperId, newUri)
            setMessage(
                result.fold(
                    onSuccess = { "PDF file replaced successfully." },
                    onFailure = { err -> err.message ?: "Failed to replace PDF." }
                )
            )
        }
    }

    fun deletePaper(paperId: Long) {
        viewModelScope.launch {
            repository.deletePaper(paperId)
            setMessage("Paper and PDF file deleted.")
        }
    }

    fun addCustomSubject(name: String, code: String?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.getOrCreateSubject(name, code)
            setMessage("Subject \"$name\" added.")
        }
    }

    fun clearMessage() {
        localState.update { it.copy(message = null) }
    }

    private fun setMessage(msg: String) {
        localState.update { it.copy(message = msg) }
    }

    companion object {
        fun factory(
            context: Context,
            repository: PaperRepository,
            preferences: AppPreferences
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AdminViewModel(context.applicationContext, repository, preferences) as T
            }
        }
    }
}
