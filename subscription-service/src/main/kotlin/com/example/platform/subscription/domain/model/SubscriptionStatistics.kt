package com.example.platform.subscription.domain.model

import java.math.BigDecimal

data class SubscriptionStatistics(
    val active: Long,
    val paused: Long,
    val cancelled: Long,
    val expired: Long,
    val total: Long,
    val activeRevenue: BigDecimal,
)
