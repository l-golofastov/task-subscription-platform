package com.example.platform.filetasks.domain.port

import com.example.platform.filetasks.domain.FileTask
import com.example.platform.filetasks.domain.TaskProcessingResult

interface FileTaskProcessor {
    suspend fun process(task: FileTask): TaskProcessingResult
}
