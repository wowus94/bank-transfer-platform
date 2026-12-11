package com.bank.platform.transfer.api.dto

import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

/** Тело запроса POST /api/transfers. */
data class CreateTransferRequest(

	@field:NotNull(message = "sourceAccountId обязателен")
	val sourceAccountId: UUID? = null,

	@field:NotNull(message = "targetAccountId обязателен")
	val targetAccountId: UUID? = null,

	@field:NotNull(message = "amount обязателен")
	@field:Positive(message = "amount должен быть больше нуля")
	@field:Digits(
		integer = 17,
		fraction = 2,
		message = "amount: не более 17 цифр до запятой и 2 после",
	)
	val amount: BigDecimal? = null,

	@field:NotNull(message = "currency обязательна")
	@field:Pattern(regexp = "[A-Z]{3}", message = "currency: три заглавные буквы, например RUB")
	val currency: String? = null,

	@field:Size(max = 255, message = "description: не более 255 символов")
	val description: String? = null,
)
