package com.example.platform.subscription.domain.service

import com.example.platform.common.error.BadRequestException
import com.example.platform.common.error.ConflictException
import com.example.platform.subscription.domain.model.Subscription
import com.example.platform.subscription.domain.model.SubscriptionStatus
import com.example.platform.subscription.domain.model.isTerminal
import com.example.platform.subscription.domain.port.SubscriptionSearchCriteria
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.time.LocalDate

@Component
class SubscriptionLifecyclePolicy {
    fun validateCreation(
        serviceCode: String,
        tariffName: String,
        startDate: LocalDate,
        endDate: LocalDate,
        price: BigDecimal,
        currency: String,
        today: LocalDate,
    ) {
        if (serviceCode.isBlank()) {
            throw BadRequestException("Service code must not be blank")
        }
        if (tariffName.isBlank()) {
            throw BadRequestException("Tariff name must not be blank")
        }
        if (endDate.isBefore(startDate)) {
            throw BadRequestException("Subscription end date must not be before start date")
        }
        if (endDate.isBefore(today)) {
            throw BadRequestException("Active subscription end date must not be in the past")
        }
        if (price <= BigDecimal.ZERO) {
            throw BadRequestException("Subscription price must be positive")
        }
        if (!currency.matches(CURRENCY_PATTERN)) {
            throw BadRequestException("Currency must be a three-letter ISO code")
        }
    }

    fun validateSearch(criteria: SubscriptionSearchCriteria) {
        val fromDate = criteria.fromDate
        val toDate = criteria.toDate
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw BadRequestException("Date range end must not be before date range start")
        }
    }

    fun transition(
        subscription: Subscription,
        targetStatus: SubscriptionStatus,
        today: LocalDate,
    ): Subscription {
        if (subscription.status == targetStatus) {
            return subscription
        }
        if (subscription.status.isTerminal()) {
            throw ConflictException("Subscription in ${subscription.status} status cannot be changed")
        }
        if (targetStatus == SubscriptionStatus.ACTIVE && subscription.endDate.isBefore(today)) {
            throw ConflictException("Expired subscription cannot be activated without renewal")
        }

        val allowedTargets = when (subscription.status) {
            SubscriptionStatus.ACTIVE -> setOf(
                SubscriptionStatus.PAUSED,
                SubscriptionStatus.CANCELLED,
                SubscriptionStatus.EXPIRED,
            )
            SubscriptionStatus.PAUSED -> setOf(
                SubscriptionStatus.ACTIVE,
                SubscriptionStatus.CANCELLED,
                SubscriptionStatus.EXPIRED,
            )
            SubscriptionStatus.CANCELLED,
            SubscriptionStatus.EXPIRED,
            -> emptySet()
        }

        if (targetStatus !in allowedTargets) {
            throw ConflictException("Transition from ${subscription.status} to $targetStatus is not allowed")
        }

        return subscription.copy(status = targetStatus)
    }

    private companion object {
        val CURRENCY_PATTERN = Regex("[A-Z]{3}")
    }
}
