package com.selassies.table.openapi;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Spec entry for a 400 on the original routes that only take an id or a date.
@ApiResponse(responseCode = "400", description = "The id or date cannot be read",
        content = @Content(schema = @Schema(implementation = DefaultError.class)))
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface UnreadableParameterResponse {
}
