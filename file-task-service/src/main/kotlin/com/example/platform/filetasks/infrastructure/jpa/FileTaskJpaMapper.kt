package com.example.platform.filetasks.infrastructure.jpa

import com.example.platform.filetasks.domain.FileTask
import com.example.platform.filetasks.domain.TaskEvent
import com.example.platform.filetasks.domain.TaskEventDraft
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID

private val stringMapType = object : TypeReference<Map<String, String>>() {}

fun FileTaskEntity.toDomain(objectMapper: ObjectMapper): FileTask =
    FileTask(
        id = id,
        type = type,
        fileName = fileName,
        filePath = filePath,
        contentType = contentType,
        sizeBytes = sizeBytes,
        priority = priority,
        status = status,
        metadata = objectMapper.readStringMap(metadataJson),
        result = resultJson?.let { objectMapper.readStringMap(it) },
        lastError = lastError,
        attemptCount = attemptCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
        availableAt = availableAt,
        startedAt = startedAt,
        completedAt = completedAt,
        version = version,
    )

fun FileTask.toEntity(objectMapper: ObjectMapper): FileTaskEntity =
    FileTaskEntity(
        id = id,
        type = type,
        fileName = fileName,
        filePath = filePath,
        contentType = contentType,
        sizeBytes = sizeBytes,
        priority = priority,
        status = status,
        metadataJson = objectMapper.writeValueAsString(metadata),
        resultJson = result?.let { objectMapper.writeValueAsString(it) },
        lastError = lastError,
        attemptCount = attemptCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
        availableAt = availableAt,
        startedAt = startedAt,
        completedAt = completedAt,
        version = version,
    )

fun FileTaskEntity.applyDomain(task: FileTask, objectMapper: ObjectMapper) {
    type = task.type
    fileName = task.fileName
    filePath = task.filePath
    contentType = task.contentType
    sizeBytes = task.sizeBytes
    priority = task.priority
    status = task.status
    metadataJson = objectMapper.writeValueAsString(task.metadata)
    resultJson = task.result?.let { objectMapper.writeValueAsString(it) }
    lastError = task.lastError
    attemptCount = task.attemptCount
    createdAt = task.createdAt
    updatedAt = task.updatedAt
    availableAt = task.availableAt
    startedAt = task.startedAt
    completedAt = task.completedAt
}

fun TaskEventEntity.toDomain(objectMapper: ObjectMapper): TaskEvent =
    TaskEvent(
        id = id,
        taskId = taskId,
        type = type,
        message = message,
        details = objectMapper.readStringMap(detailsJson),
        createdAt = createdAt,
    )

fun TaskEventDraft.toEntity(taskId: UUID, now: Instant, objectMapper: ObjectMapper): TaskEventEntity =
    TaskEventEntity(
        id = UUID.randomUUID(),
        taskId = taskId,
        type = type,
        message = message,
        detailsJson = objectMapper.writeValueAsString(details),
        createdAt = now,
    )

private fun ObjectMapper.readStringMap(json: String): Map<String, String> =
    if (json.isBlank()) {
        emptyMap()
    } else {
        readValue(json, stringMapType)
    }
