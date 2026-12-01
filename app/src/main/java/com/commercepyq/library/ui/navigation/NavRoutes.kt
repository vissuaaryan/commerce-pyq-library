package com.commercepyq.library.ui.navigation

import android.net.Uri
import com.commercepyq.library.data.local.entity.PaperType

object NavRoutes {
    const val DASHBOARD = "dashboard"
    const val SEARCH = "search"
    const val ADMIN = "admin"
    const val LIBRARY_SUBJECTS = "library/{paperType}"
    const val LIBRARY_YEARS = "library/{paperType}/subject/{subjectId}/{subjectName}"
    const val LIBRARY_PAPERS = "library/{paperType}/subject/{subjectId}/{subjectName}/year/{year}"
    const val PDF_VIEWER = "viewer/{paperId}"

    fun librarySubjects(paperType: PaperType): String = "library/${paperType.name}"

    fun libraryYears(paperType: PaperType, subjectId: Long, subjectName: String): String =
        "library/${paperType.name}/subject/$subjectId/${Uri.encode(subjectName)}"

    fun libraryPapers(
        paperType: PaperType,
        subjectId: Long,
        subjectName: String,
        year: Int
    ): String =
        "library/${paperType.name}/subject/$subjectId/${Uri.encode(subjectName)}/year/$year"

    fun pdfViewer(paperId: Long): String = "viewer/$paperId"
}
