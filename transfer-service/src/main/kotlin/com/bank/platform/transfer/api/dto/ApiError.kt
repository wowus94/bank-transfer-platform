package com.bank.platform.transfer.api.dto

import java.time.Instant

/** Единый формат ошибки (совпадает по стилю с ответом Spring Boot по умолчанию). */
data class ApiError(
	val timestamp: Instant,
	val status: Int,
	val error: String,
	val message: String,
	val path: String,
	val details: Map<String, String>? = null,
)
