package com.example.platform.filetasks.domain

import java.time.Instant
import java.util.UUID

data class TaskEvent(
    val id: UUID,
    val taskId: UUID,
    val type: TaskEventType,
    val message: String,
    val details: Map<String, String>,
    val createdAt: Instant,
)

data class TaskEventDraft(
    val type: TaskEventType,
    val message: String,
    val details: Map<String, String> = emptyMap(),
)
