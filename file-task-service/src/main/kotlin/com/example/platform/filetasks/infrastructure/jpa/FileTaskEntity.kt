package com.example.platform.filetasks.infrastructure.jpa

import com.example.platform.filetasks.domain.TaskStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "file_tasks")
open class FileTaskEntity(
    @Id
    @Column(name = "id", nullable = false)
    open var id: UUID = UUID.randomUUID(),

    @Column(name = "type", nullable = false, length = 64)
    open var type: String = "",

    @Column(name = "file_name", nullable = false, length = 255)
    open var fileName: String = "",

    @Column(name = "file_path", length = 2048)
    open var filePath: String? = null,

    @Column(name = "content_type", length = 120)
    open var contentType: String? = null,

    @Column(name = "size_bytes")
    open var sizeBytes: Long? = null,

    @Column(name = "priority", nullable = false)
    open var priority: Int = 0,

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    open var status: TaskStatus = TaskStatus.QUEUED,

    @Column(name = "metadata_json", nullable = false, columnDefinition = "text")
    open var metadataJson: String = "{}",

    @Column(name = "result_json", columnDefinition = "text")
    open var resultJson: String? = null,

    @Column(name = "last_error", columnDefinition = "text")
    open var lastError: String? = null,

    @Column(name = "attempt_count", nullable = false)
    open var attemptCount: Int = 0,

    @Column(name = "created_at", nullable = false)
    open var createdAt: Instant = Instant.EPOCH,

    @Column(name = "updated_at", nullable = false)
    open var updatedAt: Instant = Instant.EPOCH,

    @Column(name = "available_at", nullable = false)
    open var availableAt: Instant = Instant.EPOCH,

    @Column(name = "started_at")
    open var startedAt: Instant? = null,

    @Column(name = "completed_at")
    open var completedAt: Instant? = null,

    @Version
    @Column(name = "version", nullable = false)
    open var version: Long = 0,
)
