package com.bank.platform.transfer.api.dto

import com.bank.platform.transfer.domain.Transfer
import com.bank.platform.transfer.domain.TransferStatus
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/** Ответ на запросы к /api/transfers. */
data class TransferResponse(
	val id: UUID,
	val sourceAccountId: UUID,
	val targetAccountId: UUID,
	val amount: BigDecimal,
	val currency: String,
	val status: TransferStatus,
	val idempotencyKey: String,
	val description: String?,
	val createdAt: Instant?,
	val updatedAt: Instant?,
) {
	companion object {
		fun from(transfer: Transfer): TransferResponse = TransferResponse(
			id = requireNotNull(transfer.id) { "У перевода нет id" },
			sourceAccountId = transfer.sourceAccountId,
			targetAccountId = transfer.targetAccountId,
			amount = transfer.amount,
			currency = transfer.currency,
			status = transfer.status,
			idempotencyKey = transfer.idempotencyKey,
			description = transfer.description,
			createdAt = transfer.createdAt,
			updatedAt = transfer.updatedAt,
		)
	}
}
