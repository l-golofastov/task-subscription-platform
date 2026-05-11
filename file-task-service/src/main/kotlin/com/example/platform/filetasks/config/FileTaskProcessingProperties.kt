package com.example.platform.filetasks.config

import jakarta.validation.constraints.Min
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.time.Duration

@Validated
@ConfigurationProperties(prefix = "file-task.processing")
data class FileTaskProcessingProperties(
    @field:Min(1)
    var maxConcurrency: Int = 4,
    @field:Min(1)
    var batchSize: Int = 4,
    @field:Min(1)
    var maxAttempts: Int = 3,
    var retryDelay: Duration = Duration.ofSeconds(3),
    var pollInterval: Duration = Duration.ofMillis(500),
    var simulatedDuration: Duration = Duration.ofMillis(200),
    var staleTimeout: Duration = Duration.ofMinutes(5),
    @field:Min(100)
    var staleCheckDelayMs: Long = 30_000,
    var autoStart: Boolean = false,
)
