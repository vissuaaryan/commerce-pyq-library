package com.commercepyq.library.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.local.entity.PaperWithSubject
import com.commercepyq.library.data.local.entity.SubjectWithCount
import com.commercepyq.library.data.repository.PaperRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DashboardUiState(
    val pyqCount: Int = 0,
    val modelPaperCount: Int = 0,
    val guessPaperCount: Int = 0,
    val availablePyqSubjects: List<SubjectWithCount> = emptyList(),
    val recentlyAdded: List<PaperWithSubject> = emptyList()
)

class DashboardViewModel(repository: PaperRepository) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.observePublishedCount(PaperType.PYQ),
        repository.observePublishedCount(PaperType.MODEL_PAPER),
        repository.observePublishedCount(PaperType.GUESS_PAPER),
        repository.observeAvailableSubjects(PaperType.PYQ),
        repository.observeRecentlyAdded(limit = 8)
    ) { pyqCount, modelCount, guessCount, subjects, recent ->
        DashboardUiState(
            pyqCount = pyqCount,
            modelPaperCount = modelCount,
            guessPaperCount = guessCount,
            availablePyqSubjects = subjects,
            recentlyAdded = recent
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    companion object {
        fun factory(repository: PaperRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return DashboardViewModel(repository) as T
                }
            }
    }
}
