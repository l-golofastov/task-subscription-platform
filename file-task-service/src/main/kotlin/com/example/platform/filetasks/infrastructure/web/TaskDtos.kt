package com.example.platform.filetasks.infrastructure.web

import com.example.platform.filetasks.application.CreateTaskCommand
import com.example.platform.filetasks.application.ProcessingStatus
import com.example.platform.filetasks.domain.FileTask
import com.example.platform.filetasks.domain.TaskEvent
import com.example.platform.filetasks.domain.TaskEventType
import com.example.platform.filetasks.domain.TaskStatus
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.PositiveOrZero
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class CreateTaskRequest(
    @field:NotBlank
    @field:Size(max = 64)
    val type: String,

    @field:NotBlank
    @field:Size(max = 255)
    val fileName: String,

    @field:Size(max = 2048)
    val filePath: String? = null,

    @field:Size(max = 120)
    val contentType: String? = null,

    @field:PositiveOrZero
    val sizeBytes: Long? = null,

    @field:Min(0)
    @field:Max(1000)
    val priority: Int = 0,

    val metadata: Map<String, String> = emptyMap(),
) {
    fun toCommand(): CreateTaskCommand =
        CreateTaskCommand(
            type = type,
            fileName = fileName,
            filePath = filePath,
            contentType = contentType,
            sizeBytes = sizeBytes,
            priority = priority,
            metadata = metadata,
        )
}

data class TaskResponse(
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
)

data class TaskEventResponse(
    val id: UUID,
    val taskId: UUID,
    val type: TaskEventType,
    val message: String,
    val details: Map<String, String>,
    val createdAt: Instant,
)

data class ProcessingStatusResponse(
    val started: Boolean,
    val running: Boolean,
    val activeTasks: Int,
    val maxConcurrency: Int,
)

fun FileTask.toResponse(): TaskResponse =
    TaskResponse(
        id = id,
        type = type,
        fileName = fileName,
        filePath = filePath,
        contentType = contentType,
        sizeBytes = sizeBytes,
        priority = priority,
        status = status,
        metadata = metadata,
        result = result,
        lastError = lastError,
        attemptCount = attemptCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
        availableAt = availableAt,
        startedAt = startedAt,
        completedAt = completedAt,
    )

fun TaskEvent.toResponse(): TaskEventResponse =
    TaskEventResponse(
        id = id,
        taskId = taskId,
        type = type,
        message = message,
        details = details,
        createdAt = createdAt,
    )

fun ProcessingStatus.toResponse(): ProcessingStatusResponse =
    ProcessingStatusResponse(
        started = started,
        running = running,
        activeTasks = activeTasks,
        maxConcurrency = maxConcurrency,
    )
