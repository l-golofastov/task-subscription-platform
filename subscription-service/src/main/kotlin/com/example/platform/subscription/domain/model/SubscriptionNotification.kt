package com.example.platform.subscription.domain.model

import java.time.Instant
import java.util.UUID

enum class SubscriptionNotificationType {
    EXPIRING_SOON,
}

enum class SubscriptionNotificationStatus {
    PLANNED,
    SENT,
    CANCELLED,
}

data class SubscriptionNotification(
    val id: UUID,
    val subscriptionId: UUID,
    val type: SubscriptionNotificationType,
    val plannedAt: Instant,
    val status: SubscriptionNotificationStatus,
    val sentAt: Instant?,
    val createdAt: Instant,
    val updatedAt: Instant,
)
