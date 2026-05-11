package com.example.platform.subscription.integration

import com.example.platform.common.pagination.PageResponse
import com.example.platform.subscription.api.ChangeSubscriptionStatusRequest
import com.example.platform.subscription.api.CreateSubscriptionRequest
import com.example.platform.subscription.api.SubscriptionResponse
import com.example.platform.subscription.api.SubscriptionStatisticsResponse
import com.example.platform.subscription.api.SubscriptionStatusHistoryResponse
import com.example.platform.subscription.domain.model.SubscriptionStatus
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.fail
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.http.client.ClientHttpResponse
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.web.client.ResponseErrorHandler
import org.springframework.web.client.RestTemplate
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

@Testcontainers
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "subscription.scheduler.expiration-delay-ms=600000",
        "subscription.scheduler.notification-delay-ms=600000",
        "subscription.scheduler.initial-delay-ms=600000",
    ],
)
class SubscriptionHttpIntegrationTest {
    @LocalServerPort
    private var port: Int = 0

    private val objectMapper = jacksonObjectMapper().findAndRegisterModules()

    private lateinit var restTemplate: RestTemplate

    @BeforeEach
    fun setUpRestTemplate() {
        restTemplate = RestTemplate(JdkClientHttpRequestFactory()).apply {
            errorHandler = NoOpResponseErrorHandler
        }
    }

    @Test
    fun `creates searches pauses cancels and exports subscriptions`() {
        val userId = UUID.randomUUID()
        val created = createSubscription(userId = userId, serviceCode = "video")

        assertThat(created.status).isEqualTo(SubscriptionStatus.ACTIVE)

        val page = exchange(
            url("/api/subscriptions?userId=$userId&service=video&status=ACTIVE&page=0&size=10"),
            HttpMethod.GET,
            object : TypeReference<PageResponse<SubscriptionResponse>>() {},
        )
        assertThat(page.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(page.body?.content?.map { it.id }).contains(created.id)

        val activeByUser = exchange(
            url("/api/users/$userId/subscriptions/active"),
            HttpMethod.GET,
            object : TypeReference<List<SubscriptionResponse>>() {},
        )
        assertThat(activeByUser.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(activeByUser.body?.map { it.id }).contains(created.id)

        val paused = post(
            url("/api/subscriptions/${created.id}/pause"),
            HttpEntity.EMPTY,
            SubscriptionResponse::class.java,
        )
        assertThat(paused.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(paused.body?.status).isEqualTo(SubscriptionStatus.PAUSED)

        val reactivated = exchange(
            url("/api/subscriptions/${created.id}/status"),
            HttpMethod.PATCH,
            jsonEntity(ChangeSubscriptionStatusRequest(SubscriptionStatus.ACTIVE, "USER_RESUMED")),
            SubscriptionResponse::class.java,
        )
        assertThat(reactivated.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(reactivated.body?.status).isEqualTo(SubscriptionStatus.ACTIVE)

        val cancelled = post(
            url("/api/subscriptions/${created.id}/cancel"),
            HttpEntity.EMPTY,
            SubscriptionResponse::class.java,
        )
        assertThat(cancelled.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(cancelled.body?.status).isEqualTo(SubscriptionStatus.CANCELLED)

        val history = exchange(
            url("/api/subscriptions/${created.id}/history"),
            HttpMethod.GET,
            object : TypeReference<List<SubscriptionStatusHistoryResponse>>() {},
        )
        assertThat(history.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(history.body?.map { it.toStatus })
            .contains(
                SubscriptionStatus.ACTIVE,
                SubscriptionStatus.PAUSED,
                SubscriptionStatus.CANCELLED,
            )

        val statistics = get(
            url("/api/subscriptions/statistics"),
            SubscriptionStatisticsResponse::class.java,
        )
        assertThat(statistics.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(statistics.body?.cancelled).isGreaterThanOrEqualTo(1)

        val csv = restTemplate.getForEntity(
            url("/api/subscriptions/export.csv?userId=$userId"),
            String::class.java,
        )
        assertThat(csv.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(csv.body).contains("serviceCode", "video", created.id.toString())
    }

    @Test
    fun `rejects invalid subscription dates`() {
        val response = restTemplate.postForEntity(
            url("/api/subscriptions"),
            jsonEntity(CreateSubscriptionRequest(
                userId = UUID.randomUUID(),
                serviceCode = "music",
                tariffName = "premium",
                startDate = LocalDate.now().plusDays(10),
                endDate = LocalDate.now().plusDays(1),
                price = BigDecimal("499.00"),
                currency = "RUB",
            )),
            String::class.java,
        )

        assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
    }

    private fun createSubscription(userId: UUID, serviceCode: String): SubscriptionResponse {
        val response = post(
            url("/api/subscriptions"),
            jsonEntity(CreateSubscriptionRequest(
                userId = userId,
                serviceCode = serviceCode,
                tariffName = "premium",
                startDate = LocalDate.now(),
                endDate = LocalDate.now().plusMonths(1),
                price = BigDecimal("799.00"),
                currency = "RUB",
            )),
            SubscriptionResponse::class.java,
        )

        assertThat(response.statusCode).isEqualTo(HttpStatus.CREATED)
        return response.body ?: fail("Create subscription response body is empty")
    }

    private fun url(path: String): String = "http://localhost:$port$path"

    private fun jsonEntity(body: Any): HttpEntity<String> =
        HttpEntity(
            objectMapper.writeValueAsString(body),
            HttpHeaders().apply { contentType = MediaType.APPLICATION_JSON },
        )

    private fun <T : Any> get(url: String, type: Class<T>): ResponseEntity<T> =
        parse(restTemplate.getForEntity(url, String::class.java), type)

    private fun <T : Any> post(url: String, request: HttpEntity<*>, type: Class<T>): ResponseEntity<T> =
        parse(restTemplate.postForEntity(url, request, String::class.java), type)

    private fun <T : Any> exchange(url: String, method: HttpMethod, type: TypeReference<T>): ResponseEntity<T> =
        parse(restTemplate.exchange(url, method, HttpEntity.EMPTY, String::class.java), type)

    private fun <T : Any> exchange(
        url: String,
        method: HttpMethod,
        request: HttpEntity<*>,
        type: Class<T>,
    ): ResponseEntity<T> =
        parse(restTemplate.exchange(url, method, request, String::class.java), type)

    private fun <T : Any> parse(response: ResponseEntity<String>, type: Class<T>): ResponseEntity<T> =
        ResponseEntity
            .status(response.statusCode)
            .headers(response.headers)
            .body(response.body?.let { objectMapper.readValue(it, type) })

    private fun <T : Any> parse(response: ResponseEntity<String>, type: TypeReference<T>): ResponseEntity<T> =
        ResponseEntity
            .status(response.statusCode)
            .headers(response.headers)
            .body(response.body?.let { objectMapper.readValue(it, type) })

    private object NoOpResponseErrorHandler : ResponseErrorHandler {
        override fun hasError(response: ClientHttpResponse): Boolean = false

        @Throws(IOException::class)
        override fun handleError(url: java.net.URI, method: HttpMethod, response: ClientHttpResponse) = Unit
    }

    companion object {
        @Container
        @JvmStatic
        private val postgres = PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("subscriptions")
            .withUsername("app")
            .withPassword("app")

        @DynamicPropertySource
        @JvmStatic
        fun registerProperties(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url", postgres::getJdbcUrl)
            registry.add("spring.datasource.username", postgres::getUsername)
            registry.add("spring.datasource.password", postgres::getPassword)
        }
    }
}
