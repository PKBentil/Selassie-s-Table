package com.selassies.table.web;

import com.selassies.table.exception.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tools.jackson.core.JacksonException;

import java.util.Map;

// Gives field-level detail when a value cannot even be read, such as "date": "tomorrow".
// Applies only to controllers marked @ReportsUnreadableFields, so the original routes keep the error
// responses they have today.
@RestControllerAdvice(annotations = ReportsUnreadableFields.class)
public class UnreadableRequestHandler {

    private static final Logger log = LoggerFactory.getLogger(UnreadableRequestHandler.class);

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadableBody(HttpMessageNotReadableException ex) {
        if (ex.getCause() instanceof JacksonException cause && !cause.getPath().isEmpty()) {
            String field = cause.getPath().getLast().getPropertyName();
            if (field != null) {
                return badRequest("Invalid request", Map.of(field, "has the wrong format"));
            }
        }
        // The client only learns that the body is unreadable; the parser's reason is kept for diagnosis.
        log.debug("Unreadable request body", ex);
        return badRequest("Request body is missing or is not valid JSON", Map.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> wrongType(MethodArgumentTypeMismatchException ex) {
        return badRequest("Invalid request", Map.of(ex.getName(), "has the wrong format"));
    }

    private static ResponseEntity<ApiError> badRequest(String message, Map<String, String> fields) {
        return ApiError.response(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED, message, fields);
    }
}
