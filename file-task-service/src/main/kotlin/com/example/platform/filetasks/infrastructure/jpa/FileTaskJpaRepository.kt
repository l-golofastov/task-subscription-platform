package com.example.platform.filetasks.infrastructure.jpa

import com.example.platform.filetasks.domain.TaskStatus
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant
import java.util.UUID

interface FileTaskJpaRepository :
    JpaRepository<FileTaskEntity, UUID>,
    JpaSpecificationExecutor<FileTaskEntity> {

    @Query(
        value = """
            select *
            from file_tasks
            where status = 'QUEUED'
              and available_at <= :availableAt
            order by priority desc, created_at asc
            limit :limit
            for update skip locked
        """,
        nativeQuery = true,
    )
    fun lockNextQueued(
        @Param("availableAt") availableAt: Instant,
        @Param("limit") limit: Int,
    ): List<FileTaskEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
            select task
            from FileTaskEntity task
            where task.status = :status
              and task.startedAt is not null
              and task.startedAt < :cutoff
        """,
    )
    fun lockStaleProcessing(
        @Param("status") status: TaskStatus,
        @Param("cutoff") cutoff: Instant,
    ): List<FileTaskEntity>
}
