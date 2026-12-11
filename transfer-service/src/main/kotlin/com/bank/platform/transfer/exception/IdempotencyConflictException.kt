package com.bank.platform.transfer.exception

/** Тот же Idempotency-Key использован с другим телом запроса. */
class IdempotencyConflictException(idempotencyKey: String) : RuntimeException(
	"Idempotency-Key '$idempotencyKey' уже использован с другим телом запроса",
)
