package com.example.platform.subscription.infrastructure.persistence

import com.example.platform.subscription.domain.model.Subscription
import com.example.platform.subscription.domain.model.SubscriptionStatus
import com.example.platform.subscription.domain.port.SubscriptionRepository
import com.example.platform.subscription.domain.port.SubscriptionSearchCriteria
import jakarta.persistence.criteria.Predicate
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

@Repository
class SubscriptionPersistenceAdapter(
    private val subscriptionJpaRepository: SubscriptionJpaRepository,
) : SubscriptionRepository {
    override fun save(subscription: Subscription): Subscription =
        subscriptionJpaRepository.save(subscription.toEntity()).toDomain()

    override fun findById(id: UUID): Subscription? =
        subscriptionJpaRepository.findById(id).map { it.toDomain() }.orElse(null)

    override fun search(criteria: SubscriptionSearchCriteria, pageable: Pageable): Page<Subscription> =
        subscriptionJpaRepository.findAll(criteria.toSpecification(), pageable).map { it.toDomain() }

    override fun findAll(criteria: SubscriptionSearchCriteria, sort: Sort): List<Subscription> =
        subscriptionJpaRepository.findAll(criteria.toSpecification(), sort).map { it.toDomain() }

    override fun findActiveByUserId(userId: UUID): List<Subscription> =
        subscriptionJpaRepository
            .findAllByUserIdAndStatusOrderByEndDateAscCreatedAtDesc(userId, SubscriptionStatus.ACTIVE)
            .map { it.toDomain() }

    override fun findEndingBeforeWithStatuses(
        endExclusive: LocalDate,
        statuses: Set<SubscriptionStatus>,
    ): List<Subscription> =
        subscriptionJpaRepository.findAllByStatusInAndEndDateBefore(statuses, endExclusive).map { it.toDomain() }

    override fun countByStatus(): Map<SubscriptionStatus, Long> =
        subscriptionJpaRepository.countGroupedByStatus().associate { it.getStatus() to it.getTotal() }

    override fun sumPriceByStatus(status: SubscriptionStatus): BigDecimal =
        subscriptionJpaRepository.sumPriceByStatus(status) ?: BigDecimal.ZERO

    private fun SubscriptionSearchCriteria.toSpecification(): Specification<SubscriptionJpaEntity> =
        Specification { root, _, criteriaBuilder ->
            val predicates = mutableListOf<Predicate>()

            userId?.let {
                predicates += criteriaBuilder.equal(root.get<UUID>("userId"), it)
            }
            service?.trim()?.takeIf { it.isNotBlank() }?.let {
                predicates += criteriaBuilder.equal(
                    criteriaBuilder.lower(root.get("serviceCode")),
                    it.lowercase(),
                )
            }
            status?.let {
                predicates += criteriaBuilder.equal(root.get<SubscriptionStatus>("status"), it)
            }
            fromDate?.let {
                predicates += criteriaBuilder.greaterThanOrEqualTo(root.get("endDate"), it)
            }
            toDate?.let {
                predicates += criteriaBuilder.lessThanOrEqualTo(root.get("startDate"), it)
            }

            criteriaBuilder.and(*predicates.toTypedArray())
        }
}
