package com.commercepyq.library.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.local.entity.PaperWithSubject
import com.commercepyq.library.data.local.entity.SubjectWithCount
import com.commercepyq.library.data.repository.PaperRepository
import com.commercepyq.library.pdf.SearchQueryParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SearchFilterState(
    val query: String = "",
    val selectedType: PaperType? = null,
    val selectedSubjectId: Long? = null,
    val selectedYear: Int? = null
)

data class SearchUiState(
    val filters: SearchFilterState = SearchFilterState(),
    val results: List<PaperWithSubject> = emptyList(),
    val availableSubjects: List<SubjectWithCount> = emptyList(),
    val availableYears: List<Int> = emptyList()
)

class SearchViewModel(repository: PaperRepository) : ViewModel() {

    private val filterState = MutableStateFlow(SearchFilterState())

    val uiState: StateFlow<SearchUiState> = combine(
        filterState,
        repository.observeAllPublishedPapers(),
        repository.observeAllAvailableSubjects(),
        repository.observeAllPublishedYears()
    ) { filters, allPapers, subjects, years ->
        val filtered = allPapers.filter { item ->
            SearchQueryParser.matches(
                item = item,
                rawQuery = filters.query,
                filterType = filters.selectedType,
                filterSubjectId = filters.selectedSubjectId,
                filterYear = filters.selectedYear
            )
        }
        SearchUiState(
            filters = filters,
            results = filtered,
            availableSubjects = subjects,
            availableYears = years
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SearchUiState()
    )

    fun onQueryChange(value: String) {
        filterState.value = filterState.value.copy(query = value)
    }

    fun toggleType(type: PaperType) {
        val current = filterState.value.selectedType
        filterState.value = filterState.value.copy(selectedType = if (current == type) null else type)
    }

    fun toggleSubject(subjectId: Long) {
        val current = filterState.value.selectedSubjectId
        filterState.value =
            filterState.value.copy(selectedSubjectId = if (current == subjectId) null else subjectId)
    }

    fun toggleYear(year: Int) {
        val current = filterState.value.selectedYear
        filterState.value = filterState.value.copy(selectedYear = if (current == year) null else year)
    }

    fun clearAllFilters() {
        filterState.value = SearchFilterState()
    }

    companion object {
        fun factory(repository: PaperRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SearchViewModel(repository) as T
                }
            }
    }
}
