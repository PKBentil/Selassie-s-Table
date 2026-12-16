package com.selassies.table;

import com.selassies.table.dto.ReservationEventResponse;
import com.selassies.table.dto.ReservationRequest;
import com.selassies.table.exception.NotFoundException;
import com.selassies.table.model.ReservationEvent.Type;
import com.selassies.table.model.ReservationStatus;
import com.selassies.table.repository.DiningTableRepository;
import com.selassies.table.repository.ReservationEventRepository;
import com.selassies.table.repository.ReservationRepository;
import com.selassies.table.service.ReservationService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

// Service rules that need control over time or threads, without starting Spring.
class ReservationServiceTest {

    private static final Instant START = Instant.parse("2026-12-01T10:00:00Z");

    private final TestClock clock = new TestClock(START);
    private final ReservationService service = new ReservationService(new ReservationRepository(clock),
            new ReservationEventRepository(), new DiningTableRepository(), clock);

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
