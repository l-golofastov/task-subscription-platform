package com.example.platform.filetasks.domain.port

import com.example.platform.filetasks.domain.FileTask
import com.example.platform.filetasks.domain.TaskEvent
import com.example.platform.filetasks.domain.TaskEventDraft
import com.example.platform.filetasks.domain.TaskPage
import com.example.platform.filetasks.domain.TaskSearchCriteria
import com.example.platform.filetasks.domain.TaskStatus
import java.time.Instant
import java.util.UUID

interface FileTaskStore {
    fun create(task: FileTask, event: TaskEventDraft): FileTask

    fun findById(id: UUID): FileTask?

    fun search(criteria: TaskSearchCriteria): TaskPage<FileTask>

    fun claimNextQueued(now: Instant, limit: Int): List<FileTask>

    fun save(
        task: FileTask,
        previousStatus: TaskStatus?,
        reason: String,
        event: TaskEventDraft?,
    ): FileTask

    fun appendEvent(taskId: UUID, event: TaskEventDraft, now: Instant): TaskEvent

    fun findEvents(taskId: UUID): List<TaskEvent>

    fun recoverStaleProcessing(cutoff: Instant, now: Instant, maxAttempts: Int): Int
}
