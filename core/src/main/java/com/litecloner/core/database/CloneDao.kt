package com.litecloner.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.litecloner.core.model.CloneMode
import com.litecloner.core.model.CloneRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface CloneDao {
    @Query("SELECT * FROM clones ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<CloneRecord>>

    @Query("SELECT * FROM clones WHERE mode = :mode ORDER BY updatedAtEpochMs DESC")
    fun observeByMode(mode: CloneMode): Flow<List<CloneRecord>>

    @Query("SELECT * FROM clones WHERE cloneId = :cloneId LIMIT 1")
    suspend fun getById(cloneId: String): CloneRecord?

    @Query("SELECT COUNT(*) FROM clones WHERE originalPackageName = :packageName")
    suspend fun countForPackage(packageName: String): Int

    @Query("SELECT COUNT(*) FROM clones WHERE originalPackageName = :packageName AND mode = :mode")
    suspend fun countForPackageAndMode(packageName: String, mode: CloneMode): Int

    @Query("SELECT COALESCE(MAX(instanceIndex), 0) FROM clones WHERE originalPackageName = :packageName")
    suspend fun maxInstanceIndex(packageName: String): Int

    @Query("SELECT originalPackageName, COUNT(*) as cloneCount FROM clones GROUP BY originalPackageName")
    fun observeCloneCounts(): Flow<List<PackageCloneCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: CloneRecord)

    @Update
    suspend fun update(record: CloneRecord)

    @Query("DELETE FROM clones WHERE cloneId = :cloneId")
    suspend fun deleteById(cloneId: String)
}

data class PackageCloneCount(
    val originalPackageName: String,
    val cloneCount: Int
)
