package com.selassies.table.model;

public enum ReservationStatus {
    CONFIRMED(true),
    CANCELLED(false);

    private final boolean holdsSlot;

    ReservationStatus(boolean holdsSlot) { this.holdsSlot = holdsSlot; }

    // Whether a reservation in this status keeps its table unavailable to others.
    public boolean holdsSlot() { return holdsSlot; }
}
