package com.example.platform.filetasks

import com.example.platform.filetasks.config.FileTaskProcessingProperties
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableScheduling

@EnableScheduling
@SpringBootApplication(scanBasePackages = ["com.example.platform"])
@EnableConfigurationProperties(FileTaskProcessingProperties::class)
class FileTaskServiceApplication

fun main(args: Array<String>) {
    runApplication<FileTaskServiceApplication>(*args)
}
