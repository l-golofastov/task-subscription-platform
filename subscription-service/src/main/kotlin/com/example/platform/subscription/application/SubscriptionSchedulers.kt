package com.example.platform.subscription.application

import com.example.platform.subscription.config.SubscriptionCoroutineScope
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class SubscriptionSchedulers(
    private val coroutineScope: SubscriptionCoroutineScope,
    private val subscriptionService: SubscriptionApplicationService,
    private val notificationService: SubscriptionNotificationService,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(
        fixedDelayString = "\${subscription.scheduler.expiration-delay-ms:3600000}",
        initialDelayString = "\${subscription.scheduler.initial-delay-ms:30000}",
    )
    fun expireOverdueSubscriptions() {
        coroutineScope.launch {
            runCatching { subscriptionService.expireOverdueSubscriptions() }
                .onSuccess { count ->
                    if (count > 0) {
                        logger.info("Expired {} overdue subscriptions", count)
                    }
                }
                .onFailure { error -> logger.error("Failed to expire overdue subscriptions", error) }
        }
    }

    @Scheduled(
        fixedDelayString = "\${subscription.scheduler.notification-delay-ms:60000}",
        initialDelayString = "\${subscription.scheduler.initial-delay-ms:30000}",
    )
    fun sendDueNotifications() {
        coroutineScope.launch {
            runCatching { notificationService.markDueNotificationsAsSent() }
                .onSuccess { count ->
                    if (count > 0) {
                        logger.info("Marked {} subscription notifications as sent", count)
                    }
                }
                .onFailure { error -> logger.error("Failed to mark subscription notifications as sent", error) }
        }
    }
}
