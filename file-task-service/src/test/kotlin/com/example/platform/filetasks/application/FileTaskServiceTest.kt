package com.example.platform.filetasks.application

import com.example.platform.common.error.ConflictException
import com.example.platform.filetasks.config.FileTaskProcessingProperties
import com.example.platform.filetasks.domain.FileTask
import com.example.platform.filetasks.domain.TaskEvent
import com.example.platform.filetasks.domain.TaskEventDraft
import com.example.platform.filetasks.domain.TaskPage
import com.example.platform.filetasks.domain.TaskProcessingResult
import com.example.platform.filetasks.domain.TaskSearchCriteria
import com.example.platform.filetasks.domain.TaskStatus
import com.example.platform.filetasks.domain.port.FileTaskStore
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

class FileTaskServiceTest {
    private val clock = MutableClock(Instant.parse("2026-01-01T00:00:00Z"))
    private val store = InMemoryFileTaskStore()
    private val service = FileTaskService(
        store = store,
        clock = clock,
        properties = FileTaskProcessingProperties(maxAttempts = 2, retryDelay = Duration.ofSeconds(1)),
        meterRegistry = SimpleMeterRegistry(),
    )

    @Test
    fun `creates queued task and cancels it`() {
        val task = service.create(command())

        assertThat(task.status).isEqualTo(TaskStatus.QUEUED)
        assertThat(task.attemptCount).isZero()

        val cancelled = service.cancel(task.id)

        assertThat(cancelled.status).isEqualTo(TaskStatus.CANCELLED)
        assertThat(cancelled.completedAt).isEqualTo(clock.instant())
        assertThat(store.eventsOf(task.id).map { it.type.name })
            .contains("TASK_CREATED", "TASK_CANCELLED")
    }

    @Test
    fun `schedules retry before max attempts and fails after retry limit`() {
        val created = service.create(command(metadata = mapOf("forceFailure" to "true")))

        val firstAttempt = service.claimNextQueued(1).single()
        assertThat(firstAttempt.status).isEqualTo(TaskStatus.PROCESSING)
        assertThat(firstAttempt.attemptCount).isEqualTo(1)

        val queuedAgain = service.failProcessing(created.id, IllegalStateException("boom"))
        assertThat(queuedAgain?.status).isEqualTo(TaskStatus.QUEUED)
        assertThat(queuedAgain?.availableAt).isEqualTo(clock.instant().plusSeconds(1))
        assertThat(queuedAgain?.lastError).isEqualTo("boom")
        assertThat(service.claimNextQueued(1)).isEmpty()

        clock.advance(Duration.ofSeconds(1))
        val secondAttempt = service.claimNextQueued(1).single()
        assertThat(secondAttempt.attemptCount).isEqualTo(2)

        val failed = service.failProcessing(created.id, IllegalStateException("boom again"))
        assertThat(failed?.status).isEqualTo(TaskStatus.FAILED)
        assertThat(failed?.lastError).isEqualTo("boom again")
        assertThat(failed?.completedAt).isEqualTo(clock.instant())
    }

    @Test
    fun `manual retry is allowed only for failed task`() {
        val created = service.create(command())

        assertThatThrownBy { service.retry(created.id) }
            .isInstanceOf(ConflictException::class.java)
            .hasMessageContaining("Only failed tasks can be retried")

        val processing = service.claimNextQueued(1).single()
        val failed = store.save(
            task = processing.copy(status = TaskStatus.FAILED, completedAt = clock.instant()),
            previousStatus = processing.status,
            reason = "test",
            event = null,
        )

        val retried = service.retry(failed.id)

        assertThat(retried.status).isEqualTo(TaskStatus.QUEUED)
        assertThat(retried.completedAt).isNull()
        assertThat(retried.lastError).isNull()
    }

    @Test
    fun `completion is ignored after task was cancelled`() {
        val created = service.create(command())
        service.claimNextQueued(1).single()
        service.cancel(created.id)

        val completed = service.completeProcessing(
            id = created.id,
            result = TaskProcessingResult(mapOf("status" to "processed")),
        )

        assertThat(completed?.status).isEqualTo(TaskStatus.CANCELLED)
        assertThat(store.findById(created.id)?.status).isEqualTo(TaskStatus.CANCELLED)
    }

    private fun command(metadata: Map<String, String> = emptyMap()): CreateTaskCommand =
        CreateTaskCommand(
            type = "OCR",
            fileName = "document.pdf",
            filePath = "/files/document.pdf",
            contentType = "application/pdf",
            sizeBytes = 1024,
            priority = 10,
            metadata = metadata,
        )
}

private class MutableClock(
    private var currentInstant: Instant,
    private val zone: ZoneId = ZoneOffset.UTC,
) : Clock() {
    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock =
        MutableClock(currentInstant, zone)

    override fun instant(): Instant = currentInstant

    fun advance(duration: Duration) {
        currentInstant = currentInstant.plus(duration)
    }
}

private class InMemoryFileTaskStore : FileTaskStore {
    private val tasks = linkedMapOf<UUID, FileTask>()
    private val events = linkedMapOf<UUID, MutableList<TaskEvent>>()

    override fun create(task: FileTask, event: TaskEventDraft): FileTask {
        tasks[task.id] = task
        appendEvent(task.id, event, task.createdAt)
        return task
    }

    override fun findById(id: UUID): FileTask? = tasks[id]

    override fun search(criteria: TaskSearchCriteria): TaskPage<FileTask> {
        val content = tasks.values.filter {
            (criteria.status == null || it.status == criteria.status) &&
                (criteria.type == null || it.type == criteria.type) &&
                (criteria.createdFrom == null || !it.createdAt.isBefore(criteria.createdFrom)) &&
                (criteria.createdTo == null || !it.createdAt.isAfter(criteria.createdTo))
        }
        return TaskPage(
            content = content,
            page = criteria.page,
            size = criteria.size,
            totalElements = content.size.toLong(),
            totalPages = if (content.isEmpty()) 0 else 1,
        )
    }

    override fun claimNextQueued(now: Instant, limit: Int): List<FileTask> {
        val claimed = tasks.values
            .filter { it.status == TaskStatus.QUEUED && !it.availableAt.isAfter(now) }
            .sortedWith(compareByDescending<FileTask> { it.priority }.thenBy { it.createdAt })
            .take(limit)
            .map {
                it.copy(
                    status = TaskStatus.PROCESSING,
                    startedAt = now,
                    updatedAt = now,
                    attemptCount = it.attemptCount + 1,
                )
            }
        claimed.forEach { tasks[it.id] = it }
        return claimed
    }

    override fun save(
        task: FileTask,
        previousStatus: TaskStatus?,
        reason: String,
        event: TaskEventDraft?,
    ): FileTask {
        tasks[task.id] = task
        if (event != null) {
            appendEvent(task.id, event, task.updatedAt)
        }
        return task
    }

    override fun appendEvent(taskId: UUID, event: TaskEventDraft, now: Instant): TaskEvent {
        val saved = TaskEvent(
            id = UUID.randomUUID(),
            taskId = taskId,
            type = event.type,
            message = event.message,
            details = event.details,
            createdAt = now,
        )
        events.computeIfAbsent(taskId) { mutableListOf() }.add(saved)
        return saved
    }

    override fun findEvents(taskId: UUID): List<TaskEvent> = eventsOf(taskId)

    override fun recoverStaleProcessing(cutoff: Instant, now: Instant, maxAttempts: Int): Int = 0

    fun eventsOf(taskId: UUID): List<TaskEvent> = events[taskId].orEmpty()
}
