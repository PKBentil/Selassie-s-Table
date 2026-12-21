package com.selassies.table.controller;

import com.selassies.table.dto.ReservationDetailsResponse;
import com.selassies.table.dto.ReserveTableRequest;
import com.selassies.table.openapi.NotFoundResponse;
import com.selassies.table.service.ReservationService;
import com.selassies.table.service.ReserveResult;
import com.selassies.table.web.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import com.selassies.table.web.ReportsUnreadableFields;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Tag(name = "Reservations")
@ReportsUnreadableFields
@RestController
@RequestMapping("/api/tables/{tableId}/reservations")
public class TableReservationController {

    private final ReservationService service;

    public TableReservationController(ReservationService service) { this.service = service; }

    @Operation(operationId = "reserveTable", summary = "Reserve a table", description = """
            Safe to retry. Create a new UUID for each booking attempt, send it as `Idempotency-Key`, and send the \
            same one again if you get no answer. A repeat of a request that succeeded gets the original 201 again, \
            for 24 hours, and creates nothing. Refusals are not remembered, so a retry checks again.""")
    @ApiResponse(responseCode = "201", description = "Reserved, now or by an earlier copy of this request",
            useReturnTypeSchema = true, headers = {
            @Header(name = "Location", description = "Where to find it", schema = @Schema(type = "string", format = "uri")),
            @Header(name = "Idempotent-Replayed", description = "Present only when this repeats an earlier answer",
                    schema = @Schema(type = "string", allowableValues = "true"))})
    @ApiResponse(responseCode = "400", description = "Invalid input, with `fields` saying what is wrong. `code` is "
            + "`VALIDATION_FAILED`, `IDEMPOTENCY_KEY_REQUIRED` when the key is missing, or "
            + "`IDEMPOTENCY_KEY_INVALID` when it is not a UUID",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @NotFoundResponse
    @ApiResponse(responseCode = "409", description = "The table is taken for an overlapping sitting. `code` is "
            + "`TABLE_ALREADY_BOOKED`",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "422", description = "`PARTY_TOO_LARGE` when the table has too few seats, or "
            + "`IDEMPOTENCY_KEY_REUSED` when the key already belongs to a different request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @PostMapping
    public ResponseEntity<ReservationDetailsResponse> reserve(
            @PathVariable Long tableId,
            // Optional to Spring only so that the service can explain what is missing.
            @Parameter(required = true, description = "A UUID identifying this booking attempt",
                    schema = @Schema(type = "string", format = "uuid"))
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody ReserveTableRequest request) {
        ReserveResult result = service.reserve(tableId, idempotencyKey, request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/reservations/{id}").buildAndExpand(result.reservation().id()).toUri();
        ResponseEntity.BodyBuilder response = ResponseEntity.created(location);
        if (result.replayed()) {
            response.header("Idempotent-Replayed", "true");
        }
        return response.body(result.reservation());
    }
}
