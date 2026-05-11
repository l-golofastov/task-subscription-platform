package com.example.platform.subscription.infrastructure.persistence

import com.example.platform.subscription.domain.model.SubscriptionStatusHistory
import com.example.platform.subscription.domain.port.SubscriptionStatusHistoryRepository
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class SubscriptionStatusHistoryPersistenceAdapter(
    private val historyJpaRepository: SubscriptionStatusHistoryJpaRepository,
) : SubscriptionStatusHistoryRepository {
    override fun save(history: SubscriptionStatusHistory): SubscriptionStatusHistory =
        historyJpaRepository.save(history.toEntity()).toDomain()

    override fun findBySubscriptionId(subscriptionId: UUID): List<SubscriptionStatusHistory> =
        historyJpaRepository.findAllBySubscriptionIdOrderByChangedAtAsc(subscriptionId).map { it.toDomain() }
}
