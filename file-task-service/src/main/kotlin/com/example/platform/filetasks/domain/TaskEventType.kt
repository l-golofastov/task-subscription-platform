package com.example.platform.filetasks.domain

enum class TaskEventType {
    TASK_CREATED,
    TASK_CLAIMED,
    TASK_COMPLETED,
    TASK_FAILED,
    TASK_CANCELLED,
    TASK_RETRY_SCHEDULED,
    TASK_STALE_REQUEUED,
    TASK_STALE_FAILED,
    TASK_INTERRUPTED,
    TASK_IGNORED,
}
