package com.selassies.table.openapi;

import com.selassies.table.web.ApiError;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Spec entry for a 400 on the newer routes, which always explain what was wrong.
@ApiResponse(responseCode = "400", description = "Invalid input. `code` is `VALIDATION_FAILED` and `fields` "
        + "says what is wrong with each field",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface InvalidInputResponse {
}
