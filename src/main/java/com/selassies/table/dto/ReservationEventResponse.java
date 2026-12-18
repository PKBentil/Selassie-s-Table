package com.selassies.table.dto;

import com.selassies.table.model.ReservationEvent;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

// The reservation is shown as it stood right after this event.
public record ReservationEventResponse(Long id, ReservationEvent.Type type, ReservationEvent.Source source,
                                       Instant occurredAt,
                                       @Schema(types = {"string", "null"}, format = "uuid",
                                               description = "The key sent with the request, if there was one")
                                       UUID idempotencyKey,
                                       ReservationDetailsResponse reservation) {
}
