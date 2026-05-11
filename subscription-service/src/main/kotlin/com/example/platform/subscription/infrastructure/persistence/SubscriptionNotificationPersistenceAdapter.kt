package com.example.platform.subscription.infrastructure.persistence

import com.example.platform.subscription.domain.model.SubscriptionNotification
import com.example.platform.subscription.domain.model.SubscriptionNotificationStatus
import com.example.platform.subscription.domain.model.SubscriptionNotificationType
import com.example.platform.subscription.domain.port.SubscriptionNotificationRepository
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

@Repository
class SubscriptionNotificationPersistenceAdapter(
    private val notificationJpaRepository: SubscriptionNotificationJpaRepository,
) : SubscriptionNotificationRepository {
    override fun save(notification: SubscriptionNotification): SubscriptionNotification =
        notificationJpaRepository.save(notification.toEntity()).toDomain()

    override fun findBySubscriptionIdAndTypeAndStatus(
        subscriptionId: UUID,
        type: SubscriptionNotificationType,
        status: SubscriptionNotificationStatus,
    ): SubscriptionNotification? =
        notificationJpaRepository
            .findFirstBySubscriptionIdAndTypeAndStatus(subscriptionId, type, status)
            ?.toDomain()

    override fun findBySubscriptionIdAndStatus(
        subscriptionId: UUID,
        status: SubscriptionNotificationStatus,
    ): List<SubscriptionNotification> =
        notificationJpaRepository.findAllBySubscriptionIdAndStatus(subscriptionId, status).map { it.toDomain() }

    override fun findDuePlannedNotifications(now: Instant): List<SubscriptionNotification> =
        notificationJpaRepository
            .findAllByStatusAndPlannedAtLessThanEqualOrderByPlannedAtAsc(
                SubscriptionNotificationStatus.PLANNED,
                now,
            )
            .map { it.toDomain() }
}
