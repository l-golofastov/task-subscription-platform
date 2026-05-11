package com.example.platform.filetasks.integration

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.example.platform.common.pagination.PageResponse
import com.example.platform.filetasks.domain.TaskStatus
import com.example.platform.filetasks.infrastructure.web.CreateTaskRequest
import com.example.platform.filetasks.infrastructure.web.ProcessingStatusResponse
import com.example.platform.filetasks.infrastructure.web.TaskEventResponse
import com.example.platform.filetasks.infrastructure.web.TaskResponse
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.fail
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestMethodOrder
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.http.HttpStatus
import org.springframework.http.client.ClientHttpResponse
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.web.client.ResponseErrorHandler
import org.springframework.web.client.RestTemplate
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import java.io.IOException
import java.util.UUID

@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "file-task.processing.max-concurrency=2",
        "file-task.processing.batch-size=2",
        "file-task.processing.max-attempts=1",
        "file-task.processing.retry-delay=10ms",
        "file-task.processing.poll-interval=50ms",
        "file-task.processing.simulated-duration=10ms",
        "file-task.processing.stale-check-delay-ms=60000",
        "file-task.processing.auto-start=false",
    ],
)
class FileTaskHttpIntegrationTest {
    @LocalServerPort
    private var port: Int = 0

    private val objectMapper = jacksonObjectMapper().findAndRegisterModules()
    private lateinit var restTemplate: RestTemplate

    @BeforeEach
    fun setUpRestTemplate() {
        restTemplate = RestTemplate().apply {
            errorHandler = NoOpResponseErrorHandler
        }
    }

    @Test
    @Order(1)
    fun `creates lists cancels and returns task events`() {
        val created = createTask(type = "OCR", priority = 50)

        assertThat(created.status).isEqualTo(TaskStatus.QUEUED)

        val page = exchange(
            url("/api/tasks?status=QUEUED&type=OCR&page=0&size=10&sort=priority,desc"),
            HttpMethod.GET,
            object : TypeReference<PageResponse<TaskResponse>>() {},
        )

        assertThat(page.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(page.body?.content?.map { it.id }).contains(created.id)

        val cancelled = post(
            url("/api/tasks/${created.id}/cancel"),
            HttpEntity.EMPTY,
            TaskResponse::class.java,
        )

        assertThat(cancelled.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(cancelled.body?.status).isEqualTo(TaskStatus.CANCELLED)

        val events = exchange(
            url("/api/tasks/${created.id}/events"),
            HttpMethod.GET,
            object : TypeReference<List<TaskEventResponse>>() {},
        )

        assertThat(events.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(events.body?.map { it.type.name })
            .contains("TASK_CREATED", "TASK_CANCELLED")
    }

    @Test
    @Order(2)
    fun `processes queued task to completion`() {
        val created = createTask(type = "IMAGE_RESIZE", priority = 100)

        val started = post(
            url("/api/tasks/processing/start"),
            HttpEntity.EMPTY,
            ProcessingStatusResponse::class.java,
        )

        assertThat(started.statusCode).isEqualTo(HttpStatus.ACCEPTED)
        assertThat(started.body?.running).isTrue()

        val completed = awaitStatus(created.id, TaskStatus.COMPLETED)

        assertThat(completed.result).containsEntry("status", "processed")
        assertThat(completed.attemptCount).isEqualTo(1)
    }

    @Test
    @Order(3)
    fun `stores processing errors and supports manual retry`() {
        post(
            url("/api/tasks/processing/start"),
            HttpEntity.EMPTY,
            ProcessingStatusResponse::class.java,
        )
        val created = createTask(
            type = "ARCHIVE_SCAN",
            priority = 10,
            metadata = mapOf("forceFailure" to "true"),
        )

        val failed = awaitStatus(created.id, TaskStatus.FAILED)

        assertThat(failed.lastError).isEqualTo("Forced processing failure")
        assertThat(failed.attemptCount).isEqualTo(1)

        val retry = post(
            url("/api/tasks/${created.id}/retry"),
            HttpEntity.EMPTY,
            TaskResponse::class.java,
        )

        assertThat(retry.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(retry.body?.status).isEqualTo(TaskStatus.QUEUED)
        assertThat(retry.body?.lastError).isNull()
    }

    private fun createTask(
        type: String,
        priority: Int,
        metadata: Map<String, String> = emptyMap(),
    ): TaskResponse {
        val response = post(
            url("/api/tasks"),
            jsonEntity(
                CreateTaskRequest(
                    type = type,
                    fileName = "$type.dat",
                    filePath = "/data/$type.dat",
                    contentType = "application/octet-stream",
                    sizeBytes = 4096,
                    priority = priority,
                    metadata = metadata,
                ),
            ),
            TaskResponse::class.java,
        )
        assertThat(response.statusCode).isEqualTo(HttpStatus.CREATED)
        return response.body ?: fail("Create task response body is empty")
    }

    private fun jsonEntity(body: Any): HttpEntity<String> =
        HttpEntity(
            objectMapper.writeValueAsString(body),
            HttpHeaders().apply { contentType = MediaType.APPLICATION_JSON },
        )

    private fun <T : Any> post(url: String, request: HttpEntity<*>, type: Class<T>): ResponseEntity<T> =
        parse(restTemplate.postForEntity(url, request, String::class.java), type)

    private fun <T : Any> exchange(url: String, method: HttpMethod, type: TypeReference<T>): ResponseEntity<T> =
        parse(restTemplate.exchange(url, method, HttpEntity.EMPTY, String::class.java), type)

    private fun <T : Any> parse(response: ResponseEntity<String>, type: Class<T>): ResponseEntity<T> =
        ResponseEntity.status(response.statusCode)
            .headers(response.headers)
            .body(response.body?.let { objectMapper.readValue(it, type) })

    private fun <T : Any> parse(response: ResponseEntity<String>, type: TypeReference<T>): ResponseEntity<T> =
        ResponseEntity.status(response.statusCode)
            .headers(response.headers)
            .body(response.body?.let { objectMapper.readValue(it, type) })

    private fun awaitStatus(id: UUID, expected: TaskStatus): TaskResponse {
        repeat(80) {
            val task = getTask(id)
            if (task.status == expected) {
                return task
            }
            Thread.sleep(100)
        }
        val latest = getTask(id)
        fail<Any>("Task $id did not reach $expected, latest status was ${latest.status}")
        throw IllegalStateException("unreachable")
    }

    private fun getTask(id: UUID): TaskResponse =
        checkNotNull(parse(restTemplate.getForEntity(url("/api/tasks/$id"), String::class.java), TaskResponse::class.java).body) {
            "Task $id response body is empty"
        }

    private fun url(path: String): String = "http://localhost:$port$path"

    private object NoOpResponseErrorHandler : ResponseErrorHandler {
        override fun hasError(response: ClientHttpResponse): Boolean = false

        @Throws(IOException::class)
        override fun handleError(url: java.net.URI, method: HttpMethod, response: ClientHttpResponse) = Unit
    }

    companion object {
        @Container
        @JvmStatic
        private val postgres = PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("file_tasks")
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
