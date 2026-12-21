package com.selassies.table.repository;

import com.selassies.table.model.Reservation;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

// Holds every reservation ever made, cancelled ones included. There is no delete:
// cancelling is a status change made by the service. Starts empty; config.SeedData loads the
// starting bookings.
@Repository
public class ReservationRepository {

    private final Map<Long, Reservation> store = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public List<Reservation> findAll() {
        return store.values().stream().sorted(Comparator.comparing(Reservation::getId)).toList();
    }

    public List<Reservation> findByDate(LocalDate date) {
        return findAll().stream().filter(r -> r.getDate().equals(date)).toList();
    }

    // Scans every reservation, which is fine in memory for one restaurant. A database would index
    // reservations on (table_id, starts_at) so the slot check reads only that table's bookings.
    public List<Reservation> findByTableId(Long tableId) {
        return findAll().stream().filter(r -> r.getTableId().equals(tableId)).toList();
    }

    public Optional<Reservation> findById(Long id) { return Optional.ofNullable(store.get(id)); }

    // The id counter is atomic, but saving is not combined with any check here: the service makes
    // check-then-save one step by holding its write lock around both.
    public Reservation save(Reservation r) {
        Reservation saved = r.getId() != null ? r : r.withId(sequence.incrementAndGet());
        store.put(saved.getId(), saved);
        return saved;
    }
}
