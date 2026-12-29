package com.paymatch.api;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.paymatch.error.ConflictException;
import com.paymatch.error.InvalidRequestException;
import com.paymatch.error.NotFoundException;
import com.paymatch.error.TooManyRequestsException;
import com.paymatch.imports.InvalidFileException;

@RestControllerAdvice
class ApiErrorHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiErrorHandler.class);

	@ExceptionHandler
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ApiError invalidFile(InvalidFileException ex) {
		return new ApiError("INVALID_FILE", ex.getMessage(), ex.rowErrors());
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ApiError invalidRequest(InvalidRequestException ex) {
		return new ApiError("INVALID_REQUEST", ex.getMessage());
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.UNAUTHORIZED)
	ApiError wrongLogin(WrongLoginException ex) {
		return new ApiError("WRONG_LOGIN", ex.getMessage());
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.NOT_FOUND)
	ApiError notFound(NotFoundException ex) {
		return new ApiError("NOT_FOUND", ex.getMessage());
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.CONFLICT)
	ApiError conflict(ConflictException ex) {
		return new ApiError("CONFLICT", ex.getMessage());
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
	ApiError tooManyRequests(TooManyRequestsException ex) {
		return new ApiError("TOO_MANY_REQUESTS", ex.getMessage());
	}

	/** The details go to the log only, because they could reveal how the system works. */
	@ExceptionHandler
	@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
	ApiError unexpected(Exception ex) {
		log.error("Unexpected error", ex);
		return new ApiError("UNEXPECTED", "Something went wrong. Nothing was changed");
	}

	@Override
	protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return ResponseEntity.badRequest().body(new ApiError("INVALID_FILE", "The file is larger than 5 MB"));
	}

	/** Problems Spring finds before a controller runs, such as unreadable JSON or an ID that is not a UUID. */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		ApiError error = status.value() == HttpStatus.NOT_FOUND.value() ? new ApiError("NOT_FOUND", "Not found")
				: new ApiError("INVALID_REQUEST", "The request could not be understood");
		return ResponseEntity.status(status).headers(headers).body(error);
	}

}
