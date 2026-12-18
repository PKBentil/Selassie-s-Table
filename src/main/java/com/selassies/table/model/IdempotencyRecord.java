package com.selassies.table.model;

import java.time.Instant;
import java.util.UUID;

// Remembers what a successful request created. The reservation is kept as it was at that
// moment, so a retry gets the same answer even if the booking has changed since.
public record IdempotencyRecord(UUID key, String fingerprint, Reservation reservation, Instant storedAt) {
}
