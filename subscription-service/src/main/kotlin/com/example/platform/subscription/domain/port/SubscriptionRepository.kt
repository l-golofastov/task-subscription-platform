package com.example.platform.subscription.domain.port

import com.example.platform.subscription.domain.model.Subscription
import com.example.platform.subscription.domain.model.SubscriptionStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

interface SubscriptionRepository {
    fun save(subscription: Subscription): Subscription

    fun findById(id: UUID): Subscription?

    fun search(criteria: SubscriptionSearchCriteria, pageable: Pageable): Page<Subscription>

    fun findAll(criteria: SubscriptionSearchCriteria, sort: Sort): List<Subscription>

    fun findActiveByUserId(userId: UUID): List<Subscription>

    fun findEndingBeforeWithStatuses(
        endExclusive: LocalDate,
        statuses: Set<SubscriptionStatus>,
    ): List<Subscription>

    fun countByStatus(): Map<SubscriptionStatus, Long>

    fun sumPriceByStatus(status: SubscriptionStatus): BigDecimal
}
