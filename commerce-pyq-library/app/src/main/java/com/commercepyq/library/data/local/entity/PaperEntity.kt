package com.commercepyq.library.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "papers",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["subject_id"]),
        Index(value = ["file_hash"]),
        Index(value = ["paper_type", "is_published"]),
        Index(value = ["year"]),
        Index(value = ["language"])
    ]
)
data class PaperEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "year")
    val year: Int? = null,

    @ColumnInfo(name = "subject_id")
    val subjectId: Long? = null,

    @ColumnInfo(name = "language")
    val language: String = "Unknown",

    @ColumnInfo(name = "paper_type")
    val paperType: PaperType = PaperType.PYQ,

    @ColumnInfo(name = "board_name")
    val boardName: String? = null,

    @ColumnInfo(name = "exam_type")
    val examType: String? = null,

    @ColumnInfo(name = "is_complete_paper")
    val isCompletePaper: Boolean = true,

    @ColumnInfo(name = "pdf_path")
    val pdfPath: String,

    @ColumnInfo(name = "original_filename")
    val originalFilename: String,

    @ColumnInfo(name = "file_hash")
    val fileHash: String,

    @ColumnInfo(name = "upload_date")
    val uploadDate: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "analysis_status")
    val analysisStatus: AnalysisStatus = AnalysisStatus.PENDING,

    @ColumnInfo(name = "confidence_score")
    val confidenceScore: Float = 0f,

    @ColumnInfo(name = "analysis_notes")
    val analysisNotes: String? = null,

    @ColumnInfo(name = "used_ocr")
    val usedOcr: Boolean = false,

    @ColumnInfo(name = "page_count")
    val pageCount: Int = 0,

    @ColumnInfo(name = "last_read_page")
    val lastReadPage: Int = 0,

    @ColumnInfo(name = "is_published")
    val isPublished: Boolean = false
)
