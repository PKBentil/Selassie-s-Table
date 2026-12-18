package com.selassies.table.dto;

import com.selassies.table.model.ReservationStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

// The fields of ReservationResponse plus status and createdAt. Kept separate so the
// original routes keep returning exactly the body the booking app already relies on.
public record ReservationDetailsResponse(Long id, Long tableId, LocalDate date, LocalTime time,
                                         int partySize, String guestName, String phone,
                                         ReservationStatus status, Instant createdAt) {
}
