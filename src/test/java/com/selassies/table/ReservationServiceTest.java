package com.selassies.table;

import com.selassies.table.config.SeedData;
import com.selassies.table.dto.ReservationEventResponse;
import com.selassies.table.dto.ReservationRequest;
import com.selassies.table.dto.ReserveTableRequest;
import com.selassies.table.exception.NotFoundException;
import com.selassies.table.exception.TableAlreadyBookedException;
import com.selassies.table.model.ReservationEvent.Type;
import com.selassies.table.model.ReservationStatus;
import com.selassies.table.repository.DiningTableRepository;
import com.selassies.table.repository.IdempotencyRepository;
import com.selassies.table.repository.ReservationEventRepository;
import com.selassies.table.repository.ReservationRepository;
import com.selassies.table.service.IdempotencyStore;
import com.selassies.table.service.ReservationService;
import com.selassies.table.service.ReserveResult;
import com.selassies.table.service.SlotAvailability;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Service rules that need control over time or threads, without starting Spring.
class ReservationServiceTest {

    private static final Instant START = Instant.parse("2026-12-01T10:00:00Z");

    private final TestClock clock = new TestClock(START);
    private final ReservationRepository reservations = new ReservationRepository();
    private final ReservationEventRepository events = new ReservationEventRepository();
    private final DiningTableRepository tables = new DiningTableRepository();
    private final ReservationService service = new ReservationService(reservations, events, tables,
            new SlotAvailability(reservations, Duration.ofHours(2)),
            new IdempotencyStore(new IdempotencyRepository(), Duration.ofHours(24), clock), clock);

    @BeforeEach
    void loadTheRestaurant() {
        new SeedData(tables, reservations, events, clock).load();
    }

    @Test
    void anUpdateKeepsTheStatusAndCreationTime() {
        Long id = service.create(request(3)).id();
        clock.advance(Duration.ofHours(1));
        service.update(id, request(4));

        ReservationEventResponse updated = service.history(id).get(1);
        assertThat(updated.occurredAt()).isEqualTo(START.plus(Duration.ofHours(1)));
        assertThat(updated.reservation().createdAt()).isEqualTo(START);
        assertThat(updated.reservation().status()).isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    void anUpdateRacingACancellationNeverBringsTheReservationBack() throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 2_000; i++) {
                Long id = service.create(request(3)).id();
                CyclicBarrier start = new CyclicBarrier(2);
                Future<?> update = pool.submit(() -> {
                    start.await();
                    try {
                        service.update(id, request(4));
                    } catch (NotFoundException cancelledFirst) {
                        // Expected whenever the cancellation wins.
                    }
                    return null;
                });
                Future<?> cancel = pool.submit(() -> {
                    start.await();
                    service.delete(id);
                    return null;
                });
                update.get();
                cancel.get();

                List<ReservationEventResponse> history = service.history(id);
                assertThat(history.getLast().type()).isEqualTo(Type.CANCELLED);
                assertThat(service.list(null)).noneMatch(r -> r.id().equals(id));
            }
        }
    }

    @Test
    void dinersRacingForTheSameSlotGetExactlyOneReservation() throws Exception {
        int diners = 4;
        try (ExecutorService pool = Executors.newFixedThreadPool(diners)) {
            for (int day = 0; day < 1_000; day++) {
                ReserveTableRequest request = reserveRequest(LocalDate.of(2027, 1, 1).plusDays(day));
                CyclicBarrier start = new CyclicBarrier(diners);
                List<Future<Boolean>> attempts = new ArrayList<>();
                for (int i = 0; i < diners; i++) {
                    attempts.add(pool.submit(() -> {
                        start.await();
                        try {
                            service.reserve(3L, UUID.randomUUID().toString(), request);
                            return true;
                        } catch (TableAlreadyBookedException taken) {
                            return false;
                        }
                    }));
                }
                int reserved = 0;
                for (Future<Boolean> attempt : attempts) {
                    if (attempt.get()) {
                        reserved++;
                    }
                }
                assertThat(reserved).isEqualTo(1);
                assertThat(service.list(request.date())).hasSize(1);
            }
        }
    }

    @Test
    void copiesOfOneRequestArrivingTogetherCreateOneReservation() throws Exception {
        int copies = 4;
        try (ExecutorService pool = Executors.newFixedThreadPool(copies)) {
            for (int day = 0; day < 1_000; day++) {
                ReserveTableRequest request = reserveRequest(LocalDate.of(2027, 1, 1).plusDays(day));
                String key = UUID.randomUUID().toString();
                CyclicBarrier start = new CyclicBarrier(copies);
                List<Future<ReserveResult>> attempts = new ArrayList<>();
                for (int i = 0; i < copies; i++) {
                    attempts.add(pool.submit(() -> {
                        start.await();
                        return service.reserve(3L, key, request);
                    }));
                }
                List<ReserveResult> results = new ArrayList<>();
                for (Future<ReserveResult> attempt : attempts) {
                    results.add(attempt.get());
                }
                assertThat(results).filteredOn(r -> !r.replayed()).hasSize(1);
                assertThat(results).extracting(ReserveResult::reservation).containsOnly(results.getFirst().reservation());
                assertThat(service.list(request.date())).hasSize(1);
            }
        }
    }

    @Test
    void aKeyIsRememberedForTwentyFourHours() {
        String key = UUID.randomUUID().toString();
        ReserveTableRequest request = reserveRequest(LocalDate.of(2026, 12, 24));
        service.reserve(3L, key, request);

        clock.advance(Duration.ofHours(24).minusNanos(1));
        assertThat(service.reserve(3L, key, request).replayed()).isTrue();

        // Once forgotten it counts as a new request, and the slot check still prevents a duplicate.
        clock.advance(Duration.ofNanos(1));
        assertThatThrownBy(() -> service.reserve(3L, key, request)).isInstanceOf(TableAlreadyBookedException.class);
        assertThat(service.list(request.date())).hasSize(1);
    }

    @Test
    void aRetryStillGetsItsAnswerAfterTheBookedTimeHasPassed() {
        String key = UUID.randomUUID().toString();
        ReserveTableRequest request = reserveRequest(LocalDate.of(2026, 12, 1));
        service.reserve(3L, key, request);

        clock.advance(Duration.ofHours(12));
        assertThat(service.reserve(3L, key, request).replayed()).isTrue();
    }

    private static ReserveTableRequest reserveRequest(LocalDate date) {
        return new ReserveTableRequest(date, LocalTime.of(19, 30), 2, "Yaa Boateng", "0209988776");
    }

    private static ReservationRequest request(int partySize) {
        return new ReservationRequest(3L, LocalDate.of(2026, 12, 24), LocalTime.of(19, 30),
                partySize, "Yaa Boateng", "0209988776");
    }

    private static final class TestClock extends Clock {
        private Instant now;

        TestClock(Instant now) { this.now = now; }

        void advance(Duration by) { now = now.plus(by); }

        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneId.of("Africa/Accra"); }
        @Override public Clock withZone(ZoneId zone) { throw new UnsupportedOperationException(); }
    }
}
