package com.example.platform.subscription.infrastructure.persistence

import com.example.platform.subscription.domain.model.SubscriptionNotificationStatus
import com.example.platform.subscription.domain.model.SubscriptionNotificationType
import com.example.platform.subscription.domain.model.SubscriptionStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "subscriptions")
open class SubscriptionJpaEntity(
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    open var id: UUID = UUID.randomUUID(),

    @Column(name = "user_id", nullable = false)
    open var userId: UUID = UUID.randomUUID(),

    @Column(name = "service_code", nullable = false, length = 80)
    open var serviceCode: String = "",

    @Column(name = "tariff_name", nullable = false, length = 120)
    open var tariffName: String = "",

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    open var status: SubscriptionStatus = SubscriptionStatus.ACTIVE,

    @Column(name = "start_date", nullable = false)
    open var startDate: LocalDate = LocalDate.now(),

    @Column(name = "end_date", nullable = false)
    open var endDate: LocalDate = LocalDate.now(),

    @Column(name = "price", nullable = false, precision = 12, scale = 2)
    open var price: BigDecimal = BigDecimal.ZERO,

    @Column(name = "currency", nullable = false, length = 3)
    open var currency: String = "RUB",

    @Column(name = "created_at", nullable = false)
    open var createdAt: Instant = Instant.EPOCH,

    @Column(name = "updated_at", nullable = false)
    open var updatedAt: Instant = Instant.EPOCH,
)

@Entity
@Table(name = "subscription_status_history")
open class SubscriptionStatusHistoryJpaEntity(
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    open var id: UUID = UUID.randomUUID(),

    @Column(name = "subscription_id", nullable = false)
    open var subscriptionId: UUID = UUID.randomUUID(),

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 24)
    open var fromStatus: SubscriptionStatus? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 24)
    open var toStatus: SubscriptionStatus = SubscriptionStatus.ACTIVE,

    @Column(name = "reason", nullable = false, length = 120)
    open var reason: String = "",

    @Column(name = "changed_at", nullable = false)
    open var changedAt: Instant = Instant.EPOCH,
)

@Entity
@Table(name = "subscription_notifications")
open class SubscriptionNotificationJpaEntity(
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    open var id: UUID = UUID.randomUUID(),

    @Column(name = "subscription_id", nullable = false)
    open var subscriptionId: UUID = UUID.randomUUID(),

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 40)
    open var type: SubscriptionNotificationType = SubscriptionNotificationType.EXPIRING_SOON,

    @Column(name = "planned_at", nullable = false)
    open var plannedAt: Instant = Instant.EPOCH,

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    open var status: SubscriptionNotificationStatus = SubscriptionNotificationStatus.PLANNED,

    @Column(name = "sent_at")
    open var sentAt: Instant? = null,

    @Column(name = "created_at", nullable = false)
    open var createdAt: Instant = Instant.EPOCH,

    @Column(name = "updated_at", nullable = false)
    open var updatedAt: Instant = Instant.EPOCH,
)
