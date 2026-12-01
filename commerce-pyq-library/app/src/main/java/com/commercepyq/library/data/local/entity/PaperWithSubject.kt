package com.commercepyq.library.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Relation

data class PaperWithSubject(
    @Embedded
    val paper: PaperEntity,
    @Relation(
        parentColumn = "subject_id",
        entityColumn = "id"
    )
    val subject: SubjectEntity?
)

data class SubjectWithCount(
    val id: Long,
    @ColumnInfo(name = "subject_name")
    val subjectName: String,
    @ColumnInfo(name = "subject_code")
    val subjectCode: String?,
    @ColumnInfo(name = "paper_count")
    val paperCount: Int
)

data class YearWithCount(
    val year: Int,
    @ColumnInfo(name = "paper_count")
    val paperCount: Int
)

data class LanguageWithCount(
    val language: String,
    @ColumnInfo(name = "paper_count")
    val paperCount: Int
)
