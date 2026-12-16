package com.selassies.table.service;

import com.selassies.table.model.ReservationEvent;
import com.selassies.table.repository.ReservationEventRepository;
import com.selassies.table.repository.ReservationRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

// Gives the bookings loaded at startup a CREATED event, so no reservation has an empty history.
// Runs before the server starts accepting requests.
@Component
public class SeedHistoryBackfill {

    private final ReservationRepository reservations;
    private final ReservationEventRepository events;

    public SeedHistoryBackfill(ReservationRepository reservations, ReservationEventRepository events) {
        this.reservations = reservations;
        this.events = events;
    }

    @PostConstruct
    void backfill() {
        reservations.findAll().forEach(r -> events.append(ReservationEvent.Type.CREATED,
                ReservationEvent.Source.SEED, r.getCreatedAt(), null, r));
    }
}
