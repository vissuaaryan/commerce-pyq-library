package com.commercepyq.library.data.local

import androidx.room.TypeConverter
import com.commercepyq.library.data.local.entity.AnalysisStatus
import com.commercepyq.library.data.local.entity.PaperType

class Converters {
    @TypeConverter
    fun fromPaperType(value: PaperType): String = value.name

    @TypeConverter
    fun toPaperType(value: String): PaperType = PaperType.fromNameOrDefault(value)

    @TypeConverter
    fun fromAnalysisStatus(value: AnalysisStatus): String = value.name

    @TypeConverter
    fun toAnalysisStatus(value: String): AnalysisStatus = AnalysisStatus.fromNameOrDefault(value)
}
