package com.bank.platform.transfer.api

import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Интеграционные тесты REST-слоя: поднимается реальный контекст и PostgreSQL
 * из docker-compose. Каждый тест откатывается (@Transactional), поэтому данные
 * в transfer_db не накапливаются.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TransferControllerTests {

	@Autowired
	private lateinit var mockMvc: MockMvc

	@Test
	fun createReturnsPendingTransfer() {
		val sourceAccountId = UUID.randomUUID()
		val targetAccountId = UUID.randomUUID()
		val idempotencyKey = UUID.randomUUID().toString()

		mockMvc.perform(
			post(TRANSFERS_URL)
				.header(IDEMPOTENCY_KEY_HEADER, idempotencyKey)
				.contentType(MediaType.APPLICATION_JSON)
				.content(requestJson(sourceAccountId, targetAccountId)),
		)
			.andExpect(status().isCreated)
			.andExpect(header().string(HttpHeaders.LOCATION, startsWith("$TRANSFERS_URL/")))
			.andExpect(jsonPath("$.status").value("PENDING"))
			.andExpect(jsonPath("$.sourceAccountId").value(sourceAccountId.toString()))
			.andExpect(jsonPath("$.targetAccountId").value(targetAccountId.toString()))
			.andExpect(jsonPath("$.amount").value(150.0))
			.andExpect(jsonPath("$.currency").value("RUB"))
			.andExpect(jsonPath("$.idempotencyKey").value(idempotencyKey))
	}

	@Test
	fun repeatedRequestWithSameIdempotencyKeyReturnsExistingTransfer() {
		val sourceAccountId = UUID.randomUUID()
		val targetAccountId = UUID.randomUUID()
		val idempotencyKey = UUID.randomUUID().toString()
		val location = createTransfer(sourceAccountId, targetAccountId, idempotencyKey = idempotencyKey)

		mockMvc.perform(
			post(TRANSFERS_URL)
				.header(IDEMPOTENCY_KEY_HEADER, idempotencyKey)
				.contentType(MediaType.APPLICATION_JSON)
				.content(requestJson(sourceAccountId, targetAccountId)),
		)
			.andExpect(status().isOk)
			.andExpect(header().string(HttpHeaders.LOCATION, location))
			.andExpect(jsonPath("$.idempotencyKey").value(idempotencyKey))
			.andExpect(jsonPath("$.status").value("PENDING"))
	}

	@Test
	fun sameIdempotencyKeyWithDifferentPayloadReturnsConflict() {
		val sourceAccountId = UUID.randomUUID()
		val targetAccountId = UUID.randomUUID()
		val idempotencyKey = UUID.randomUUID().toString()
		createTransfer(sourceAccountId, targetAccountId, amount = "150.00", idempotencyKey = idempotencyKey)

		mockMvc.perform(
			post(TRANSFERS_URL)
				.header(IDEMPOTENCY_KEY_HEADER, idempotencyKey)
				.contentType(MediaType.APPLICATION_JSON)
				.content(requestJson(sourceAccountId, targetAccountId, amount = "999.99")),
		)
			.andExpect(status().isConflict)
			.andExpect(jsonPath("$.error").value("Conflict"))
	}

	@Test
	fun transferToSameAccountReturnsBadRequest() {
		val accountId = UUID.randomUUID()

		mockMvc.perform(
			post(TRANSFERS_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(requestJson(accountId, accountId)),
		)
			.andExpect(status().isBadRequest)
			.andExpect(jsonPath("$.message").value("sourceAccountId и targetAccountId должны различаться"))
	}

	@Test
	fun nonPositiveAmountReturnsBadRequestWithFieldDetails() {
		mockMvc.perform(
			post(TRANSFERS_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(requestJson(UUID.randomUUID(), UUID.randomUUID(), amount = "0")),
		)
			.andExpect(status().isBadRequest)
			.andExpect(jsonPath("$.details.amount").exists())
	}

	@Test
	fun invalidCurrencyReturnsBadRequestWithFieldDetails() {
		mockMvc.perform(
			post(TRANSFERS_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(requestJson(UUID.randomUUID(), UUID.randomUUID(), currency = "rub")),
		)
			.andExpect(status().isBadRequest)
			.andExpect(jsonPath("$.details.currency").exists())
	}

	@Test
	fun getReturnsTransferById() {
		val sourceAccountId = UUID.randomUUID()
		val targetAccountId = UUID.randomUUID()
		val location = createTransfer(sourceAccountId, targetAccountId)

		mockMvc.perform(get(location))
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.sourceAccountId").value(sourceAccountId.toString()))
			.andExpect(jsonPath("$.targetAccountId").value(targetAccountId.toString()))
			.andExpect(jsonPath("$.amount").value(150.0))
	}

	@Test
	fun getUnknownTransferReturnsNotFound() {
		mockMvc.perform(get("$TRANSFERS_URL/${UUID.randomUUID()}"))
			.andExpect(status().isNotFound)
			.andExpect(jsonPath("$.error").value("Not Found"))
	}

	@Test
	fun getWithMalformedIdReturnsBadRequest() {
		mockMvc.perform(get("$TRANSFERS_URL/not-a-uuid"))
			.andExpect(status().isBadRequest)
			.andExpect(jsonPath("$.status").value(400))
	}

	@Test
	fun listFiltersBySourceAccountId() {
		val sourceAccountId = UUID.randomUUID()
		createTransfer(sourceAccountId, UUID.randomUUID())
		createTransfer(sourceAccountId, UUID.randomUUID())

		mockMvc.perform(get(TRANSFERS_URL).param("sourceAccountId", sourceAccountId.toString()))
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.length()").value(2))
	}

	private fun createTransfer(
		sourceAccountId: UUID,
		targetAccountId: UUID,
		amount: String = "150.00",
		idempotencyKey: String = UUID.randomUUID().toString(),
	): String {
		val location = mockMvc.perform(
			post(TRANSFERS_URL)
				.header(IDEMPOTENCY_KEY_HEADER, idempotencyKey)
				.contentType(MediaType.APPLICATION_JSON)
				.content(requestJson(sourceAccountId, targetAccountId, amount)),
		)
			.andExpect(status().isCreated)
			.andReturn()
			.response
			.getHeader(HttpHeaders.LOCATION)

		return requireNotNull(location) { "Ответ 201 должен содержать заголовок Location" }
	}

	private fun requestJson(
		sourceAccountId: UUID,
		targetAccountId: UUID,
		amount: String = "150.00",
		currency: String = "RUB",
		description: String = "Оплата услуг",
	): String = buildString {
		append("{")
		append("\"sourceAccountId\":\"$sourceAccountId\",")
		append("\"targetAccountId\":\"$targetAccountId\",")
		append("\"amount\":$amount,")
		append("\"currency\":\"$currency\",")
		append("\"description\":\"$description\"")
		append("}")
	}

	companion object {
		private const val TRANSFERS_URL = "/api/transfers"
		private const val IDEMPOTENCY_KEY_HEADER = "Idempotency-Key"
	}
}
