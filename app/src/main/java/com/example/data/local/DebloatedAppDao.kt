package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DebloatedAppDao {
    @Query("SELECT * FROM debloated_apps ORDER BY debloatedAtMillis DESC")
    fun observeAll(): Flow<List<DebloatedAppEntity>>

    @Query("SELECT * FROM debloated_apps WHERE isRestored = 0 ORDER BY debloatedAtMillis DESC")
    fun observeActiveDebloated(): Flow<List<DebloatedAppEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DebloatedAppEntity)

    @Query("UPDATE debloated_apps SET isRestored = :restored WHERE packageName = :packageName")
    suspend fun updateRestoredStatus(packageName: String, restored: Boolean)

    @Query("DELETE FROM debloated_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("DELETE FROM debloated_apps WHERE isRestored = 1")
    suspend fun clearRestoredEntries()
}
