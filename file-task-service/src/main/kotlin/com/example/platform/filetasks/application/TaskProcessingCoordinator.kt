package com.example.platform.filetasks.application

import com.example.platform.filetasks.config.FileTaskProcessingProperties
import com.example.platform.filetasks.domain.FileTask
import com.example.platform.filetasks.domain.port.FileTaskProcessor
import jakarta.annotation.PreDestroy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

@Component
class TaskProcessingCoordinator(
    private val taskService: FileTaskService,
    private val processor: FileTaskProcessor,
    private val properties: FileTaskProcessingProperties,
) {
    private val running = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val semaphore = Semaphore(properties.maxConcurrency)
    private val jobs = ConcurrentHashMap<UUID, Job>()

    @Volatile
    private var pollJob: Job? = null

    @EventListener(ApplicationReadyEvent::class)
    fun autoStart() {
        if (properties.autoStart) {
            start()
        }
    }

    fun start(): ProcessingStatus {
        val startedNow = running.compareAndSet(false, true)
        if (startedNow) {
            pollJob = scope.launch { pollLoop() }
        }
        return status(startedNow)
    }

    fun status(startedNow: Boolean = false): ProcessingStatus =
        ProcessingStatus(
            started = startedNow,
            running = running.get(),
            activeTasks = jobs.size,
            maxConcurrency = properties.maxConcurrency,
        )

    fun cancel(taskId: UUID) {
        jobs[taskId]?.cancel(CancellationException("Task was cancelled by user"))
    }

    @PreDestroy
    fun stop() {
        running.set(false)
        runBlocking {
            pollJob?.cancel()
            jobs.values.forEach { it.cancel(CancellationException("Application is shutting down")) }
        }
        scope.cancel()
    }

    private suspend fun pollLoop() {
        while (scope.isActive && running.get()) {
            val availablePermits = semaphore.availablePermits
            if (availablePermits <= 0) {
                delay(properties.pollInterval.toMillis())
                continue
            }

            val tasks = taskService.claimNextQueued(availablePermits)
            if (tasks.isEmpty()) {
                delay(properties.pollInterval.toMillis())
                continue
            }

            tasks.forEach { schedule(it) }
        }
    }

    private fun schedule(task: FileTask) {
        val job = scope.launch {
            semaphore.withPermit {
                try {
                    val result = processor.process(task)
                    taskService.completeProcessing(task.id, result)
                } catch (exception: CancellationException) {
                    taskService.interruptProcessing(task.id, exception.message ?: "Processing was cancelled")
                    throw exception
                } catch (exception: Exception) {
                    taskService.failProcessing(task.id, exception)
                } finally {
                    jobs.remove(task.id)
                }
            }
        }
        jobs[task.id] = job
    }
}

data class ProcessingStatus(
    val started: Boolean,
    val running: Boolean,
    val activeTasks: Int,
    val maxConcurrency: Int,
)
