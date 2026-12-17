package uz.mylive.planner.shared.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Single-instance store for tests and local development. Expired entries are dropped on access and on write. */
public class InMemoryExpiringStore implements ExpiringStore {

    private record Entry(String value, Instant expiresAt) {}

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryExpiringStore() {
        this(Clock.systemUTC());
    }

    public InMemoryExpiringStore(Clock clock) {
        this.clock = clock;
    }

    private boolean live(Entry e) {
        return e != null && clock.instant().isBefore(e.expiresAt());
    }

    private void purge() {
        if (entries.size() > 10_000) {
            entries.values().removeIf(e -> !live(e));
        }
    }

    @Override
    public boolean putIfAbsent(String key, String value, Duration ttl) {
        purge();
        Entry fresh = new Entry(value, clock.instant().plus(ttl));
        boolean[] stored = {false};
        entries.compute(key, (k, old) -> {
            if (live(old)) {
                return old;
            }
            stored[0] = true;
            return fresh;
        });
        return stored[0];
    }

    @Override
    public void put(String key, String value, Duration ttl) {
        purge();
        entries.put(key, new Entry(value, clock.instant().plus(ttl)));
    }

    @Override
    public Optional<String> get(String key) {
        Entry e = entries.get(key);
        return live(e) ? Optional.of(e.value()) : Optional.empty();
    }

    @Override
    public long increment(String key, Duration ttl) {
        purge();
        Entry e = entries.compute(key, (k, old) -> live(old)
                ? new Entry(String.valueOf(Long.parseLong(old.value()) + 1), old.expiresAt())
                : new Entry("1", clock.instant().plus(ttl)));
        return Long.parseLong(e.value());
    }

    @Override
    public void delete(String key) {
        entries.remove(key);
    }
}
