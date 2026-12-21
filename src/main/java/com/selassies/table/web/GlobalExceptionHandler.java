package com.selassies.table.web;

import com.selassies.table.exception.ErrorCode;
import com.selassies.table.exception.IdempotencyKeyReusedException;
import com.selassies.table.exception.InvalidFieldException;
import com.selassies.table.exception.InvalidIdempotencyKeyException;
import com.selassies.table.exception.NotFoundException;
import com.selassies.table.exception.PartyTooLargeException;
import com.selassies.table.exception.TableAlreadyBookedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiError> notFound(NotFoundException ex) {
        return ApiError.response(HttpStatus.NOT_FOUND, ex.getCode(), ex.getMessage(), Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> invalid(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(f -> fields.put(f.getField(),
                // The default message for a value that cannot be read exposes Java class names.
                f.isBindingFailure() ? "has the wrong format" : f.getDefaultMessage()));
        return invalid(fields);
    }

    @ExceptionHandler(InvalidFieldException.class)
    public ResponseEntity<ApiError> invalidField(InvalidFieldException ex) {
        return invalid(Map.of(ex.getField(), ex.getMessage()));
    }

    @ExceptionHandler(TableAlreadyBookedException.class)
    public ResponseEntity<ApiError> tableAlreadyBooked(TableAlreadyBookedException ex) {
        return ApiError.response(HttpStatus.CONFLICT, ErrorCode.TABLE_ALREADY_BOOKED, ex.getMessage(), Map.of());
    }

    @ExceptionHandler(PartyTooLargeException.class)
    public ResponseEntity<ApiError> partyTooLarge(PartyTooLargeException ex) {
        return ApiError.response(HttpStatus.UNPROCESSABLE_CONTENT, ErrorCode.PARTY_TOO_LARGE, ex.getMessage(), Map.of());
    }

    @ExceptionHandler(InvalidIdempotencyKeyException.class)
    public ResponseEntity<ApiError> invalidKey(InvalidIdempotencyKeyException ex) {
        String problem = ex.getCode() == ErrorCode.IDEMPOTENCY_KEY_REQUIRED ? "is required" : "must be a UUID";
        return ApiError.response(HttpStatus.BAD_REQUEST, ex.getCode(), ex.getMessage(),
                Map.of("Idempotency-Key", problem));
    }

    @ExceptionHandler(IdempotencyKeyReusedException.class)
    public ResponseEntity<ApiError> keyReused(IdempotencyKeyReusedException ex) {
        return ApiError.response(HttpStatus.UNPROCESSABLE_CONTENT, ErrorCode.IDEMPOTENCY_KEY_REUSED,
                ex.getMessage(), Map.of());
    }

    private static ResponseEntity<ApiError> invalid(Map<String, String> fields) {
        return ApiError.response(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED, "Invalid request", fields);
    }
}
