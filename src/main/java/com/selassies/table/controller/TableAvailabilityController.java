package com.selassies.table.controller;

import com.selassies.table.dto.AvailabilityQuery;
import com.selassies.table.dto.TableResponse;
import com.selassies.table.openapi.InvalidInputResponse;
import com.selassies.table.service.ReservationService;
import com.selassies.table.web.ReportsUnreadableFields;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Tables")
@ReportsUnreadableFields
@RestController
@RequestMapping("/api/tables/availability")
public class TableAvailabilityController {

    private final ReservationService service;

    public TableAvailabilityController(ReservationService service) { this.service = service; }

    @Operation(operationId = "findAvailableTables", summary = "Tables that are free and big enough",
            description = "Smallest suitable table first; an empty list when nothing fits. This does not hold a "
                    + "table, so reserving one can still return 409 if another diner books it first.")
    @ApiResponse(responseCode = "200", description = "The available tables", useReturnTypeSchema = true)
    @InvalidInputResponse
    @GetMapping
    public List<TableResponse> findAvailable(@Valid @ParameterObject @ModelAttribute AvailabilityQuery query) {
        return service.availableTables(query);
    }
}
