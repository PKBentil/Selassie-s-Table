package com.selassies.table.service;

import com.selassies.table.dto.ReservationDetailsResponse;

// replayed is true when the request had already succeeded and nothing new was created.
public record ReserveResult(ReservationDetailsResponse reservation, boolean replayed) {
}
