package com.selassies.table.controller;

import com.selassies.table.dto.ReservationRequest;
import com.selassies.table.dto.ReservationResponse;
import com.selassies.table.openapi.NotFoundResponse;
import com.selassies.table.openapi.OriginalInvalidInputResponse;
import com.selassies.table.openapi.UnreadableParameterResponse;
import com.selassies.table.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "Reservations")
@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    // 17 December 2026, in the Unix time format that RFC 9745 asks for.
    private static final String DEPRECATED_SINCE = "@1797465600";
    private static final String SUNSET = "Wed, 30 Jun 2027 23:59:59 GMT";

    private final ReservationService service;

    public ReservationController(ReservationService service) { this.service = service; }

    @Operation(operationId = "listReservations", summary = "List reservations, optionally for one date",
            description = "Cancelled reservations are left out.")
    @ApiResponse(responseCode = "200", description = "The reservations", useReturnTypeSchema = true)
    @UnreadableParameterResponse
    @GetMapping
    public List<ReservationResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.list(date);
    }

    @Operation(operationId = "getReservation", summary = "Fetch one reservation")
    @ApiResponse(responseCode = "200", description = "The reservation", useReturnTypeSchema = true)
    @UnreadableParameterResponse
    @NotFoundResponse
    @GetMapping("/{id}")
    public ReservationResponse get(@PathVariable Long id) { return service.get(id); }

    @Operation(operationId = "createReservation", summary = "Make a reservation (deprecated)", deprecated = true,
            description = "Use POST /api/tables/{tableId}/reservations instead. This route is not safe to retry "
                    + "and does not check whether the table is already taken.")
    @ApiResponse(responseCode = "201", description = "The new reservation", useReturnTypeSchema = true, headers = {
            @Header(name = "Location", description = "Where to find it", schema = @Schema(type = "string", format = "uri")),
            @Header(name = "Deprecation", description = "When this route was deprecated, as a Unix time (RFC 9745)",
                    schema = @Schema(type = "string", example = "@1797465600")),
            @Header(name = "Sunset", description = "When this route may stop working (RFC 8594)",
                    schema = @Schema(type = "string", example = "Wed, 30 Jun 2027 23:59:59 GMT")),
            @Header(name = "Link", description = "The route that replaces this one", schema = @Schema(type = "string",
                    example = "</api/tables/3/reservations>; rel=\"successor-version\""))})
    @OriginalInvalidInputResponse
    @NotFoundResponse
    @PostMapping
    public ResponseEntity<ReservationResponse> create(@Valid @RequestBody ReservationRequest request) {
        ReservationResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location)
                .header("Deprecation", DEPRECATED_SINCE)
                .header("Sunset", SUNSET)
                .header("Link", "</api/tables/" + created.tableId() + "/reservations>; rel=\"successor-version\"")
                .body(created);
    }

    @Operation(operationId = "updateReservation", summary = "Change a reservation")
    @ApiResponse(responseCode = "200", description = "The changed reservation", useReturnTypeSchema = true)
    @OriginalInvalidInputResponse
    @NotFoundResponse
    @PutMapping("/{id}")
    public ReservationResponse update(@PathVariable Long id, @Valid @RequestBody ReservationRequest request) {
        return service.update(id, request);
    }

    @Operation(operationId = "cancelReservation", summary = "Cancel a reservation",
            description = "Frees the table. The reservation can no longer be fetched, but its history can.")
    @ApiResponse(responseCode = "204", description = "Cancelled")
    @UnreadableParameterResponse
    @NotFoundResponse
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
