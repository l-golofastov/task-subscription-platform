package com.example.platform.subscription.domain.port

import com.example.platform.subscription.domain.model.SubscriptionStatusHistory
import java.util.UUID

interface SubscriptionStatusHistoryRepository {
    fun save(history: SubscriptionStatusHistory): SubscriptionStatusHistory

    fun findBySubscriptionId(subscriptionId: UUID): List<SubscriptionStatusHistory>
}
