package com.example.platform.subscription.application

import com.example.platform.subscription.config.SubscriptionNotificationProperties
import com.example.platform.subscription.domain.model.Subscription
import com.example.platform.subscription.domain.model.SubscriptionNotification
import com.example.platform.subscription.domain.model.SubscriptionNotificationStatus
import com.example.platform.subscription.domain.model.SubscriptionNotificationType
import com.example.platform.subscription.domain.model.canHaveExpirationReminder
import com.example.platform.subscription.domain.port.SubscriptionNotificationRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.UUID

@Service
class SubscriptionNotificationService(
    private val notificationRepository: SubscriptionNotificationRepository,
    private val properties: SubscriptionNotificationProperties,
    private val clock: Clock,
) {
    @Transactional
    fun scheduleExpirationReminder(subscription: Subscription) {
        if (!subscription.status.canHaveExpirationReminder()) {
            return
        }
        if (subscription.endDate.isBefore(LocalDate.now(clock))) {
            return
        }

        val now = clock.instant()
        val plannedAt = subscription.endDate
            .minusDays(properties.reminderDaysBeforeEnd)
            .atTime(LocalTime.of(9, 0))
            .atZone(ZoneOffset.UTC)
            .toInstant()
            .let { if (it.isBefore(now)) now else it }

        val existing = notificationRepository.findBySubscriptionIdAndTypeAndStatus(
            subscriptionId = subscription.id,
            type = SubscriptionNotificationType.EXPIRING_SOON,
            status = SubscriptionNotificationStatus.PLANNED,
        )

        val notification = existing?.copy(plannedAt = plannedAt, updatedAt = now)
            ?: SubscriptionNotification(
                id = UUID.randomUUID(),
                subscriptionId = subscription.id,
                type = SubscriptionNotificationType.EXPIRING_SOON,
                plannedAt = plannedAt,
                status = SubscriptionNotificationStatus.PLANNED,
                sentAt = null,
                createdAt = now,
                updatedAt = now,
            )

        notificationRepository.save(notification)
    }

    @Transactional
    fun cancelPendingNotifications(subscriptionId: UUID) {
        val now = clock.instant()
        notificationRepository
            .findBySubscriptionIdAndStatus(subscriptionId, SubscriptionNotificationStatus.PLANNED)
            .forEach { notification ->
                notificationRepository.save(
                    notification.copy(
                        status = SubscriptionNotificationStatus.CANCELLED,
                        updatedAt = now,
                    ),
                )
            }
    }

    @Transactional
    fun markDueNotificationsAsSent(): Int {
        if (!properties.deliveryEnabled) {
            return 0
        }

        val now = clock.instant()
        val dueNotifications = notificationRepository.findDuePlannedNotifications(now)
        dueNotifications.forEach { notification ->
            notificationRepository.save(
                notification.copy(
                    status = SubscriptionNotificationStatus.SENT,
                    sentAt = now,
                    updatedAt = now,
                ),
            )
        }
        return dueNotifications.size
    }
}
