package com.example.platform.subscription.application

import com.example.platform.common.error.ConflictException
import com.example.platform.subscription.config.SubscriptionNotificationProperties
import com.example.platform.subscription.domain.model.Subscription
import com.example.platform.subscription.domain.model.SubscriptionNotification
import com.example.platform.subscription.domain.model.SubscriptionNotificationStatus
import com.example.platform.subscription.domain.model.SubscriptionNotificationType
import com.example.platform.subscription.domain.model.SubscriptionStatus
import com.example.platform.subscription.domain.model.SubscriptionStatusHistory
import com.example.platform.subscription.domain.port.SubscriptionNotificationRepository
import com.example.platform.subscription.domain.port.SubscriptionRepository
import com.example.platform.subscription.domain.port.SubscriptionSearchCriteria
import com.example.platform.subscription.domain.port.SubscriptionStatusHistoryRepository
import com.example.platform.subscription.domain.service.SubscriptionLifecyclePolicy
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

class SubscriptionApplicationServiceTest {
    private val clock = Clock.fixed(Instant.parse("2026-05-11T00:00:00Z"), ZoneOffset.UTC)
    private val subscriptions = InMemorySubscriptionRepository()
    private val history = InMemorySubscriptionStatusHistoryRepository()
    private val notifications = InMemorySubscriptionNotificationRepository()
    private val service = SubscriptionApplicationService(
        subscriptionRepository = subscriptions,
        historyRepository = history,
        notificationService = SubscriptionNotificationService(
            notificationRepository = notifications,
            properties = SubscriptionNotificationProperties(reminderDaysBeforeEnd = 3),
            clock = clock,
        ),
        lifecyclePolicy = SubscriptionLifecyclePolicy(),
        csvExporter = SubscriptionCsvExporter(),
        clock = clock,
    )

    @Test
    fun `creates active subscription and schedules expiration reminder`() {
        val userId = UUID.randomUUID()

        val created = service.create(
            CreateSubscriptionCommand(
                userId = userId,
                serviceCode = "music",
                tariffName = "premium",
                startDate = LocalDate.of(2026, 5, 11),
                endDate = LocalDate.of(2026, 6, 11),
                price = BigDecimal("799.00"),
                currency = "rub",
            ),
        )

        assertThat(created.status).isEqualTo(SubscriptionStatus.ACTIVE)
        assertThat(created.currency).isEqualTo("RUB")
        assertThat(service.findActiveByUserId(userId)).containsExactly(created)
        assertThat(history.findBySubscriptionId(created.id)).hasSize(1)
        assertThat(notifications.findBySubscriptionIdAndStatus(created.id, SubscriptionNotificationStatus.PLANNED))
            .hasSize(1)
    }

    @Test
    fun `pauses and cancels subscription with status history`() {
        val created = createActiveSubscription()

        val paused = service.pause(created.id)
        val cancelled = service.cancel(created.id)

        assertThat(paused.status).isEqualTo(SubscriptionStatus.PAUSED)
        assertThat(cancelled.status).isEqualTo(SubscriptionStatus.CANCELLED)
        assertThat(service.history(created.id).map { it.toStatus })
            .containsExactly(SubscriptionStatus.ACTIVE, SubscriptionStatus.PAUSED, SubscriptionStatus.CANCELLED)
        assertThat(notifications.findBySubscriptionIdAndStatus(created.id, SubscriptionNotificationStatus.PLANNED))
            .isEmpty()
    }

    @Test
    fun `does not activate overdue subscription without renewal`() {
        val now = clock.instant()
        val overdue = subscriptions.save(
            Subscription(
                id = UUID.randomUUID(),
                userId = UUID.randomUUID(),
                serviceCode = "video",
                tariffName = "basic",
                status = SubscriptionStatus.PAUSED,
                startDate = LocalDate.of(2026, 4, 1),
                endDate = LocalDate.of(2026, 5, 1),
                price = BigDecimal("199.00"),
                currency = "RUB",
                createdAt = now,
                updatedAt = now,
            ),
        )

        assertThatThrownBy {
            service.changeStatus(
                overdue.id,
                ChangeSubscriptionStatusCommand(SubscriptionStatus.ACTIVE),
            )
        }.isInstanceOf(ConflictException::class.java)
    }

    @Test
    fun `expires overdue active subscriptions`() {
        val now = clock.instant()
        val overdue = subscriptions.save(
            Subscription(
                id = UUID.randomUUID(),
                userId = UUID.randomUUID(),
                serviceCode = "storage",
                tariffName = "monthly",
                status = SubscriptionStatus.ACTIVE,
                startDate = LocalDate.of(2026, 4, 1),
                endDate = LocalDate.of(2026, 5, 10),
                price = BigDecimal("99.00"),
                currency = "RUB",
                createdAt = now,
                updatedAt = now,
            ),
        )

        val expiredCount = service.expireOverdueSubscriptions()

        assertThat(expiredCount).isEqualTo(1)
        assertThat(service.get(overdue.id).status).isEqualTo(SubscriptionStatus.EXPIRED)
    }

    private fun createActiveSubscription(): Subscription =
        service.create(
            CreateSubscriptionCommand(
                userId = UUID.randomUUID(),
                serviceCode = "books",
                tariffName = "annual",
                startDate = LocalDate.of(2026, 5, 11),
                endDate = LocalDate.of(2027, 5, 11),
                price = BigDecimal("1200.00"),
                currency = "RUB",
            ),
        )
}

private class InMemorySubscriptionRepository : SubscriptionRepository {
    private val subscriptions = linkedMapOf<UUID, Subscription>()

    override fun save(subscription: Subscription): Subscription {
        subscriptions[subscription.id] = subscription
        return subscription
    }

    override fun findById(id: UUID): Subscription? = subscriptions[id]

    override fun search(criteria: SubscriptionSearchCriteria, pageable: Pageable): Page<Subscription> =
        PageImpl(filter(criteria), pageable, filter(criteria).size.toLong())

    override fun findAll(criteria: SubscriptionSearchCriteria, sort: Sort): List<Subscription> =
        filter(criteria)

    override fun findActiveByUserId(userId: UUID): List<Subscription> =
        subscriptions.values.filter { it.userId == userId && it.status == SubscriptionStatus.ACTIVE }

    override fun findEndingBeforeWithStatuses(
        endExclusive: LocalDate,
        statuses: Set<SubscriptionStatus>,
    ): List<Subscription> =
        subscriptions.values.filter { it.status in statuses && it.endDate.isBefore(endExclusive) }

    override fun countByStatus(): Map<SubscriptionStatus, Long> =
        subscriptions.values.groupingBy { it.status }.eachCount().mapValues { it.value.toLong() }

    override fun sumPriceByStatus(status: SubscriptionStatus): BigDecimal =
        subscriptions.values
            .filter { it.status == status }
            .fold(BigDecimal.ZERO) { sum, subscription -> sum + subscription.price }

    private fun filter(criteria: SubscriptionSearchCriteria): List<Subscription> =
        subscriptions.values.filter { subscription ->
            (criteria.userId == null || subscription.userId == criteria.userId) &&
                (criteria.service == null || subscription.serviceCode == criteria.service) &&
                (criteria.status == null || subscription.status == criteria.status) &&
                (criteria.fromDate == null || !subscription.startDate.isBefore(criteria.fromDate)) &&
                (criteria.toDate == null || !subscription.endDate.isAfter(criteria.toDate))
        }
}

private class InMemorySubscriptionStatusHistoryRepository : SubscriptionStatusHistoryRepository {
    private val history = mutableListOf<SubscriptionStatusHistory>()

    override fun save(history: SubscriptionStatusHistory): SubscriptionStatusHistory {
        this.history += history
        return history
    }

    override fun findBySubscriptionId(subscriptionId: UUID): List<SubscriptionStatusHistory> =
        history.filter { it.subscriptionId == subscriptionId }.sortedBy { it.changedAt }
}

private class InMemorySubscriptionNotificationRepository : SubscriptionNotificationRepository {
    private val notifications = linkedMapOf<UUID, SubscriptionNotification>()

    override fun save(notification: SubscriptionNotification): SubscriptionNotification {
        notifications[notification.id] = notification
        return notification
    }

    override fun findBySubscriptionIdAndTypeAndStatus(
        subscriptionId: UUID,
        type: SubscriptionNotificationType,
        status: SubscriptionNotificationStatus,
    ): SubscriptionNotification? =
        notifications.values.firstOrNull {
            it.subscriptionId == subscriptionId && it.type == type && it.status == status
        }

    override fun findBySubscriptionIdAndStatus(
        subscriptionId: UUID,
        status: SubscriptionNotificationStatus,
    ): List<SubscriptionNotification> =
        notifications.values.filter { it.subscriptionId == subscriptionId && it.status == status }

    override fun findDuePlannedNotifications(now: Instant): List<SubscriptionNotification> =
        notifications.values.filter {
            it.status == SubscriptionNotificationStatus.PLANNED && !it.plannedAt.isAfter(now)
        }
}
