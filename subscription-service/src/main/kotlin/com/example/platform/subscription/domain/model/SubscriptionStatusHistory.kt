package com.example.platform.subscription.domain.model

import java.time.Instant
import java.util.UUID

data class SubscriptionStatusHistory(
    val id: UUID,
    val subscriptionId: UUID,
    val fromStatus: SubscriptionStatus?,
    val toStatus: SubscriptionStatus,
    val reason: String,
    val changedAt: Instant,
)
