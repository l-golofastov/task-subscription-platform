package com.example.platform.subscription.api

import com.example.platform.subscription.application.ChangeSubscriptionStatusCommand
import com.example.platform.subscription.application.CreateSubscriptionCommand
import com.example.platform.subscription.domain.model.Subscription
import com.example.platform.subscription.domain.model.SubscriptionStatistics
import com.example.platform.subscription.domain.model.SubscriptionStatus
import com.example.platform.subscription.domain.model.SubscriptionStatusHistory
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class CreateSubscriptionRequest(
    @field:NotNull
    val userId: UUID?,

    @field:NotBlank
    @field:Size(max = 80)
    val serviceCode: String?,

    @field:NotBlank
    @field:Size(max = 120)
    val tariffName: String?,

    @field:NotNull
    val startDate: LocalDate?,

    @field:NotNull
    val endDate: LocalDate?,

    @field:NotNull
    @field:Positive
    val price: BigDecimal?,

    @field:Pattern(regexp = "[A-Z]{3}")
    val currency: String = "RUB",
) {
    fun toCommand(): CreateSubscriptionCommand =
        CreateSubscriptionCommand(
            userId = requireNotNull(userId),
            serviceCode = requireNotNull(serviceCode),
            tariffName = requireNotNull(tariffName),
            startDate = requireNotNull(startDate),
            endDate = requireNotNull(endDate),
            price = requireNotNull(price),
            currency = currency,
        )
}

data class ChangeSubscriptionStatusRequest(
    @field:NotNull
    val status: SubscriptionStatus?,

    @field:Size(max = 120)
    val reason: String? = null,
) {
    fun toCommand(): ChangeSubscriptionStatusCommand =
        ChangeSubscriptionStatusCommand(
            status = requireNotNull(status),
            reason = reason?.trim()?.takeIf { it.isNotBlank() } ?: "STATUS_CHANGED",
        )
}

data class SubscriptionResponse(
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

data class SubscriptionStatusHistoryResponse(
    val id: UUID,
    val subscriptionId: UUID,
    val fromStatus: SubscriptionStatus?,
    val toStatus: SubscriptionStatus,
    val reason: String,
    val changedAt: Instant,
)

data class SubscriptionStatisticsResponse(
    val active: Long,
    val paused: Long,
    val cancelled: Long,
    val expired: Long,
    val total: Long,
    val activeRevenue: BigDecimal,
)

fun Subscription.toResponse(): SubscriptionResponse =
    SubscriptionResponse(
        id = id,
        userId = userId,
        serviceCode = serviceCode,
        tariffName = tariffName,
        status = status,
        startDate = startDate,
        endDate = endDate,
        price = price,
        currency = currency,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun SubscriptionStatusHistory.toResponse(): SubscriptionStatusHistoryResponse =
    SubscriptionStatusHistoryResponse(
        id = id,
        subscriptionId = subscriptionId,
        fromStatus = fromStatus,
        toStatus = toStatus,
        reason = reason,
        changedAt = changedAt,
    )

fun SubscriptionStatistics.toResponse(): SubscriptionStatisticsResponse =
    SubscriptionStatisticsResponse(
        active = active,
        paused = paused,
        cancelled = cancelled,
        expired = expired,
        total = total,
        activeRevenue = activeRevenue,
    )
