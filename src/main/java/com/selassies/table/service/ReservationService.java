package com.selassies.table.service;

import com.selassies.table.dto.AvailabilityQuery;
import com.selassies.table.dto.ReservationDetailsResponse;
import com.selassies.table.dto.ReservationEventResponse;
import com.selassies.table.dto.ReservationRequest;
import com.selassies.table.dto.ReservationResponse;
import com.selassies.table.dto.ReserveTableRequest;
import com.selassies.table.dto.TableResponse;
import com.selassies.table.exception.InvalidFieldException;
import com.selassies.table.exception.NotFoundException;
import com.selassies.table.exception.PartyTooLargeException;
import com.selassies.table.model.DiningTable;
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
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class ReservationService {

    private final ReservationRepository reservations;
    private final ReservationEventRepository events;
    private final DiningTableRepository tables;
    private final SlotAvailability slots;
    private final IdempotencyStore idempotency;
    private final Clock clock;

    // Every write takes this lock, so checking, saving and recording the event happen as one step.
    // Enough for a single in-memory instance; several instances would need a database to do this.
    // Lock order: a booking holds the IdempotencyStore's lock and then this one. Nothing takes them
    // the other way round, so they cannot deadlock.
    private final Object writeLock = new Object();

    public ReservationService(ReservationRepository reservations, ReservationEventRepository events,
                              DiningTableRepository tables, SlotAvailability slots,
                              IdempotencyStore idempotency, Clock clock) {
        this.reservations = reservations;
        this.events = events;
        this.tables = tables;
        this.slots = slots;
        this.idempotency = idempotency;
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
            throw NotFoundException.reservation(id);
        }
        return events.findByReservationId(id).stream().map(ReservationService::toResponse).toList();
    }

    // Tables that reserve would accept right now, smallest first so that large tables stay
    // free for large parties. It holds nothing: another diner may book one before the caller does.
    public List<TableResponse> availableTables(AvailabilityQuery query) {
        requireFuture(query.date(), query.time());
        LocalDateTime start = query.date().atTime(query.time());
        return tables.findAll().stream()
                .filter(table -> canSeat(table, query.partySize()))
                .filter(table -> slots.isFree(table.getId(), start))
                .sorted(Comparator.comparingInt(DiningTable::getSeats))
                .map(TableService::toResponse)
                .toList();
    }

    // Reserve-a-table: refuses a time in the past, a party the table cannot seat, and a taken slot.
    // A repeat of a request that already succeeded gets the original answer and creates nothing.
    public ReserveResult reserve(Long tableId, String idempotencyKey, ReserveTableRequest request) {
        UUID key = IdempotencyStore.parseKey(idempotencyKey);
        String fingerprint = RequestFingerprint.ofReservation(tableId, request);
        // The key is checked first, so a retry is never refused because of the booking it made itself.
        IdempotencyStore.Outcome outcome = idempotency.runOnce(key, fingerprint, () -> book(tableId, key, request));
        return new ReserveResult(toDetails(outcome.reservation()), outcome.replayed());
    }

    private Reservation book(Long tableId, UUID key, ReserveTableRequest request) {
        synchronized (writeLock) {
            DiningTable table = tables.findById(tableId).orElseThrow(() -> NotFoundException.table(tableId));
            requireFuture(request.date(), request.time());
            if (!canSeat(table, request.partySize())) {
                throw new PartyTooLargeException(tableId, table.getSeats(), request.partySize());
            }
            slots.requireFree(tableId, request.date().atTime(request.time()));

            Instant now = clock.instant();
            Reservation saved = reservations.save(Reservation.confirmed(tableId, request.date(), request.time(),
                    request.partySize(), request.guestName().strip(), request.normalisedPhone(), now));
            events.append(Type.CREATED, Source.RESERVE_API, now, key, saved);
            return saved;
        }
    }

    // The original create. It still accepts a taken slot, because the booking app relies on its
    // current behaviour; what it saves does count as taken for reserve.
    public ReservationResponse create(ReservationRequest request) {
        synchronized (writeLock) {
            requireTable(request.tableId());
            Instant now = clock.instant();
            Reservation saved = reservations.save(Reservation.confirmed(request.tableId(), request.date(),
                    request.time(), request.partySize(), request.guestName(), request.phone(), now));
            events.append(Type.CREATED, Source.LEGACY_API, now, null, saved);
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
            events.append(Type.UPDATED, Source.LEGACY_API, now, null, saved);
            return toResponse(saved);
        }
    }

    // Cancels rather than erases: to callers the reservation is gone, but its history stays.
    public void delete(Long id) {
        synchronized (writeLock) {
            Instant now = clock.instant();
            Reservation saved = reservations.save(findLive(id).cancelled(now));
            events.append(Type.CANCELLED, Source.LEGACY_API, now, null, saved);
        }
    }

    private Reservation findLive(Long id) {
        return reservations.findById(id).filter(r -> !r.isCancelled())
                .orElseThrow(() -> NotFoundException.reservation(id));
    }

    // Checked as one moment in the restaurant's time zone: today's date alone would let through a time
    // that has already passed.
    private void requireFuture(LocalDate date, LocalTime time) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (!date.atTime(time).isAfter(now)) {
            throw new InvalidFieldException(date.isBefore(now.toLocalDate()) ? "date" : "time",
                    "must be in the future");
        }
    }

    private static boolean canSeat(DiningTable table, int partySize) { return partySize <= table.getSeats(); }

    private void requireTable(Long tableId) {
        if (!tables.existsById(tableId)) {
            throw NotFoundException.table(tableId);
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
        return new ReservationEventResponse(e.id(), e.type(), e.source(), e.occurredAt(),
                e.idempotencyKey(), toDetails(e.snapshot()));
    }
}
