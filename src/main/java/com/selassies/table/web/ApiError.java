package com.selassies.table.web;

import com.selassies.table.exception.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.Map;

public record ApiError(Instant timestamp, int status, String error,
                       @Schema(description = "A stable name for the problem, safe to branch on") ErrorCode code,
                       String message,
                       @Schema(description = "What is wrong with each field. Empty unless the status is 400")
                       Map<String, String> fields) {

    static ResponseEntity<ApiError> response(HttpStatus status, ErrorCode code, String message,
                                             Map<String, String> fields) {
        return ResponseEntity.status(status)
                .body(new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), code, message, fields));
    }
}
