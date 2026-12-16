package com.selassies.table.dto;

import com.selassies.table.model.ReservationEvent;

import java.time.Instant;
import java.util.UUID;

// The reservation is shown as it stood right after this event.
public record ReservationEventResponse(Long id, ReservationEvent.Type type, ReservationEvent.Source source,
                                       Instant occurredAt, UUID idempotencyKey,
                                       ReservationDetailsResponse reservation) {
}
