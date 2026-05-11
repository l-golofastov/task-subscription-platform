package com.example.platform.filetasks.infrastructure.jpa

import com.example.platform.filetasks.domain.TaskEventType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "file_task_events")
open class TaskEventEntity(
    @Id
    @Column(name = "id", nullable = false)
    open var id: UUID = UUID.randomUUID(),

    @Column(name = "task_id", nullable = false)
    open var taskId: UUID = UUID.randomUUID(),

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 64)
    open var type: TaskEventType = TaskEventType.TASK_CREATED,

    @Column(name = "message", nullable = false, length = 1024)
    open var message: String = "",

    @Column(name = "details_json", nullable = false, columnDefinition = "text")
    open var detailsJson: String = "{}",

    @Column(name = "created_at", nullable = false)
    open var createdAt: Instant = Instant.EPOCH,
)
