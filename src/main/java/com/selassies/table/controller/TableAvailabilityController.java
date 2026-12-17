package com.selassies.table.controller;

import com.selassies.table.dto.AvailabilityQuery;
import com.selassies.table.dto.TableResponse;
import com.selassies.table.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tables/availability")
public class TableAvailabilityController {

    private final ReservationService service;

    public TableAvailabilityController(ReservationService service) { this.service = service; }

    @GetMapping
    public List<TableResponse> available(@Valid @ModelAttribute AvailabilityQuery query) {
        return service.availableTables(query);
    }
}
