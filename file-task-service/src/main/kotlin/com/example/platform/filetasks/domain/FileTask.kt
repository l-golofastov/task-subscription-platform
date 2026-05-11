package com.example.platform.filetasks.domain

import java.time.Instant
import java.util.UUID

data class FileTask(
    val id: UUID,
    val type: String,
    val fileName: String,
    val filePath: String?,
    val contentType: String?,
    val sizeBytes: Long?,
    val priority: Int,
    val status: TaskStatus,
    val metadata: Map<String, String>,
    val result: Map<String, String>?,
    val lastError: String?,
    val attemptCount: Int,
    val createdAt: Instant,
    val updatedAt: Instant,
    val availableAt: Instant,
    val startedAt: Instant?,
    val completedAt: Instant?,
    val version: Long,
) {
    val terminal: Boolean
        get() = status == TaskStatus.COMPLETED ||
            status == TaskStatus.FAILED ||
            status == TaskStatus.CANCELLED
}
