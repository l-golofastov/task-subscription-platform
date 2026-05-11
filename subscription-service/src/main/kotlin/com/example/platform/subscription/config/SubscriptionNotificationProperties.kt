package com.example.platform.subscription.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "subscription.notifications")
data class SubscriptionNotificationProperties(
    var reminderDaysBeforeEnd: Long = 3,
    var deliveryEnabled: Boolean = true,
)
