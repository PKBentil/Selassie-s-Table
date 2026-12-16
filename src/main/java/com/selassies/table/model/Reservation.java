package com.selassies.table.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

// Immutable. Every change returns a new object that carries over whatever did not change,
// so an update can never reset the status or the creation time.
public class Reservation {
    private final Long id;
    private final Long tableId;
    private final LocalDate date;
    private final LocalTime time;
    private final int partySize;
    private final String guestName;
    private final String phone;
    private final ReservationStatus status;
    private final Instant createdAt;
    private final Instant updatedAt;

    private Reservation(Long id, Long tableId, LocalDate date, LocalTime time,
                        int partySize, String guestName, String phone,
                        ReservationStatus status, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.tableId = tableId;
        this.date = date;
        this.time = time;
        this.partySize = partySize;
        this.guestName = guestName;
        this.phone = phone;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    // A new confirmed reservation. The repository assigns the id when it is saved.
    public static Reservation confirmed(Long tableId, LocalDate date, LocalTime time,
                                        int partySize, String guestName, String phone, Instant now) {
        return new Reservation(null, tableId, date, time, partySize, guestName, phone,
                ReservationStatus.CONFIRMED, now, now);
    }

    public Reservation withId(Long newId) {
        return new Reservation(newId, tableId, date, time, partySize, guestName, phone,
                status, createdAt, updatedAt);
    }

    public Reservation withDetails(Long newTableId, LocalDate newDate, LocalTime newTime,
                                   int newPartySize, String newGuestName, String newPhone, Instant now) {
        return new Reservation(id, newTableId, newDate, newTime, newPartySize, newGuestName, newPhone,
                status, createdAt, now);
    }

    public Reservation cancelled(Instant now) {
        return new Reservation(id, tableId, date, time, partySize, guestName, phone,
                ReservationStatus.CANCELLED, createdAt, now);
    }

    public boolean isCancelled() { return status == ReservationStatus.CANCELLED; }

    public LocalDateTime startsAt() { return date.atTime(time); }

    public Long getId() { return id; }
    public Long getTableId() { return tableId; }
    public LocalDate getDate() { return date; }
    public LocalTime getTime() { return time; }
    public int getPartySize() { return partySize; }
    public String getGuestName() { return guestName; }
    public String getPhone() { return phone; }
    public ReservationStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
