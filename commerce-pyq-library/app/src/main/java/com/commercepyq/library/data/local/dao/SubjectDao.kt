package com.commercepyq.library.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.local.entity.SubjectEntity
import com.commercepyq.library.data.local.entity.SubjectWithCount
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(subject: SubjectEntity): Long

    @Update
    suspend fun update(subject: SubjectEntity)

    @Query("SELECT * FROM subjects ORDER BY subject_name ASC")
    fun observeAllSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects ORDER BY subject_name ASC")
    suspend fun getAllSubjects(): List<SubjectEntity>

    @Query("SELECT * FROM subjects WHERE LOWER(subject_name) = LOWER(:name) LIMIT 1")
    suspend fun findByName(name: String): SubjectEntity?

    @Query("SELECT * FROM subjects WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SubjectEntity?

    /**
     * Dynamically returns ONLY subjects that have at least one published paper
     * for the given PaperType (PYQ, MODEL_PAPER, or GUESS_PAPER).
     */
    @Query(
        """
        SELECT s.id, s.subject_name, s.subject_code, COUNT(p.id) AS paper_count
        FROM subjects s
        INNER JOIN papers p ON p.subject_id = s.id
        WHERE p.is_published = 1 AND p.paper_type = :paperType
        GROUP BY s.id
        HAVING COUNT(p.id) > 0
        ORDER BY s.subject_name ASC
        """
    )
    fun observeAvailableSubjectsByType(paperType: PaperType): Flow<List<SubjectWithCount>>

    /**
     * Dynamically returns ONLY subjects that have at least one published paper across all categories.
     */
    @Query(
        """
        SELECT s.id, s.subject_name, s.subject_code, COUNT(p.id) AS paper_count
        FROM subjects s
        INNER JOIN papers p ON p.subject_id = s.id
        WHERE p.is_published = 1
        GROUP BY s.id
        HAVING COUNT(p.id) > 0
        ORDER BY s.subject_name ASC
        """
    )
    fun observeAllAvailableSubjects(): Flow<List<SubjectWithCount>>
}
