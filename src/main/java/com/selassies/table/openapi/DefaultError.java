package com.selassies.table.openapi;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

// Describes Spring Boot's built-in error body for the spec. The application never creates one.
@Schema(description = "Returned by the original routes when a value cannot be read at all, "
        + "such as a body that is not valid JSON")
public record DefaultError(Instant timestamp, int status, String error, String path) {
}
