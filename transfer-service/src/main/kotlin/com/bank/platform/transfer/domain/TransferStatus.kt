package com.bank.platform.transfer.domain

/**
 * Жизненный цикл перевода. Значения совпадают с CHECK-ограничением
 * `chk_transfers_status` в transfer_db.transfers.
 */
enum class TransferStatus {
	PENDING,
	COMPLETED,
	FAILED,
	CANCELLED,
}
