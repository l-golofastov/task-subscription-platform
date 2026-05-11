package com.example.platform.filetasks.application

import com.example.platform.common.error.ConflictException
import com.example.platform.common.error.NotFoundException
import com.example.platform.filetasks.config.FileTaskProcessingProperties
import com.example.platform.filetasks.domain.FileTask
import com.example.platform.filetasks.domain.TaskEvent
import com.example.platform.filetasks.domain.TaskEventDraft
import com.example.platform.filetasks.domain.TaskEventType
import com.example.platform.filetasks.domain.TaskPage
import com.example.platform.filetasks.domain.TaskProcessingResult
import com.example.platform.filetasks.domain.TaskSearchCriteria
import com.example.platform.filetasks.domain.TaskStatus
import com.example.platform.filetasks.domain.port.FileTaskStore
import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.Timer
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

@Service
class FileTaskService(
    private val store: FileTaskStore,
    private val clock: Clock,
    private val properties: FileTaskProcessingProperties,
    private val meterRegistry: MeterRegistry,
) {
    fun create(command: CreateTaskCommand): FileTask {
        val now = clock.instant()
        val task = FileTask(
            id = UUID.randomUUID(),
            type = command.type.trim(),
            fileName = command.fileName.trim(),
            filePath = command.filePath?.trim()?.takeIf { it.isNotEmpty() },
            contentType = command.contentType?.trim()?.takeIf { it.isNotEmpty() },
            sizeBytes = command.sizeBytes,
            priority = command.priority,
            status = TaskStatus.QUEUED,
            metadata = command.metadata,
            result = null,
            lastError = null,
            attemptCount = 0,
            createdAt = now,
            updatedAt = now,
            availableAt = now,
            startedAt = null,
            completedAt = null,
            version = 0,
        )
        return store.create(
            task = task,
            event = TaskEventDraft(
                type = TaskEventType.TASK_CREATED,
                message = "Task was created",
                details = mapOf("status" to TaskStatus.QUEUED.name),
            ),
        )
    }

    fun get(id: UUID): FileTask =
        store.findById(id) ?: throw NotFoundException("File task", id)

    fun search(criteria: TaskSearchCriteria): TaskPage<FileTask> {
        if (criteria.createdFrom != null && criteria.createdTo != null && criteria.createdFrom > criteria.createdTo) {
            throw IllegalArgumentException("createdFrom must be before or equal to createdTo")
        }
        return store.search(criteria)
    }

    fun cancel(id: UUID): FileTask {
        val current = get(id)
        if (current.status != TaskStatus.QUEUED && current.status != TaskStatus.PROCESSING) {
            throw ConflictException("Only queued or processing tasks can be cancelled")
        }

        val now = clock.instant()
        val updated = current.copy(
            status = TaskStatus.CANCELLED,
            updatedAt = now,
            completedAt = now,
            lastError = if (current.status == TaskStatus.PROCESSING) {
                "Processing was cancelled by user"
            } else {
                current.lastError
            },
        )
        return store.save(
            task = updated,
            previousStatus = current.status,
            reason = "Cancelled by user",
            event = TaskEventDraft(
                type = TaskEventType.TASK_CANCELLED,
                message = "Task was cancelled by user",
                details = mapOf("previousStatus" to current.status.name),
            ),
        )
    }

    fun retry(id: UUID): FileTask {
        val current = get(id)
        if (current.status != TaskStatus.FAILED) {
            throw ConflictException("Only failed tasks can be retried")
        }

        val now = clock.instant()
        val updated = current.copy(
            status = TaskStatus.QUEUED,
            updatedAt = now,
            availableAt = now,
            startedAt = null,
            completedAt = null,
            lastError = null,
            result = null,
        )
        return store.save(
            task = updated,
            previousStatus = current.status,
            reason = "Manual retry requested",
            event = TaskEventDraft(
                type = TaskEventType.TASK_RETRY_SCHEDULED,
                message = "Manual retry was scheduled",
                details = mapOf("previousStatus" to current.status.name),
            ),
        )
    }

    fun events(id: UUID): List<TaskEvent> {
        get(id)
        return store.findEvents(id)
    }

    fun claimNextQueued(limit: Int): List<FileTask> {
        val actualLimit = limit.coerceIn(1, properties.batchSize)
        return store.claimNextQueued(clock.instant(), actualLimit)
    }

    fun completeProcessing(id: UUID, result: TaskProcessingResult): FileTask? {
        val current = store.findById(id) ?: return null
        if (current.status != TaskStatus.PROCESSING) {
            store.appendEvent(
                taskId = id,
                event = TaskEventDraft(
                    type = TaskEventType.TASK_IGNORED,
                    message = "Completion was ignored because task is not processing",
                    details = mapOf("currentStatus" to current.status.name),
                ),
                now = clock.instant(),
            )
            return current
        }

        val now = clock.instant()
        val updated = current.copy(
            status = TaskStatus.COMPLETED,
            updatedAt = now,
            completedAt = now,
            result = result.values,
            lastError = null,
        )
        val saved = store.save(
            task = updated,
            previousStatus = current.status,
            reason = "Processing completed",
            event = TaskEventDraft(
                type = TaskEventType.TASK_COMPLETED,
                message = "Task processing completed",
                details = result.values,
            ),
        )
        recordProcessingMetrics(current, now, "completed")
        return saved
    }

    fun failProcessing(id: UUID, throwable: Throwable): FileTask? {
        val current = store.findById(id) ?: return null
        if (current.status != TaskStatus.PROCESSING) {
            store.appendEvent(
                taskId = id,
                event = TaskEventDraft(
                    type = TaskEventType.TASK_IGNORED,
                    message = "Failure was ignored because task is not processing",
                    details = mapOf("currentStatus" to current.status.name),
                ),
                now = clock.instant(),
            )
            return current
        }

        val now = clock.instant()
        val errorMessage = throwable.message ?: throwable::class.simpleName ?: "Processing failed"
        val retryAllowed = current.attemptCount < properties.maxAttempts
        val updated = if (retryAllowed) {
            current.copy(
                status = TaskStatus.QUEUED,
                updatedAt = now,
                availableAt = now.plus(properties.retryDelay),
                startedAt = null,
                lastError = errorMessage,
            )
        } else {
            current.copy(
                status = TaskStatus.FAILED,
                updatedAt = now,
                completedAt = now,
                lastError = errorMessage,
            )
        }
        val saved = store.save(
            task = updated,
            previousStatus = current.status,
            reason = if (retryAllowed) "Automatic retry scheduled" else "Processing failed",
            event = if (retryAllowed) {
                TaskEventDraft(
                    type = TaskEventType.TASK_RETRY_SCHEDULED,
                    message = "Task failed and was scheduled for retry",
                    details = mapOf(
                        "attempt" to current.attemptCount.toString(),
                        "maxAttempts" to properties.maxAttempts.toString(),
                        "error" to errorMessage,
                    ),
                )
            } else {
                TaskEventDraft(
                    type = TaskEventType.TASK_FAILED,
                    message = "Task processing failed",
                    details = mapOf(
                        "attempt" to current.attemptCount.toString(),
                        "maxAttempts" to properties.maxAttempts.toString(),
                        "error" to errorMessage,
                    ),
                )
            },
        )
        recordProcessingMetrics(current, now, if (retryAllowed) "retry_scheduled" else "failed")
        return saved
    }

    fun interruptProcessing(id: UUID, reason: String): FileTask? {
        val current = store.findById(id) ?: return null
        if (current.status != TaskStatus.PROCESSING) {
            return current
        }

        val now = clock.instant()
        val updated = current.copy(
            status = TaskStatus.QUEUED,
            updatedAt = now,
            availableAt = now,
            startedAt = null,
            lastError = reason,
        )
        return store.save(
            task = updated,
            previousStatus = current.status,
            reason = "Processing interrupted",
            event = TaskEventDraft(
                type = TaskEventType.TASK_INTERRUPTED,
                message = reason,
                details = mapOf("previousStatus" to current.status.name),
            ),
        )
    }

    fun recoverStaleProcessing(): Int {
        val now = clock.instant()
        return store.recoverStaleProcessing(
            cutoff = now.minus(properties.staleTimeout),
            now = now,
            maxAttempts = properties.maxAttempts,
        )
    }

    private fun recordProcessingMetrics(task: FileTask, finishedAt: Instant, outcome: String) {
        val startedAt = task.startedAt ?: task.updatedAt
        val duration = Duration.between(startedAt, finishedAt).coerceAtLeast(Duration.ZERO)
        Timer.builder("file_task.processing.duration")
            .description("Task processing duration")
            .tag("type", task.type)
            .tag("outcome", outcome)
            .register(meterRegistry)
            .record(duration)

        Counter.builder("file_task.processed.total")
            .description("Processed file task attempts")
            .tag("type", task.type)
            .tag("outcome", outcome)
            .register(meterRegistry)
            .increment()
    }
}
