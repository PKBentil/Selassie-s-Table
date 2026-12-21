package com.selassies.table.config;

import com.selassies.table.model.DiningTable;
import com.selassies.table.model.Reservation;
import com.selassies.table.model.ReservationEvent;
import com.selassies.table.repository.DiningTableRepository;
import com.selassies.table.repository.ReservationEventRepository;
import com.selassies.table.repository.ReservationRepository;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

// The restaurant's starting data, loaded in one place so the repositories stay plain stores.
//
// Loaded from afterSingletonsInstantiated rather than a CommandLineRunner: Spring calls this once
// every bean exists but before the web server starts, while a runner only runs once the server is
// already accepting requests, so an early request could see no tables at all.
@Component
public class SeedData implements SmartInitializingSingleton {

    private final DiningTableRepository tables;
    private final ReservationRepository reservations;
    private final ReservationEventRepository events;
    private final Clock clock;

    public SeedData(DiningTableRepository tables, ReservationRepository reservations,
                    ReservationEventRepository events, Clock clock) {
        this.tables = tables;
        this.reservations = reservations;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public void afterSingletonsInstantiated() { load(); }

    // Order matters: tables first, then the bookings on them, then a CREATED event for each booking
    // so that no reservation starts with an empty history.
    public void load() {
        tables.save(new DiningTable(null, "T1", 2, "Window"));
        tables.save(new DiningTable(null, "T2", 4, "Main floor"));
        tables.save(new DiningTable(null, "T3", 4, "Main floor"));
        tables.save(new DiningTable(null, "T4", 6, "Terrace"));

        Instant now = clock.instant();
        reservations.save(Reservation.confirmed(2L, LocalDate.of(2026, 12, 12), LocalTime.of(19, 0), 4,
                "Ama Owusu", "0244000111", now));
        reservations.save(Reservation.confirmed(1L, LocalDate.of(2026, 12, 12), LocalTime.of(20, 0), 2,
                "Kofi Mensah", "0201234567", now));

        reservations.findAll().forEach(r -> events.append(ReservationEvent.Type.CREATED,
                ReservationEvent.Source.SEED, r.getCreatedAt(), null, r));
    }
}
