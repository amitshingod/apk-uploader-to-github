package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "upload_history")
data class UploadHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val repoOwner: String,
    val repoName: String,
    val branch: String,
    val repoPath: String,
    val fileSizeBytes: Long,
    val packageName: String? = null,
    val versionName: String? = null,
    val commitMessage: String,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String, // "SUCCESS", "UPDATED", or "FAILED"
    val htmlUrl: String? = null,
    val commitSha: String? = null,
    val errorSummary: String? = null,
)
