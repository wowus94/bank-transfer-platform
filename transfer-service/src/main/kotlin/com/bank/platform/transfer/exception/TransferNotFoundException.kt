package com.bank.platform.transfer.exception

import java.util.UUID

/** Перевод с указанным id не найден. */
class TransferNotFoundException(id: UUID) : RuntimeException("Перевод $id не найден")
