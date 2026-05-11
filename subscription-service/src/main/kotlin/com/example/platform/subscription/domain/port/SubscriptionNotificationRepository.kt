package com.example.platform.subscription.domain.port

import com.example.platform.subscription.domain.model.SubscriptionNotification
import com.example.platform.subscription.domain.model.SubscriptionNotificationStatus
import com.example.platform.subscription.domain.model.SubscriptionNotificationType
import java.time.Instant
import java.util.UUID

interface SubscriptionNotificationRepository {
    fun save(notification: SubscriptionNotification): SubscriptionNotification

    fun findBySubscriptionIdAndTypeAndStatus(
        subscriptionId: UUID,
        type: SubscriptionNotificationType,
        status: SubscriptionNotificationStatus,
    ): SubscriptionNotification?

    fun findBySubscriptionIdAndStatus(
        subscriptionId: UUID,
        status: SubscriptionNotificationStatus,
    ): List<SubscriptionNotification>

    fun findDuePlannedNotifications(now: Instant): List<SubscriptionNotification>
}
