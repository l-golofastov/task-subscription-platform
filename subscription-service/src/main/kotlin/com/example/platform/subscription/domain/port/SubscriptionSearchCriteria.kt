package com.example.platform.subscription.domain.port

import com.example.platform.subscription.domain.model.SubscriptionStatus
import java.time.LocalDate
import java.util.UUID

data class SubscriptionSearchCriteria(
    val userId: UUID? = null,
    val service: String? = null,
    val status: SubscriptionStatus? = null,
    val fromDate: LocalDate? = null,
    val toDate: LocalDate? = null,
)
