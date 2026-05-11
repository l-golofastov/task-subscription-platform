package com.example.platform.filetasks.application

data class CreateTaskCommand(
    val type: String,
    val fileName: String,
    val filePath: String?,
    val contentType: String?,
    val sizeBytes: Long?,
    val priority: Int,
    val metadata: Map<String, String>,
)
