package com.example.data.db

import com.example.data.model.LogCategory
import com.example.data.model.LogSeverity
import kotlinx.coroutines.flow.Flow

class LogRepository(private val logDao: LogDao) {
    val logs: Flow<List<LogEntryEntity>> = logDao.observeRecentLogs()

    suspend fun log(
        category: LogCategory,
        severity: LogSeverity,
        title: String,
        message: String
    ) {
        logDao.insertLog(
            LogEntryEntity(
                timestampMs = System.currentTimeMillis(),
                category = category.name,
                severity = severity.name,
                title = title,
                message = message
            )
        )
    }

    suspend fun clearAll() {
        logDao.clearAll()
    }
}
