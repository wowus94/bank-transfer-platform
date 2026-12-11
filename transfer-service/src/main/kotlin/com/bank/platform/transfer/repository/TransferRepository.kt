package com.bank.platform.transfer.repository

import com.bank.platform.transfer.domain.Transfer
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface TransferRepository : JpaRepository<Transfer, UUID> {

	/** Ключ идемпотентности уникален в БД (`uq_transfers_idempotency_key`). */
	fun findByIdempotencyKey(idempotencyKey: String): Transfer?

	/** Использует индекс `idx_transfers_source_account_id`. */
	fun findAllBySourceAccountIdOrderByCreatedAtDesc(sourceAccountId: UUID): List<Transfer>

	/** Последние 100 переводов — используется индекс `idx_transfers_created_at`. */
	fun findTop100ByOrderByCreatedAtDesc(): List<Transfer>
}
