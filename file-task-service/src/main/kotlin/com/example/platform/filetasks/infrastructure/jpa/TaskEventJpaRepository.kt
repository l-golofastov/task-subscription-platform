package com.example.platform.filetasks.infrastructure.jpa

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface TaskEventJpaRepository : JpaRepository<TaskEventEntity, UUID> {
    fun findByTaskIdOrderByCreatedAtAscIdAsc(taskId: UUID): List<TaskEventEntity>
}
