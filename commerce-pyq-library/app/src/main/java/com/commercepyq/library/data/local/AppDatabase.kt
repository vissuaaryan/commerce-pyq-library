package com.commercepyq.library.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.commercepyq.library.data.local.dao.PaperDao
import com.commercepyq.library.data.local.dao.SubjectDao
import com.commercepyq.library.data.local.entity.PaperEntity
import com.commercepyq.library.data.local.entity.SubjectEntity

@Database(
    entities = [SubjectEntity::class, PaperEntity::class],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun paperDao(): PaperDao

    companion object {
        private const val DB_NAME = "commerce_pyq_library.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
