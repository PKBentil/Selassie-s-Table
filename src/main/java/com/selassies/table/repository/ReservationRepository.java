package com.selassies.table.repository;

import com.selassies.table.model.Reservation;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

// Holds every reservation ever made, cancelled ones included. There is no delete:
// cancelling is a status change made by the service.
@Repository
public class ReservationRepository {

    private final Map<Long, Reservation> store = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public ReservationRepository(Clock clock) {
        Instant now = clock.instant();
        save(Reservation.confirmed(2L, LocalDate.of(2026, 12, 12), LocalTime.of(19, 0), 4, "Ama Owusu", "0244000111", now));
        save(Reservation.confirmed(1L, LocalDate.of(2026, 12, 12), LocalTime.of(20, 0), 2, "Kofi Mensah", "0201234567", now));
    }

    public List<Reservation> findAll() {
        return store.values().stream().sorted(Comparator.comparing(Reservation::getId)).toList();
    }

    public List<Reservation> findByDate(LocalDate date) {
        return findAll().stream().filter(r -> r.getDate().equals(date)).toList();
    }

    public List<Reservation> findByTableId(Long tableId) {
        return findAll().stream().filter(r -> r.getTableId().equals(tableId)).toList();
    }

    public Optional<Reservation> findById(Long id) { return Optional.ofNullable(store.get(id)); }

    public Reservation save(Reservation r) {
        Reservation saved = r.getId() != null ? r : r.withId(sequence.incrementAndGet());
        store.put(saved.getId(), saved);
        return saved;
    }
}
