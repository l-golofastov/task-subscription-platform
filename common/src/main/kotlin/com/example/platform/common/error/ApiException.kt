package com.example.platform.common.error

import org.springframework.http.HttpStatus

open class ApiException(
    val errorCode: String,
    val status: HttpStatus,
    override val message: String,
) : RuntimeException(message)

class NotFoundException(resource: String, id: Any) : ApiException(
    errorCode = "NOT_FOUND",
    status = HttpStatus.NOT_FOUND,
    message = "$resource with id '$id' was not found",
)

class ConflictException(message: String) : ApiException(
    errorCode = "CONFLICT",
    status = HttpStatus.CONFLICT,
    message = message,
)

class BadRequestException(message: String) : ApiException(
    errorCode = "BAD_REQUEST",
    status = HttpStatus.BAD_REQUEST,
    message = message,
)
