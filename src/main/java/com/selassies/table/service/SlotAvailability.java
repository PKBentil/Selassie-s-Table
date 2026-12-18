package com.selassies.table.service;

import com.selassies.table.exception.TableAlreadyBookedException;
import com.selassies.table.model.Reservation;
import com.selassies.table.repository.ReservationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

// The single place that decides whether a table is free. A sitting starts at the booked time
// and lasts a fixed length; one may start at the exact moment the previous one ends.
@Component
public class SlotAvailability {

    private final ReservationRepository reservations;
    private final Duration sittingLength;

    public SlotAvailability(ReservationRepository reservations,
                            @Value("${restaurant.sitting-length}") Duration sittingLength) {
        this.reservations = reservations;
        this.sittingLength = sittingLength;
    }

    public boolean isFree(Long tableId, LocalDateTime start) { return findClash(tableId, start).isEmpty(); }

    public void requireFree(Long tableId, LocalDateTime start) {
        findClash(tableId, start).ifPresent(clash -> {
            throw new TableAlreadyBookedException(tableId, clash.startsAt(), clash.startsAt().plus(sittingLength));
        });
    }

    private Optional<Reservation> findClash(Long tableId, LocalDateTime start) {
        return reservations.findByTableId(tableId).stream()
                .filter(r -> r.getStatus().holdsSlot())
                .filter(r -> overlaps(r.startsAt(), start))
                .findFirst();
    }

    // Full date-times, so a late sitting still clashes with one just after midnight.
    private boolean overlaps(LocalDateTime a, LocalDateTime b) {
        return Duration.between(a, b).abs().compareTo(sittingLength) < 0;
    }
}
