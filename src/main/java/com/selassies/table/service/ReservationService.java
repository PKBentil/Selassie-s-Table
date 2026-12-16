package com.selassies.table.service;

import com.selassies.table.dto.ReservationDetailsResponse;
import com.selassies.table.dto.ReservationEventResponse;
import com.selassies.table.dto.ReservationRequest;
import com.selassies.table.dto.ReservationResponse;
import com.selassies.table.exception.NotFoundException;
import com.selassies.table.model.Reservation;
import com.selassies.table.model.ReservationEvent;
import com.selassies.table.model.ReservationEvent.Source;
import com.selassies.table.model.ReservationEvent.Type;
import com.selassies.table.repository.DiningTableRepository;
import com.selassies.table.repository.ReservationEventRepository;
import com.selassies.table.repository.ReservationRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class ReservationService {

    private final ReservationRepository reservations;
    private final ReservationEventRepository events;
    private final DiningTableRepository tables;
    private final Clock clock;

    // Every write takes this lock, so checking, saving and recording the event happen as one step.
    // Enough for a single in-memory instance; several instances would need a database to do this.
    private final Object writeLock = new Object();

    public ReservationService(ReservationRepository reservations, ReservationEventRepository events,
                              DiningTableRepository tables, Clock clock) {
        this.reservations = reservations;
        this.events = events;
        this.tables = tables;
        this.clock = clock;
    }

    public List<ReservationResponse> list(LocalDate date) {
        List<Reservation> found = date == null ? reservations.findAll() : reservations.findByDate(date);
        return found.stream().filter(r -> !r.isCancelled()).map(ReservationService::toResponse).toList();
    }

    public ReservationResponse get(Long id) { return toResponse(findLive(id)); }

    // Unlike get, this still works after a reservation is cancelled.
    public List<ReservationEventResponse> history(Long id) {
        if (reservations.findById(id).isEmpty()) {
            throw notFound(id);
        }
        return events.findByReservationId(id).stream().map(ReservationService::toResponse).toList();
    }

    public ReservationResponse create(ReservationRequest request) {
        synchronized (writeLock) {
            requireTable(request.tableId());
            Instant now = clock.instant();
            Reservation saved = reservations.save(Reservation.confirmed(request.tableId(), request.date(),
                    request.time(), request.partySize(), request.guestName(), request.phone(), now));
            events.append(Type.CREATED, Source.LEGACY_API, now, saved);
            return toResponse(saved);
        }
    }

    public ReservationResponse update(Long id, ReservationRequest request) {
        synchronized (writeLock) {
            Reservation existing = findLive(id);
            requireTable(request.tableId());
            Instant now = clock.instant();
            Reservation saved = reservations.save(existing.withDetails(request.tableId(), request.date(),
                    request.time(), request.partySize(), request.guestName(), request.phone(), now));
            events.append(Type.UPDATED, Source.LEGACY_API, now, saved);
            return toResponse(saved);
        }
    }

    // Cancels rather than erases: to callers the reservation is gone, but its history stays.
    public void delete(Long id) {
        synchronized (writeLock) {
            Instant now = clock.instant();
            Reservation saved = reservations.save(findLive(id).cancelled(now));
            events.append(Type.CANCELLED, Source.LEGACY_API, now, saved);
        }
    }

    private Reservation findLive(Long id) {
        return reservations.findById(id).filter(r -> !r.isCancelled()).orElseThrow(() -> notFound(id));
    }

    private static NotFoundException notFound(Long id) {
        return new NotFoundException("Reservation " + id + " not found");
    }

    private void requireTable(Long tableId) {
        if (!tables.existsById(tableId)) {
            throw new NotFoundException("Table " + tableId + " not found");
        }
    }

    static ReservationResponse toResponse(Reservation r) {
        return new ReservationResponse(r.getId(), r.getTableId(), r.getDate(), r.getTime(),
                r.getPartySize(), r.getGuestName(), r.getPhone());
    }

    static ReservationDetailsResponse toDetails(Reservation r) {
        return new ReservationDetailsResponse(r.getId(), r.getTableId(), r.getDate(), r.getTime(),
                r.getPartySize(), r.getGuestName(), r.getPhone(), r.getStatus(), r.getCreatedAt());
    }

    static ReservationEventResponse toResponse(ReservationEvent e) {
        return new ReservationEventResponse(e.id(), e.type(), e.source(), e.occurredAt(), toDetails(e.snapshot()));
    }
}
