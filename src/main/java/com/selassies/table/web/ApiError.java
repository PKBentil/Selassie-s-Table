package com.selassies.table.web;

import com.selassies.table.exception.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.Map;

public record ApiError(Instant timestamp, int status, String error, ErrorCode code, String message,
                       Map<String, String> fields) {

    static ResponseEntity<ApiError> response(HttpStatus status, ErrorCode code, String message,
                                             Map<String, String> fields) {
        return ResponseEntity.status(status)
                .body(new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), code, message, fields));
    }
}
