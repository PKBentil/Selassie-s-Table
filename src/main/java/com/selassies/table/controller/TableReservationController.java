package com.selassies.table.controller;

import com.selassies.table.dto.ReservationDetailsResponse;
import com.selassies.table.dto.ReserveTableRequest;
import com.selassies.table.service.ReservationService;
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

    @PostMapping
    public ResponseEntity<ReservationDetailsResponse> reserve(@PathVariable Long tableId,
                                                              @Valid @RequestBody ReserveTableRequest request) {
        ReservationDetailsResponse reserved = service.reserve(tableId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/reservations/{id}").buildAndExpand(reserved.id()).toUri();
        return ResponseEntity.created(location).body(reserved);
    }
}
