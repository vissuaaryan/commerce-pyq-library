package com.commercepyq.library.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.local.entity.PaperWithSubject
import com.commercepyq.library.data.local.entity.SubjectWithCount
import com.commercepyq.library.data.local.entity.YearWithCount
import com.commercepyq.library.data.repository.PaperRepository
import kotlinx.coroutines.flow.Flow

class LibraryViewModel(private val repository: PaperRepository) : ViewModel() {

    fun observeSubjects(paperType: PaperType): Flow<List<SubjectWithCount>> =
        repository.observeAvailableSubjects(paperType)

    fun observeYears(paperType: PaperType, subjectId: Long): Flow<List<YearWithCount>> =
        repository.observeAvailableYears(paperType, subjectId)

    fun observePapers(
        paperType: PaperType,
        subjectId: Long,
        year: Int
    ): Flow<List<PaperWithSubject>> =
        repository.observePublishedPapers(paperType, subjectId, year)

    companion object {
        fun factory(repository: PaperRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LibraryViewModel(repository) as T
                }
            }
    }
}
