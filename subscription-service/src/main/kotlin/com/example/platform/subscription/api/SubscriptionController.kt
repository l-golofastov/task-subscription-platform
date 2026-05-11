package com.example.platform.subscription.api

import com.example.platform.common.pagination.PageResponse
import com.example.platform.common.pagination.toPageResponse
import com.example.platform.subscription.application.SubscriptionApplicationService
import com.example.platform.subscription.domain.model.SubscriptionStatus
import com.example.platform.subscription.domain.port.SubscriptionSearchCriteria
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springdoc.core.annotations.ParameterObject
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.web.PageableDefault
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.net.URI
import java.time.LocalDate
import java.util.UUID

@Validated
@RestController
@RequestMapping("/api")
@Tag(name = "Subscriptions")
class SubscriptionController(
    private val subscriptionService: SubscriptionApplicationService,
) {
    @PostMapping("/subscriptions")
    @Operation(summary = "Create subscription")
    fun create(@Valid @RequestBody request: CreateSubscriptionRequest): ResponseEntity<SubscriptionResponse> {
        val response = subscriptionService.create(request.toCommand()).toResponse()
        return ResponseEntity
            .created(URI.create("/api/subscriptions/${response.id}"))
            .body(response)
    }

    @PatchMapping("/subscriptions/{id}/status")
    @Operation(summary = "Change subscription status")
    fun changeStatus(
        @PathVariable id: UUID,
        @Valid @RequestBody request: ChangeSubscriptionStatusRequest,
    ): SubscriptionResponse =
        subscriptionService.changeStatus(id, request.toCommand()).toResponse()

    @GetMapping("/subscriptions/{id}")
    @Operation(summary = "Get subscription by id")
    fun get(@PathVariable id: UUID): SubscriptionResponse =
        subscriptionService.get(id).toResponse()

    @GetMapping("/subscriptions")
    @Operation(summary = "Search subscriptions")
    fun search(
        @RequestParam(required = false) userId: UUID?,
        @RequestParam(required = false) service: String?,
        @RequestParam(required = false) status: SubscriptionStatus?,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        fromDate: LocalDate?,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        toDate: LocalDate?,
        @ParameterObject
        @PageableDefault(size = 20, sort = ["createdAt"], direction = Sort.Direction.DESC)
        pageable: Pageable,
    ): PageResponse<SubscriptionResponse> =
        subscriptionService
            .search(
                criteria = SubscriptionSearchCriteria(
                    userId = userId,
                    service = service,
                    status = status,
                    fromDate = fromDate,
                    toDate = toDate,
                ),
                pageable = pageable,
            )
            .map { it.toResponse() }
            .toPageResponse()

    @PostMapping("/subscriptions/{id}/cancel")
    @Operation(summary = "Cancel subscription")
    fun cancel(@PathVariable id: UUID): SubscriptionResponse =
        subscriptionService.cancel(id).toResponse()

    @PostMapping("/subscriptions/{id}/pause")
    @Operation(summary = "Pause subscription")
    fun pause(@PathVariable id: UUID): SubscriptionResponse =
        subscriptionService.pause(id).toResponse()

    @GetMapping("/users/{userId}/subscriptions/active")
    @Operation(summary = "Get active user subscriptions")
    fun activeByUser(@PathVariable userId: UUID): List<SubscriptionResponse> =
        subscriptionService.findActiveByUserId(userId).map { it.toResponse() }

    @GetMapping("/subscriptions/{id}/history")
    @Operation(summary = "Get subscription status history")
    fun history(@PathVariable id: UUID): List<SubscriptionStatusHistoryResponse> =
        subscriptionService.history(id).map { it.toResponse() }

    @GetMapping("/subscriptions/statistics")
    @Operation(summary = "Get subscription statistics")
    fun statistics(): SubscriptionStatisticsResponse =
        subscriptionService.statistics().toResponse()

    @GetMapping("/subscriptions/export.csv", produces = ["text/csv"])
    @Operation(summary = "Export subscriptions to CSV")
    fun exportCsv(
        @RequestParam(required = false) userId: UUID?,
        @RequestParam(required = false) service: String?,
        @RequestParam(required = false) status: SubscriptionStatus?,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        fromDate: LocalDate?,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        toDate: LocalDate?,
        @RequestParam(defaultValue = "createdAt,desc") sort: String,
    ): ResponseEntity<String> {
        val csv = subscriptionService.exportCsv(
            criteria = SubscriptionSearchCriteria(
                userId = userId,
                service = service,
                status = status,
                fromDate = fromDate,
                toDate = toDate,
            ),
            sort = sort.toSort(),
        )

        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"subscriptions.csv\"")
            .body(csv)
    }

    private fun String.toSort(): Sort {
        val parts = split(",").map { it.trim() }.filter { it.isNotBlank() }
        val property = parts.firstOrNull() ?: "createdAt"
        val direction = parts.getOrNull(1)
            ?.let { Sort.Direction.fromOptionalString(it).orElse(Sort.Direction.ASC) }
            ?: Sort.Direction.ASC
        return Sort.by(direction, property)
    }
}
