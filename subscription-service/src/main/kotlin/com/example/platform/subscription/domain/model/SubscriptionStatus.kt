package com.example.platform.subscription.domain.model

enum class SubscriptionStatus {
    ACTIVE,
    PAUSED,
    CANCELLED,
    EXPIRED,
}

fun SubscriptionStatus.isTerminal(): Boolean = this == SubscriptionStatus.CANCELLED || this == SubscriptionStatus.EXPIRED

fun SubscriptionStatus.canHaveExpirationReminder(): Boolean = this == SubscriptionStatus.ACTIVE || this == SubscriptionStatus.PAUSED
