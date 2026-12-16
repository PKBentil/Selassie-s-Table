package com.selassies.table.repository;

import com.selassies.table.model.IdempotencyRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class IdempotencyRepository {

    private final Map<UUID, IdempotencyRecord> store = new ConcurrentHashMap<>();

    public Optional<IdempotencyRecord> findByKey(UUID key) { return Optional.ofNullable(store.get(key)); }

    public void save(IdempotencyRecord record) { store.put(record.key(), record); }

    public void deleteStoredUpTo(Instant cutoff) {
        store.values().removeIf(r -> !r.storedAt().isAfter(cutoff));
    }
}
