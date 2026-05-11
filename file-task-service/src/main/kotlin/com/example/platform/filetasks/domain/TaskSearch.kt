package com.example.platform.filetasks.domain

import java.time.Instant

data class TaskSearchCriteria(
    val status: TaskStatus?,
    val type: String?,
    val createdFrom: Instant?,
    val createdTo: Instant?,
    val page: Int,
    val size: Int,
    val sort: List<TaskSort>,
)

data class TaskSort(
    val field: TaskSortField,
    val direction: SortDirection,
)

enum class SortDirection {
    ASC,
    DESC,
}

enum class TaskSortField(val apiName: String) {
    CREATED_AT("createdAt"),
    UPDATED_AT("updatedAt"),
    COMPLETED_AT("completedAt"),
    PRIORITY("priority"),
    STATUS("status"),
    TYPE("type"),
    ATTEMPT_COUNT("attemptCount"),
    ;

    companion object {
        fun fromApiName(value: String): TaskSortField? =
            entries.firstOrNull { it.apiName == value }
    }
}

data class TaskPage<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)
