package com.bank.platform.transfer.service

import com.bank.platform.transfer.api.dto.CreateTransferRequest
import com.bank.platform.transfer.domain.Transfer
import com.bank.platform.transfer.exception.IdempotencyConflictException
import com.bank.platform.transfer.exception.InvalidTransferException
import com.bank.platform.transfer.exception.TransferNotFoundException
import com.bank.platform.transfer.repository.TransferRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.math.BigDecimal
import java.util.UUID

/**
 * Бизнес-логика переводов.
 *
 * Идемпотентность: ключ приходит в заголовке `Idempotency-Key`, хранится в
 * `transfers.idempotency_key` с UNIQUE-ограничением. Повторный запрос с тем же
 * ключом и тем же телом возвращает уже созданный перевод, с другим телом —
 * 409 Conflict.
 */
@Service
class TransferService(
	private val repository: TransferRepository,
	private val transactionTemplate: TransactionTemplate,
) {

	fun create(request: CreateTransferRequest, idempotencyKey: String): CreatedTransfer {
		val sourceAccountId = requireNotNull(request.sourceAccountId) { "sourceAccountId" }
		val targetAccountId = requireNotNull(request.targetAccountId) { "targetAccountId" }
		val amount = requireNotNull(request.amount) { "amount" }
		val currency = requireNotNull(request.currency) { "currency" }

		if (sourceAccountId == targetAccountId) {
			throw InvalidTransferException("sourceAccountId и targetAccountId должны различаться")
		}

		repository.findByIdempotencyKey(idempotencyKey)?.let { existing ->
			return replay(existing, sourceAccountId, targetAccountId, amount, currency, request.description)
		}

		val transfer = Transfer(
			sourceAccountId = sourceAccountId,
			targetAccountId = targetAccountId,
			amount = amount,
			currency = currency,
			idempotencyKey = idempotencyKey,
			description = request.description,
		)

		return try {
			val saved = transactionTemplate.execute { repository.saveAndFlush(transfer) }
			CreatedTransfer(transfer = requireNotNull(saved), created = true)
		} catch (ex: DataIntegrityViolationException) {
			// Гонка: параллельный запрос успел вставить перевод с этим же ключом.
			val existing = repository.findByIdempotencyKey(idempotencyKey) ?: throw ex
			replay(existing, sourceAccountId, targetAccountId, amount, currency, request.description)
		}
	}

	fun get(id: UUID): Transfer = repository.findById(id).orElseThrow { TransferNotFoundException(id) }

	fun findRecent(): List<Transfer> = repository.findTop100ByOrderByCreatedAtDesc()

	fun findBySourceAccountId(sourceAccountId: UUID): List<Transfer> =
		repository.findAllBySourceAccountIdOrderByCreatedAtDesc(sourceAccountId)

	private fun replay(
		existing: Transfer,
		sourceAccountId: UUID,
		targetAccountId: UUID,
		amount: BigDecimal,
		currency: String,
		description: String?,
	): CreatedTransfer {
		val sameRequest = existing.sourceAccountId == sourceAccountId &&
			existing.targetAccountId == targetAccountId &&
			existing.amount.compareTo(amount) == 0 &&
			existing.currency == currency &&
			existing.description == description

		if (!sameRequest) {
			throw IdempotencyConflictException(existing.idempotencyKey)
		}
		return CreatedTransfer(transfer = existing, created = false)
	}
}

/** created = true, если перевод создан этим вызовом (а не отдан из идемпотентного кэша). */
data class CreatedTransfer(val transfer: Transfer, val created: Boolean)
