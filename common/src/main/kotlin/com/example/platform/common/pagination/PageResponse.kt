package com.example.platform.common.pagination

import org.springframework.data.domain.Page

data class PageResponse<T>(
    val content: List<T> = emptyList(),
    val page: Int = 0,
    val size: Int = 0,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
)

fun <T : Any> Page<T>.toPageResponse(): PageResponse<T> =
    PageResponse(
        content = content,
        page = number,
        size = size,
        totalElements = totalElements,
        totalPages = totalPages,
    )
