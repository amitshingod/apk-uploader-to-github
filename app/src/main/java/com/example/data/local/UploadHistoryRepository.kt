package com.example.data.local

import kotlinx.coroutines.flow.Flow

class UploadHistoryRepository(private val dao: UploadHistoryDao) {
    val allHistory: Flow<List<UploadHistoryEntity>> = dao.getAllHistory()

    suspend fun recordUpload(entry: UploadHistoryEntity): Long = dao.insert(entry)

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()
}
