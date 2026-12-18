package com.selassies.table.openapi;

import com.selassies.table.web.ApiError;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Spec entry for a 400 on the original routes that take a body. They have two error shapes.
@ApiResponse(responseCode = "400", description = "Invalid input. `ApiError` with `fields` when a value breaks "
        + "a rule, `DefaultError` when the request cannot be read",
        content = @Content(schema = @Schema(anyOf = {ApiError.class, DefaultError.class})))
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OriginalInvalidInputResponse {
}
