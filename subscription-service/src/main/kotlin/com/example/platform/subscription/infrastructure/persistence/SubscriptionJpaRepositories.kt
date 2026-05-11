package com.example.platform.subscription.infrastructure.persistence

import com.example.platform.subscription.domain.model.SubscriptionNotificationStatus
import com.example.platform.subscription.domain.model.SubscriptionNotificationType
import com.example.platform.subscription.domain.model.SubscriptionStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

interface SubscriptionJpaRepository :
    JpaRepository<SubscriptionJpaEntity, UUID>,
    JpaSpecificationExecutor<SubscriptionJpaEntity> {

    fun findAllByUserIdAndStatusOrderByEndDateAscCreatedAtDesc(
        userId: UUID,
        status: SubscriptionStatus,
    ): List<SubscriptionJpaEntity>

    fun findAllByStatusInAndEndDateBefore(
        statuses: Collection<SubscriptionStatus>,
        endDate: LocalDate,
    ): List<SubscriptionJpaEntity>

    @Query("select s.status as status, count(s.id) as total from SubscriptionJpaEntity s group by s.status")
    fun countGroupedByStatus(): List<SubscriptionStatusCountRow>

    @Query("select coalesce(sum(s.price), 0) from SubscriptionJpaEntity s where s.status = :status")
    fun sumPriceByStatus(@Param("status") status: SubscriptionStatus): BigDecimal?
}

interface SubscriptionStatusCountRow {
    fun getStatus(): SubscriptionStatus

    fun getTotal(): Long
}

interface SubscriptionStatusHistoryJpaRepository : JpaRepository<SubscriptionStatusHistoryJpaEntity, UUID> {
    fun findAllBySubscriptionIdOrderByChangedAtAsc(subscriptionId: UUID): List<SubscriptionStatusHistoryJpaEntity>
}

interface SubscriptionNotificationJpaRepository : JpaRepository<SubscriptionNotificationJpaEntity, UUID> {
    fun findFirstBySubscriptionIdAndTypeAndStatus(
        subscriptionId: UUID,
        type: SubscriptionNotificationType,
        status: SubscriptionNotificationStatus,
    ): SubscriptionNotificationJpaEntity?

    fun findAllBySubscriptionIdAndStatus(
        subscriptionId: UUID,
        status: SubscriptionNotificationStatus,
    ): List<SubscriptionNotificationJpaEntity>

    fun findAllByStatusAndPlannedAtLessThanEqualOrderByPlannedAtAsc(
        status: SubscriptionNotificationStatus,
        plannedAt: Instant,
    ): List<SubscriptionNotificationJpaEntity>
}
