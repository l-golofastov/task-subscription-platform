package com.example.platform.filetasks.application

import com.example.platform.filetasks.config.FileTaskProcessingProperties
import com.example.platform.filetasks.domain.FileTask
import com.example.platform.filetasks.domain.TaskProcessingResult
import com.example.platform.filetasks.domain.port.FileTaskProcessor
import kotlinx.coroutines.delay
import org.springframework.stereotype.Component
import java.time.Clock

@Component
class SimulatedFileTaskProcessor(
    private val clock: Clock,
    private val properties: FileTaskProcessingProperties,
) : FileTaskProcessor {
    override suspend fun process(task: FileTask): TaskProcessingResult {
        val delayMillis = task.metadata["processingMillis"]?.toLongOrNull()
            ?: properties.simulatedDuration.toMillis()
        if (delayMillis > 0) {
            delay(delayMillis)
        }

        if (task.metadata["forceFailure"]?.toBooleanStrictOrNull() == true) {
            throw IllegalStateException("Forced processing failure")
        }

        return TaskProcessingResult(
            values = mapOf(
                "status" to "processed",
                "taskId" to task.id.toString(),
                "type" to task.type,
                "fileName" to task.fileName,
                "processedAt" to clock.instant().toString(),
                "attempt" to task.attemptCount.toString(),
            ),
        )
    }
}
