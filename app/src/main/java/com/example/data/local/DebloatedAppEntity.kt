package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "debloated_apps")
data class DebloatedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val safetyLevel: String,
    val sizeBytes: Long,
    val method: String,
    val debloatedAtMillis: Long = System.currentTimeMillis(),
    val adbRestoreCommand: String,
    val note: String = "",
    val isRestored: Boolean = false
)
