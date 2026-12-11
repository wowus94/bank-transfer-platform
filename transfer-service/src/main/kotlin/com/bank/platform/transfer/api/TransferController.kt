package com.bank.platform.transfer.api

import com.bank.platform.transfer.api.dto.CreateTransferRequest
import com.bank.platform.transfer.api.dto.TransferResponse
import com.bank.platform.transfer.exception.InvalidTransferException
import com.bank.platform.transfer.service.TransferService
import jakarta.validation.Valid
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/**
 * REST API переводов. Шлюз проксирует сюда все пути под /api/transfers без
 * StripPrefix, поэтому пути объявлены полностью.
 */
@RestController
@RequestMapping("/api/transfers")
class TransferController(
	private val transferService: TransferService,
) {

	/**
	 * Создание перевода. Идемпотентность — заголовок `Idempotency-Key`
	 * (если не передан, генерируется новый, то есть запрос не идемпотентен).
	 *
	 * 201 — перевод создан, 200 — повтор с тем же ключом и телом,
	 * 409 — тот же ключ с другим телом.
	 */
	@PostMapping
	fun create(
		@RequestHeader(name = IDEMPOTENCY_KEY_HEADER, required = false) idempotencyKey: String?,
		@Valid @RequestBody request: CreateTransferRequest,
	): ResponseEntity<TransferResponse> {
		val key = resolveIdempotencyKey(idempotencyKey)
		val result = transferService.create(request, key)
		val body = TransferResponse.from(result.transfer)
		val status = if (result.created) HttpStatus.CREATED else HttpStatus.OK

		return ResponseEntity.status(status)
			.header(HttpHeaders.LOCATION, "/api/transfers/${body.id}")
			.body(body)
	}

	@GetMapping("/{id}")
	fun get(@PathVariable id: UUID): TransferResponse =
		TransferResponse.from(transferService.get(id))

	@GetMapping
	fun list(@RequestParam(required = false) sourceAccountId: UUID?): List<TransferResponse> {
		val transfers = if (sourceAccountId == null) {
			transferService.findRecent()
		} else {
			transferService.findBySourceAccountId(sourceAccountId)
		}
		return transfers.map(TransferResponse::from)
	}

	private fun resolveIdempotencyKey(header: String?): String {
		val key = header?.trim().orEmpty()
		if (key.isEmpty()) {
			return UUID.randomUUID().toString()
		}
		if (key.length > IDEMPOTENCY_KEY_MAX_LENGTH) {
			throw InvalidTransferException("Idempotency-Key: не более $IDEMPOTENCY_KEY_MAX_LENGTH символов")
		}
		return key
	}

	companion object {
		const val IDEMPOTENCY_KEY_HEADER = "Idempotency-Key"
		private const val IDEMPOTENCY_KEY_MAX_LENGTH = 64
	}
}
