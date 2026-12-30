package com.litecloner.core.database

import androidx.room.TypeConverter
import com.litecloner.core.model.CloneMode
import com.litecloner.core.model.CloneStatus

class LiteClonerConverters {
    @TypeConverter
    fun fromCloneMode(value: CloneMode?): String? = value?.name

    @TypeConverter
    fun toCloneMode(value: String?): CloneMode? = value?.let { CloneMode.valueOf(it) }

    @TypeConverter
    fun fromCloneStatus(value: CloneStatus?): String? = value?.name

    @TypeConverter
    fun toCloneStatus(value: String?): CloneStatus? = value?.let { CloneStatus.valueOf(it) }
}
