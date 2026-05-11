package com.example.platform.subscription.application

import com.example.platform.subscription.domain.model.SubscriptionStatus
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class CreateSubscriptionCommand(
    val userId: UUID,
    val serviceCode: String,
    val tariffName: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val price: BigDecimal,
    val currency: String,
)

data class ChangeSubscriptionStatusCommand(
    val status: SubscriptionStatus,
    val reason: String = "STATUS_CHANGED",
)
