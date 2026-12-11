package com.bank.platform.transfer.exception

/** Переданные данные не проходят бизнес-валидацию. */
class InvalidTransferException(message: String) : RuntimeException(message)
