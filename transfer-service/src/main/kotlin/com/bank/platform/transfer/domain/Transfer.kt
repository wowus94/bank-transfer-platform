package com.bank.platform.transfer.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/**
 * Перевод между счетами. Схема уже создана Flyway (V1__init_schema.sql),
 * Hibernate работает в режиме `validate`, поэтому имена и типы колонок
 * здесь должны совпадать с миграцией.
 */
@Entity
@Table(name = "transfers")
class Transfer(

	@Column(name = "source_account_id", nullable = false, updatable = false)
	var sourceAccountId: UUID,

	@Column(name = "target_account_id", nullable = false, updatable = false)
	var targetAccountId: UUID,

	@Column(name = "amount", nullable = false, precision = 19, scale = 2)
	var amount: BigDecimal,

	@Column(name = "currency", nullable = false, length = 3)
	var currency: String,

	@Column(name = "idempotency_key", nullable = false, updatable = false, length = 64)
	var idempotencyKey: String,

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	var status: TransferStatus = TransferStatus.PENDING,

	@Column(name = "description", length = 255)
	var description: String? = null,

	) {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	var id: UUID? = null

	/** Оптимистичная блокировка: колонка `version` в БД (`NOT NULL DEFAULT 0`). */
	@Version
	@Column(name = "version", nullable = false)
	var version: Long? = null

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	var createdAt: Instant? = null

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	var updatedAt: Instant? = null

	fun markCompleted() {
		status = TransferStatus.COMPLETED
	}

	fun markFailed() {
		status = TransferStatus.FAILED
	}

	fun markCancelled() {
		status = TransferStatus.CANCELLED
	}

	override fun toString(): String =
		"Transfer(id=$id, status=$status, amount=$amount $currency, idempotencyKey=$idempotencyKey)"
}
