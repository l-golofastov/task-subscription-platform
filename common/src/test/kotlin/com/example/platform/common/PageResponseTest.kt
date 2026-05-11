package com.example.platform.common

import com.example.platform.common.pagination.toPageResponse
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest

class PageResponseTest {

    @Test
    fun `maps Spring page metadata`() {
        val page = PageImpl(listOf("a", "b"), PageRequest.of(1, 2), 5)

        val response = page.toPageResponse()

        assertThat(response.content).containsExactly("a", "b")
        assertThat(response.page).isEqualTo(1)
        assertThat(response.size).isEqualTo(2)
        assertThat(response.totalElements).isEqualTo(5)
        assertThat(response.totalPages).isEqualTo(3)
    }
}
