package com.example.platform.filetasks.application

import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class StaleTaskScheduler(
    private val taskService: FileTaskService,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedDelayString = "\${file-task.processing.stale-check-delay-ms:30000}")
    fun recoverStaleTasks() {
        val recovered = taskService.recoverStaleProcessing()
        if (recovered > 0) {
            logger.info("Recovered {} stale file tasks", recovered)
        }
    }
}
