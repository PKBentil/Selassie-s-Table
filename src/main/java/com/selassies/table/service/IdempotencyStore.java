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
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

// Recognises a request that has already succeeded. Callers must hold their write lock from
// findEarlier through to remember, so that two copies of a request cannot both look new.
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

    public static UUID parseKey(String header) {
        if (header == null || !UUID_FORMAT.matcher(header).matches()) {
            throw new InvalidIdempotencyKeyException();
        }
        return UUID.fromString(header);
    }

    // What this request created earlier, or empty if it is new.
    public Optional<Reservation> findEarlier(UUID key, String fingerprint) {
        records.deleteStoredUpTo(clock.instant().minus(keyLifetime));
        Optional<IdempotencyRecord> earlier = records.findByKey(key);
        if (earlier.isPresent() && !earlier.get().fingerprint().equals(fingerprint)) {
            throw new IdempotencyKeyReusedException();
        }
        return earlier.map(IdempotencyRecord::reservation);
    }

    // Call only once the request has succeeded. Failures are not remembered, so a retry checks again.
    public void remember(UUID key, String fingerprint, Reservation created) {
        records.save(new IdempotencyRecord(key, fingerprint, created, clock.instant()));
    }
}
