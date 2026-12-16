package com.selassies.table.model;

import java.time.Instant;

// One entry in a reservation's history. The snapshot is the whole reservation as it stood
// after the change, so a dispute can be settled without replaying earlier entries.
public record ReservationEvent(Long id, Type type, Source source, Instant occurredAt, Reservation snapshot) {

    public enum Type { CREATED, UPDATED, CANCELLED }

    // LEGACY_API covers the original /api/reservations routes; SEED the bookings loaded at startup.
    public enum Source { LEGACY_API, SEED }
}
