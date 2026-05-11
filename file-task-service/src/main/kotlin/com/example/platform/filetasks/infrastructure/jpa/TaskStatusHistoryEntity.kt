package com.example.platform.filetasks.infrastructure.jpa

import com.example.platform.filetasks.domain.TaskStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "file_task_status_history")
open class TaskStatusHistoryEntity(
    @Id
    @Column(name = "id", nullable = false)
    open var id: UUID = UUID.randomUUID(),

    @Column(name = "task_id", nullable = false)
    open var taskId: UUID = UUID.randomUUID(),

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 32)
    open var previousStatus: TaskStatus? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 32)
    open var newStatus: TaskStatus = TaskStatus.QUEUED,

    @Column(name = "changed_at", nullable = false)
    open var changedAt: Instant = Instant.EPOCH,

    @Column(name = "reason", nullable = false, length = 512)
    open var reason: String = "",
)
