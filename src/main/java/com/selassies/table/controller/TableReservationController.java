package com.selassies.table.controller;

import com.selassies.table.dto.ReservationDetailsResponse;
import com.selassies.table.dto.ReserveTableRequest;
import com.selassies.table.service.ReservationService;
import com.selassies.table.service.ReserveResult;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/tables/{tableId}/reservations")
public class TableReservationController {

    private final ReservationService service;

    public TableReservationController(ReservationService service) { this.service = service; }

    // The key is optional here only so that the service can explain what is missing.
    @PostMapping
    public ResponseEntity<ReservationDetailsResponse> reserve(
            @PathVariable Long tableId,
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
