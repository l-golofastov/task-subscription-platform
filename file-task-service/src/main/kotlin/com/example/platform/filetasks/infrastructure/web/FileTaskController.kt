package com.example.platform.filetasks.infrastructure.web

import com.example.platform.common.error.BadRequestException
import com.example.platform.common.pagination.PageResponse
import com.example.platform.filetasks.application.FileTaskService
import com.example.platform.filetasks.application.TaskProcessingCoordinator
import com.example.platform.filetasks.domain.SortDirection
import com.example.platform.filetasks.domain.TaskSearchCriteria
import com.example.platform.filetasks.domain.TaskSort
import com.example.platform.filetasks.domain.TaskSortField
import com.example.platform.filetasks.domain.TaskStatus
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.util.UUID

@Validated
@RestController
@RequestMapping("/api/tasks")
class FileTaskController(
    private val taskService: FileTaskService,
    private val coordinator: TaskProcessingCoordinator,
) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@Valid @RequestBody request: CreateTaskRequest): TaskResponse =
        taskService.create(request.toCommand()).toResponse()

    @GetMapping("/{id}")
    fun get(@PathVariable id: UUID): TaskResponse =
        taskService.get(id).toResponse()

    @GetMapping
    fun list(
        @RequestParam(required = false) status: TaskStatus?,
        @RequestParam(required = false)
        @Size(max = 64)
        type: String?,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
        createdFrom: Instant?,
        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
        createdTo: Instant?,
        @RequestParam(defaultValue = "0")
        @Min(0)
        page: Int,
        @RequestParam(defaultValue = "20")
        @Min(1)
        @Max(100)
        size: Int,
        @RequestParam(defaultValue = "createdAt,desc")
        sort: List<String>,
    ): PageResponse<TaskResponse> {
        val result = taskService.search(
            TaskSearchCriteria(
                status = status,
                type = type?.trim()?.takeIf { it.isNotEmpty() },
                createdFrom = createdFrom,
                createdTo = createdTo,
                page = page,
                size = size,
                sort = parseSort(sort),
            ),
        )
        return PageResponse(
            content = result.content.map { it.toResponse() },
            page = result.page,
            size = result.size,
            totalElements = result.totalElements,
            totalPages = result.totalPages,
        )
    }

    @PostMapping("/{id}/cancel")
    fun cancel(@PathVariable id: UUID): TaskResponse {
        val task = taskService.cancel(id)
        coordinator.cancel(id)
        return task.toResponse()
    }

    @PostMapping("/processing/start")
    fun startProcessing(): ResponseEntity<ProcessingStatusResponse> =
        ResponseEntity.accepted().body(coordinator.start().toResponse())

    @PostMapping("/{id}/retry")
    fun retry(@PathVariable id: UUID): TaskResponse =
        taskService.retry(id).toResponse()

    @GetMapping("/{id}/events")
    fun events(@PathVariable id: UUID): List<TaskEventResponse> =
        taskService.events(id).map { it.toResponse() }

    private fun parseSort(rawSort: List<String>): List<TaskSort> {
        val tokens = rawSort.ifEmpty { listOf("createdAt", "desc") }
            .flatMap { it.split(",") }
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (tokens.isEmpty()) {
            throw BadRequestException("Sort field must not be blank")
        }

        val result = mutableListOf<TaskSort>()
        var index = 0
        while (index < tokens.size) {
            val fieldName = tokens[index++]
            val field = TaskSortField.fromApiName(fieldName)
                ?: throw BadRequestException("Unsupported sort field '$fieldName'")
            val direction = tokens.getOrNull(index)
                ?.takeIf { it.isSortDirection() }
                ?.also { index++ }
                ?.toSortDirection()
                ?: SortDirection.ASC

            result += TaskSort(field = field, direction = direction)
        }

        return result
    }

    private fun String.isSortDirection(): Boolean =
        lowercase() == "asc" || lowercase() == "desc"

    private fun String.toSortDirection(): SortDirection =
        when (lowercase()) {
            "asc" -> SortDirection.ASC
            "desc" -> SortDirection.DESC
            else -> throw BadRequestException("Unsupported sort direction '$this'")
        }
}
