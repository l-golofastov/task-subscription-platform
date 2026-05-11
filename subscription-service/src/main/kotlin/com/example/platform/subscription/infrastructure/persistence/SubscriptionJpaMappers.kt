package com.example.platform.subscription.infrastructure.persistence

import com.example.platform.subscription.domain.model.Subscription
import com.example.platform.subscription.domain.model.SubscriptionNotification
import com.example.platform.subscription.domain.model.SubscriptionStatusHistory

fun SubscriptionJpaEntity.toDomain(): Subscription =
    Subscription(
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

fun Subscription.toEntity(): SubscriptionJpaEntity =
    SubscriptionJpaEntity(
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

fun SubscriptionStatusHistoryJpaEntity.toDomain(): SubscriptionStatusHistory =
    SubscriptionStatusHistory(
        id = id,
        subscriptionId = subscriptionId,
        fromStatus = fromStatus,
        toStatus = toStatus,
        reason = reason,
        changedAt = changedAt,
    )

fun SubscriptionStatusHistory.toEntity(): SubscriptionStatusHistoryJpaEntity =
    SubscriptionStatusHistoryJpaEntity(
        id = id,
        subscriptionId = subscriptionId,
        fromStatus = fromStatus,
        toStatus = toStatus,
        reason = reason,
        changedAt = changedAt,
    )

fun SubscriptionNotificationJpaEntity.toDomain(): SubscriptionNotification =
    SubscriptionNotification(
        id = id,
        subscriptionId = subscriptionId,
        type = type,
        plannedAt = plannedAt,
        status = status,
        sentAt = sentAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun SubscriptionNotification.toEntity(): SubscriptionNotificationJpaEntity =
    SubscriptionNotificationJpaEntity(
        id = id,
        subscriptionId = subscriptionId,
        type = type,
        plannedAt = plannedAt,
        status = status,
        sentAt = sentAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
