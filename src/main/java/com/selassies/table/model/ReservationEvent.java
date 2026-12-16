package com.selassies.table.model;

import java.time.Instant;

// One entry in a reservation's history. The snapshot is the whole reservation as it stood
// after the change, so a dispute can be settled without replaying earlier entries.
public record ReservationEvent(Long id, Type type, Source source, Instant occurredAt, Reservation snapshot) {

    public enum Type { CREATED, UPDATED, CANCELLED }

    // RESERVE_API is the reserve-a-table route, LEGACY_API the original /api/reservations routes,
    // and SEED the bookings loaded at startup.
    public enum Source { RESERVE_API, LEGACY_API, SEED }
}
