package com.selassies.table.openapi;

import com.selassies.table.web.ApiError;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Spec entry for a 404.
@ApiResponse(responseCode = "404", description = "No such table or reservation. `code` is `TABLE_NOT_FOUND` "
        + "or `RESERVATION_NOT_FOUND`",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface NotFoundResponse {
}
