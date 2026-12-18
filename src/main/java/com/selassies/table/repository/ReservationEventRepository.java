package com.selassies.table.repository;

import com.selassies.table.model.Reservation;
import com.selassies.table.model.ReservationEvent;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

// Append-only: there is deliberately no way to change or remove an event.
@Repository
public class ReservationEventRepository {

    private final Map<Long, List<ReservationEvent>> store = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public ReservationEvent append(ReservationEvent.Type type, ReservationEvent.Source source,
                                   Instant occurredAt, UUID idempotencyKey, Reservation snapshot) {
        ReservationEvent event = new ReservationEvent(sequence.incrementAndGet(), type, source, occurredAt,
                idempotencyKey, snapshot);
        store.computeIfAbsent(snapshot.getId(), id -> new CopyOnWriteArrayList<>()).add(event);
        return event;
    }

    // Oldest first.
    public List<ReservationEvent> findByReservationId(Long reservationId) {
        return List.copyOf(store.getOrDefault(reservationId, List.of()));
    }
}
