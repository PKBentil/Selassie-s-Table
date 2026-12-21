package com.selassies.table.service;

import com.selassies.table.exception.IdempotencyKeyReusedException;
import com.selassies.table.exception.InvalidIdempotencyKeyException;
import com.selassies.table.model.IdempotencyRecord;
import com.selassies.table.model.Reservation;
import com.selassies.table.repository.IdempotencyRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

// Makes a request take effect at most once per key. The look-up, the work and remembering the
// result happen inside one synchronized method, so no caller can split them and let two copies
// of a request both look new.
@Component
public class IdempotencyStore {

    // UUID.fromString alone accepts shortened forms such as 1-1-1-1-1.
    private static final Pattern UUID_FORMAT =
            Pattern.compile("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

    private final IdempotencyRepository records;
    private final Duration keyLifetime;
    private final Clock clock;

    public IdempotencyStore(IdempotencyRepository records,
                            @Value("${restaurant.idempotency-key-lifetime}") Duration keyLifetime, Clock clock) {
        this.records = records;
        this.keyLifetime = keyLifetime;
        this.clock = clock;
    }

    // replayed is true when the work had already been done under this key and was not run again.
    public record Outcome(Reservation reservation, boolean replayed) { }

    public static UUID parseKey(String header) {
        if (header == null || header.isBlank()) {
            throw InvalidIdempotencyKeyException.missing();
        }
        if (!UUID_FORMAT.matcher(header).matches()) {
            throw InvalidIdempotencyKeyException.malformed();
        }
        return UUID.fromString(header);
    }

    // Returns what this key produced earlier, or runs firstAttempt and remembers its result.
    // Only a success is remembered: if firstAttempt throws, a retry runs it again from scratch.
    // Keys older than the lifetime are forgotten here, on purpose: after that a retry counts as a
    // new request, and the caller's own checks (the slot check for bookings) still apply.
    public synchronized Outcome runOnce(UUID key, String fingerprint, Supplier<Reservation> firstAttempt) {
        records.deleteStoredUpTo(clock.instant().minus(keyLifetime));
        IdempotencyRecord earlier = records.findByKey(key).orElse(null);
        if (earlier != null) {
            if (!earlier.fingerprint().equals(fingerprint)) {
                throw new IdempotencyKeyReusedException();
            }
            return new Outcome(earlier.reservation(), true);
        }
        Reservation created = firstAttempt.get();
        records.save(new IdempotencyRecord(key, fingerprint, created, clock.instant()));
        return new Outcome(created, false);
    }
}
