package com.commercepyq.library.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.commercepyq.library.data.local.entity.PaperEntity
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.local.entity.PaperWithSubject
import com.commercepyq.library.data.local.entity.YearWithCount
import kotlinx.coroutines.flow.Flow

@Dao
interface PaperDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(paper: PaperEntity): Long

    @Update
    suspend fun update(paper: PaperEntity)

    @Delete
    suspend fun delete(paper: PaperEntity)

    @Query("SELECT * FROM papers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PaperEntity?

    @Transaction
    @Query("SELECT * FROM papers WHERE id = :id LIMIT 1")
    fun observePaperWithSubject(id: Long): Flow<PaperWithSubject?>

    @Query("SELECT * FROM papers WHERE file_hash = :fileHash LIMIT 1")
    suspend fun findByFileHash(fileHash: String): PaperEntity?

    @Transaction
    @Query("SELECT * FROM papers ORDER BY upload_date DESC")
    fun observeAllPapersForAdmin(): Flow<List<PaperWithSubject>>

    @Transaction
    @Query("SELECT * FROM papers WHERE is_published = 1 ORDER BY upload_date DESC LIMIT :limit")
    fun observeRecentlyAddedPublished(limit: Int = 10): Flow<List<PaperWithSubject>>

    @Transaction
    @Query("SELECT * FROM papers WHERE is_published = 1 ORDER BY year DESC, upload_date DESC")
    fun observeAllPublishedPapers(): Flow<List<PaperWithSubject>>

    @Query("SELECT COUNT(*) FROM papers WHERE is_published = 1 AND paper_type = :paperType")
    fun observePublishedCountByType(paperType: PaperType): Flow<Int>

    /**
     * Dynamically lists available years for a given paperType and subjectId.
     * Never hardcodes years; returns newest first.
     */
    @Query(
        """
        SELECT year, COUNT(*) AS paper_count
        FROM papers
        WHERE is_published = 1
          AND paper_type = :paperType
          AND subject_id = :subjectId
          AND year IS NOT NULL
        GROUP BY year
        ORDER BY year DESC
        """
    )
    fun observeAvailableYears(paperType: PaperType, subjectId: Long): Flow<List<YearWithCount>>

    /**
     * Dynamically lists all distinct published years across the entire library for search filters.
     */
    @Query(
        """
        SELECT DISTINCT year
        FROM papers
        WHERE is_published = 1 AND year IS NOT NULL
        ORDER BY year DESC
        """
    )
    fun observeAllPublishedYears(): Flow<List<Int>>

    /**
     * Lists published papers for a specific PaperType -> Subject -> Year.
     * Supports multiple papers for the same year and subject without language division.
     */
    @Transaction
    @Query(
        """
        SELECT * FROM papers
        WHERE is_published = 1
          AND paper_type = :paperType
          AND subject_id = :subjectId
          AND year = :year
        ORDER BY title ASC, upload_date DESC
        """
    )
    fun observePublishedPapersForSelection(
        paperType: PaperType,
        subjectId: Long,
        year: Int
    ): Flow<List<PaperWithSubject>>

    @Query("UPDATE papers SET last_read_page = :page WHERE id = :paperId")
    suspend fun updateLastReadPage(paperId: Long, page: Int)
}
