package com.example.platform.subscription.domain.model

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class Subscription(
    val id: UUID,
    val userId: UUID,
    val serviceCode: String,
    val tariffName: String,
    val status: SubscriptionStatus,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val price: BigDecimal,
    val currency: String,
    val createdAt: Instant,
    val updatedAt: Instant,
)
