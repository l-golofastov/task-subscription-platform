package com.example.platform.subscription.application

import com.example.platform.common.error.NotFoundException
import com.example.platform.subscription.domain.model.Subscription
import com.example.platform.subscription.domain.model.SubscriptionStatistics
import com.example.platform.subscription.domain.model.SubscriptionStatus
import com.example.platform.subscription.domain.model.SubscriptionStatusHistory
import com.example.platform.subscription.domain.port.SubscriptionRepository
import com.example.platform.subscription.domain.port.SubscriptionSearchCriteria
import com.example.platform.subscription.domain.port.SubscriptionStatusHistoryRepository
import com.example.platform.subscription.domain.service.SubscriptionLifecyclePolicy
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

@Service
class SubscriptionApplicationService(
    private val subscriptionRepository: SubscriptionRepository,
    private val historyRepository: SubscriptionStatusHistoryRepository,
    private val notificationService: SubscriptionNotificationService,
    private val lifecyclePolicy: SubscriptionLifecyclePolicy,
    private val csvExporter: SubscriptionCsvExporter,
    private val clock: Clock,
) {
    @Transactional
    fun create(command: CreateSubscriptionCommand): Subscription {
        val today = LocalDate.now(clock)
        val now = clock.instant()
        val serviceCode = command.serviceCode.trim()
        val tariffName = command.tariffName.trim()
        val currency = command.currency.trim().uppercase()

        lifecyclePolicy.validateCreation(
            serviceCode = serviceCode,
            tariffName = tariffName,
            startDate = command.startDate,
            endDate = command.endDate,
            price = command.price,
            currency = currency,
            today = today,
        )

        val saved = subscriptionRepository.save(
            Subscription(
                id = UUID.randomUUID(),
                userId = command.userId,
                serviceCode = serviceCode,
                tariffName = tariffName,
                status = SubscriptionStatus.ACTIVE,
                startDate = command.startDate,
                endDate = command.endDate,
                price = command.price,
                currency = currency,
                createdAt = now,
                updatedAt = now,
            ),
        )

        historyRepository.save(
            SubscriptionStatusHistory(
                id = UUID.randomUUID(),
                subscriptionId = saved.id,
                fromStatus = null,
                toStatus = saved.status,
                reason = "CREATED",
                changedAt = now,
            ),
        )
        notificationService.scheduleExpirationReminder(saved)

        return saved
    }

    @Transactional
    fun changeStatus(id: UUID, command: ChangeSubscriptionStatusCommand): Subscription {
        val current = getRequired(id)
        val today = LocalDate.now(clock)
        val transitioned = lifecyclePolicy.transition(current, command.status, today)

        if (transitioned.status == current.status) {
            return current
        }

        val now = clock.instant()
        val saved = subscriptionRepository.save(transitioned.copy(updatedAt = now))
        historyRepository.save(
            SubscriptionStatusHistory(
                id = UUID.randomUUID(),
                subscriptionId = saved.id,
                fromStatus = current.status,
                toStatus = saved.status,
                reason = command.reason.ifBlank { "STATUS_CHANGED" },
                changedAt = now,
            ),
        )

        when (saved.status) {
            SubscriptionStatus.ACTIVE,
            SubscriptionStatus.PAUSED,
            -> notificationService.scheduleExpirationReminder(saved)
            SubscriptionStatus.CANCELLED,
            SubscriptionStatus.EXPIRED,
            -> notificationService.cancelPendingNotifications(saved.id)
        }

        return saved
    }

    @Transactional
    fun cancel(id: UUID): Subscription = changeStatus(
        id = id,
        command = ChangeSubscriptionStatusCommand(
            status = SubscriptionStatus.CANCELLED,
            reason = "CANCELLED_BY_USER",
        ),
    )

    @Transactional
    fun pause(id: UUID): Subscription = changeStatus(
        id = id,
        command = ChangeSubscriptionStatusCommand(
            status = SubscriptionStatus.PAUSED,
            reason = "PAUSED_BY_USER",
        ),
    )

    @Transactional(readOnly = true)
    fun get(id: UUID): Subscription = getRequired(id)

    @Transactional(readOnly = true)
    fun search(criteria: SubscriptionSearchCriteria, pageable: Pageable): Page<Subscription> {
        lifecyclePolicy.validateSearch(criteria)
        return subscriptionRepository.search(criteria, pageable)
    }

    @Transactional(readOnly = true)
    fun findActiveByUserId(userId: UUID): List<Subscription> = subscriptionRepository.findActiveByUserId(userId)

    @Transactional(readOnly = true)
    fun history(id: UUID): List<SubscriptionStatusHistory> {
        getRequired(id)
        return historyRepository.findBySubscriptionId(id)
    }

    @Transactional(readOnly = true)
    fun statistics(): SubscriptionStatistics {
        val counts = subscriptionRepository.countByStatus()
        val active = counts[SubscriptionStatus.ACTIVE] ?: 0
        val paused = counts[SubscriptionStatus.PAUSED] ?: 0
        val cancelled = counts[SubscriptionStatus.CANCELLED] ?: 0
        val expired = counts[SubscriptionStatus.EXPIRED] ?: 0
        return SubscriptionStatistics(
            active = active,
            paused = paused,
            cancelled = cancelled,
            expired = expired,
            total = active + paused + cancelled + expired,
            activeRevenue = subscriptionRepository.sumPriceByStatus(SubscriptionStatus.ACTIVE),
        )
    }

    @Transactional(readOnly = true)
    fun exportCsv(criteria: SubscriptionSearchCriteria, sort: Sort): String {
        lifecyclePolicy.validateSearch(criteria)
        return csvExporter.export(subscriptionRepository.findAll(criteria, sort))
    }

    @Transactional
    fun expireOverdueSubscriptions(): Int {
        val today = LocalDate.now(clock)
        val now = clock.instant()
        val overdueSubscriptions = subscriptionRepository.findEndingBeforeWithStatuses(
            endExclusive = today,
            statuses = setOf(SubscriptionStatus.ACTIVE, SubscriptionStatus.PAUSED),
        )

        overdueSubscriptions.forEach { subscription ->
            val saved = subscriptionRepository.save(
                subscription.copy(
                    status = SubscriptionStatus.EXPIRED,
                    updatedAt = now,
                ),
            )
            historyRepository.save(
                SubscriptionStatusHistory(
                    id = UUID.randomUUID(),
                    subscriptionId = saved.id,
                    fromStatus = subscription.status,
                    toStatus = saved.status,
                    reason = "AUTO_EXPIRED",
                    changedAt = now,
                ),
            )
            notificationService.cancelPendingNotifications(saved.id)
        }

        return overdueSubscriptions.size
    }

    private fun getRequired(id: UUID): Subscription =
        subscriptionRepository.findById(id) ?: throw NotFoundException("Subscription", id)
}
