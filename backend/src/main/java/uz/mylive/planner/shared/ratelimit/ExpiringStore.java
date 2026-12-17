package uz.mylive.planner.shared.ratelimit;

import java.time.Duration;
import java.util.Optional;

/**
 * Small key-value store with expiry, shared by every backend instance (Valkey in production).
 * Used for OTP codes and request rate limits so they survive restarts and work across instances.
 */
public interface ExpiringStore {

    /** Stores the value only if the key is absent. Returns true when stored. */
    boolean putIfAbsent(String key, String value, Duration ttl);

    void put(String key, String value, Duration ttl);

    Optional<String> get(String key);

    /** Increments a counter; the ttl is set when the counter is created. Returns the new value. */
    long increment(String key, Duration ttl);

    void delete(String key);
}
