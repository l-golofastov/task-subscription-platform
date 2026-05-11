package com.example.platform.subscription.application

import com.example.platform.subscription.domain.model.Subscription
import org.springframework.stereotype.Component

@Component
class SubscriptionCsvExporter {
    fun export(subscriptions: List<Subscription>): String = buildString {
        appendLine("id,userId,serviceCode,tariffName,status,startDate,endDate,price,currency,createdAt,updatedAt")
        subscriptions.forEach { subscription ->
            appendLine(
                listOf(
                    subscription.id,
                    subscription.userId,
                    subscription.serviceCode,
                    subscription.tariffName,
                    subscription.status,
                    subscription.startDate,
                    subscription.endDate,
                    subscription.price,
                    subscription.currency,
                    subscription.createdAt,
                    subscription.updatedAt,
                ).joinToString(separator = ",") { cell(it) },
            )
        }
    }

    private fun cell(value: Any): String = "\"${value.toString().replace("\"", "\"\"")}\""
}
