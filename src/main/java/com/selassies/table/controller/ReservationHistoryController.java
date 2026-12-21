package com.selassies.table.controller;

import com.selassies.table.dto.ReservationEventResponse;
import com.selassies.table.openapi.InvalidInputResponse;
import com.selassies.table.openapi.NotFoundResponse;
import com.selassies.table.service.ReservationService;
import com.selassies.table.web.ReportsUnreadableFields;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Reservations")
@ReportsUnreadableFields
@RestController
@RequestMapping("/api/reservations/{id}/history")
public class ReservationHistoryController {

    private final ReservationService service;

    public ReservationHistoryController(ReservationService service) { this.service = service; }

    @Operation(operationId = "getReservationHistory", summary = "Everything that happened to a reservation",
            description = "Oldest first. Still works after a reservation is cancelled, when fetching the "
                    + "reservation itself returns 404.")
    @ApiResponse(responseCode = "200", description = "The history", useReturnTypeSchema = true)
    @InvalidInputResponse
    @NotFoundResponse
    @GetMapping
    public List<ReservationEventResponse> history(@PathVariable Long id) { return service.history(id); }
}
