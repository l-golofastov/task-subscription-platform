package com.example.platform.filetasks.infrastructure.jpa

import com.example.platform.filetasks.domain.FileTask
import com.example.platform.filetasks.domain.SortDirection
import com.example.platform.filetasks.domain.TaskEvent
import com.example.platform.filetasks.domain.TaskEventDraft
import com.example.platform.filetasks.domain.TaskEventType
import com.example.platform.filetasks.domain.TaskPage
import com.example.platform.filetasks.domain.TaskSearchCriteria
import com.example.platform.filetasks.domain.TaskSortField
import com.example.platform.filetasks.domain.TaskStatus
import com.example.platform.filetasks.domain.port.FileTaskStore
import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.persistence.criteria.Predicate
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Repository
class JpaFileTaskStore(
    private val taskRepository: FileTaskJpaRepository,
    private val eventRepository: TaskEventJpaRepository,
    private val historyRepository: TaskStatusHistoryJpaRepository,
    private val objectMapper: ObjectMapper,
) : FileTaskStore {

    @Transactional
    override fun create(task: FileTask, event: TaskEventDraft): FileTask {
        val entity = taskRepository.save(task.toEntity(objectMapper))
        historyRepository.save(
            TaskStatusHistoryEntity(
                id = UUID.randomUUID(),
                taskId = task.id,
                previousStatus = null,
                newStatus = task.status,
                changedAt = task.createdAt,
                reason = "Task created",
            ),
        )
        eventRepository.save(event.toEntity(task.id, task.createdAt, objectMapper))
        taskRepository.flush()
        return entity.toDomain(objectMapper)
    }

    @Transactional(readOnly = true)
    override fun findById(id: UUID): FileTask? =
        taskRepository.findById(id)
            .map { it.toDomain(objectMapper) }
            .orElse(null)

    @Transactional(readOnly = true)
    override fun search(criteria: TaskSearchCriteria): TaskPage<FileTask> {
        val specification = Specification<FileTaskEntity> { root, _, criteriaBuilder ->
            val predicates = mutableListOf<Predicate>()
            criteria.status?.let {
                predicates += criteriaBuilder.equal(root.get<TaskStatus>("status"), it)
            }
            criteria.type?.takeIf { it.isNotBlank() }?.let {
                predicates += criteriaBuilder.equal(root.get<String>("type"), it)
            }
            criteria.createdFrom?.let {
                predicates += criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), it)
            }
            criteria.createdTo?.let {
                predicates += criteriaBuilder.lessThanOrEqualTo(root.get("createdAt"), it)
            }
            criteriaBuilder.and(*predicates.toTypedArray())
        }
        val pageRequest = PageRequest.of(
            criteria.page,
            criteria.size,
            Sort.by(criteria.sort.map { sort ->
                Sort.Order(
                    if (sort.direction == SortDirection.ASC) Sort.Direction.ASC else Sort.Direction.DESC,
                    sort.field.entityProperty,
                )
            }),
        )
        val page = taskRepository.findAll(specification, pageRequest)
        return TaskPage(
            content = page.content.map { it.toDomain(objectMapper) },
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }

    @Transactional
    override fun claimNextQueued(now: Instant, limit: Int): List<FileTask> {
        if (limit <= 0) {
            return emptyList()
        }

        val tasks = taskRepository.lockNextQueued(now, limit)
        tasks.forEach { entity ->
            val previousStatus = entity.status
            entity.status = TaskStatus.PROCESSING
            entity.startedAt = now
            entity.updatedAt = now
            entity.availableAt = now
            entity.lastError = null
            entity.attemptCount += 1
            historyRepository.save(
                TaskStatusHistoryEntity(
                    id = UUID.randomUUID(),
                    taskId = entity.id,
                    previousStatus = previousStatus,
                    newStatus = entity.status,
                    changedAt = now,
                    reason = "Task claimed for processing",
                ),
            )
            eventRepository.save(
                TaskEventDraft(
                    type = TaskEventType.TASK_CLAIMED,
                    message = "Task was claimed for processing",
                    details = mapOf("attempt" to entity.attemptCount.toString()),
                ).toEntity(entity.id, now, objectMapper),
            )
        }
        taskRepository.flush()
        return tasks.map { it.toDomain(objectMapper) }
    }

    @Transactional
    override fun save(
        task: FileTask,
        previousStatus: TaskStatus?,
        reason: String,
        event: TaskEventDraft?,
    ): FileTask {
        val entity = taskRepository.findById(task.id).orElseThrow()
        val persistedPreviousStatus = entity.status
        entity.applyDomain(task, objectMapper)

        if (previousStatus != null && persistedPreviousStatus != task.status) {
            historyRepository.save(
                TaskStatusHistoryEntity(
                    id = UUID.randomUUID(),
                    taskId = task.id,
                    previousStatus = persistedPreviousStatus,
                    newStatus = task.status,
                    changedAt = task.updatedAt,
                    reason = reason,
                ),
            )
        }
        event?.let {
            eventRepository.save(it.toEntity(task.id, task.updatedAt, objectMapper))
        }
        taskRepository.flush()
        return entity.toDomain(objectMapper)
    }

    @Transactional
    override fun appendEvent(taskId: UUID, event: TaskEventDraft, now: Instant): TaskEvent {
        val entity = eventRepository.save(event.toEntity(taskId, now, objectMapper))
        return entity.toDomain(objectMapper)
    }

    @Transactional(readOnly = true)
    override fun findEvents(taskId: UUID): List<TaskEvent> =
        eventRepository.findByTaskIdOrderByCreatedAtAscIdAsc(taskId)
            .map { it.toDomain(objectMapper) }

    @Transactional
    override fun recoverStaleProcessing(cutoff: Instant, now: Instant, maxAttempts: Int): Int {
        val staleTasks = taskRepository.lockStaleProcessing(TaskStatus.PROCESSING, cutoff)
        staleTasks.forEach { entity ->
            val previousStatus = entity.status
            if (entity.attemptCount < maxAttempts) {
                entity.status = TaskStatus.QUEUED
                entity.availableAt = now
                entity.startedAt = null
                entity.updatedAt = now
                entity.lastError = "Processing exceeded stale timeout"
                historyRepository.save(
                    TaskStatusHistoryEntity(
                        id = UUID.randomUUID(),
                        taskId = entity.id,
                        previousStatus = previousStatus,
                        newStatus = entity.status,
                        changedAt = now,
                        reason = "Stale task returned to queue",
                    ),
                )
                eventRepository.save(
                    TaskEventDraft(
                        type = TaskEventType.TASK_STALE_REQUEUED,
                        message = "Stale task was returned to queue",
                        details = mapOf("attempt" to entity.attemptCount.toString()),
                    ).toEntity(entity.id, now, objectMapper),
                )
            } else {
                entity.status = TaskStatus.FAILED
                entity.completedAt = now
                entity.updatedAt = now
                entity.lastError = "Processing exceeded stale timeout and retry limit"
                historyRepository.save(
                    TaskStatusHistoryEntity(
                        id = UUID.randomUUID(),
                        taskId = entity.id,
                        previousStatus = previousStatus,
                        newStatus = entity.status,
                        changedAt = now,
                        reason = "Stale task failed after retry limit",
                    ),
                )
                eventRepository.save(
                    TaskEventDraft(
                        type = TaskEventType.TASK_STALE_FAILED,
                        message = "Stale task failed after retry limit",
                        details = mapOf(
                            "attempt" to entity.attemptCount.toString(),
                            "maxAttempts" to maxAttempts.toString(),
                        ),
                    ).toEntity(entity.id, now, objectMapper),
                )
            }
        }
        taskRepository.flush()
        return staleTasks.size
    }

    private val TaskSortField.entityProperty: String
        get() = when (this) {
            TaskSortField.CREATED_AT -> "createdAt"
            TaskSortField.UPDATED_AT -> "updatedAt"
            TaskSortField.COMPLETED_AT -> "completedAt"
            TaskSortField.PRIORITY -> "priority"
            TaskSortField.STATUS -> "status"
            TaskSortField.TYPE -> "type"
            TaskSortField.ATTEMPT_COUNT -> "attemptCount"
        }
}
