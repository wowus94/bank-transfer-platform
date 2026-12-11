package com.bank.platform.transfer.api

import com.bank.platform.transfer.api.dto.ApiError
import com.bank.platform.transfer.exception.IdempotencyConflictException
import com.bank.platform.transfer.exception.InvalidTransferException
import com.bank.platform.transfer.exception.TransferNotFoundException
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import java.time.Instant

/** Преобразование исключений в единый JSON-формат ошибок. */
@RestControllerAdvice
class ApiExceptionHandler {

	@ExceptionHandler(TransferNotFoundException::class)
	fun handleNotFound(ex: TransferNotFoundException, request: HttpServletRequest): ResponseEntity<ApiError> =
		respond(HttpStatus.NOT_FOUND, ex.message, request)

	@ExceptionHandler(IdempotencyConflictException::class)
	fun handleIdempotencyConflict(
		ex: IdempotencyConflictException,
		request: HttpServletRequest,
	): ResponseEntity<ApiError> = respond(HttpStatus.CONFLICT, ex.message, request)

	@ExceptionHandler(InvalidTransferException::class)
	fun handleInvalidTransfer(ex: InvalidTransferException, request: HttpServletRequest): ResponseEntity<ApiError> =
		respond(HttpStatus.BAD_REQUEST, ex.message, request)

	@ExceptionHandler(MethodArgumentNotValidException::class)
	fun handleValidation(
		ex: MethodArgumentNotValidException,
		request: HttpServletRequest,
	): ResponseEntity<ApiError> {
		val details = ex.bindingResult.fieldErrors.associate { fieldError ->
			fieldError.field to (fieldError.defaultMessage ?: "некорректное значение")
		}
		return ResponseEntity.badRequest().body(
			ApiError(
				timestamp = Instant.now(),
				status = HttpStatus.BAD_REQUEST.value(),
				error = HttpStatus.BAD_REQUEST.reasonPhrase,
				message = "Запрос не прошёл валидацию",
				path = request.requestURI,
				details = details,
			),
		)
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException::class)
	fun handleTypeMismatch(
		ex: MethodArgumentTypeMismatchException,
		request: HttpServletRequest,
	): ResponseEntity<ApiError> =
		respond(HttpStatus.BAD_REQUEST, "Некорректное значение параметра '${ex.name}'", request)

	@ExceptionHandler(HttpMessageNotReadableException::class)
	fun handleUnreadableBody(
		ex: HttpMessageNotReadableException,
		request: HttpServletRequest,
	): ResponseEntity<ApiError> =
		respond(HttpStatus.BAD_REQUEST, "Тело запроса не читается: ожидается JSON", request)

	private fun respond(
		status: HttpStatus,
		message: String?,
		request: HttpServletRequest,
	): ResponseEntity<ApiError> = ResponseEntity.status(status).body(
		ApiError(
			timestamp = Instant.now(),
			status = status.value(),
			error = status.reasonPhrase,
			message = message ?: status.reasonPhrase,
			path = request.requestURI,
		),
	)
}
