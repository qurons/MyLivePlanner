package uz.mylive.planner.shared.sync;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Typed, null-aware reads of a pushed payload. A key that is absent means "unchanged"; a key that
 * is present with null means "clear". A value that does not parse rejects the change.
 */
public final class SyncData {

    private static final int MAX_TEXT = 10_000;

    private final Map<String, Object> raw;

    public SyncData(Map<String, Object> raw) {
        this.raw = raw == null ? Map.of() : raw;
    }

    public boolean has(String key) {
        return raw.containsKey(key);
    }

    public String text(String key, int maxLength) {
        Object v = raw.get(key);
        if (v == null) return null;
        String s = String.valueOf(v);
        if (s.length() > Math.min(maxLength, MAX_TEXT)) throw SyncRejectedException.invalidField(key);
        return s;
    }

    /** Required, non-blank text. */
    public String requiredText(String key, int maxLength) {
        String s = text(key, maxLength);
        if (s == null || s.isBlank()) throw SyncRejectedException.invalidField(key);
        return s.trim();
    }

    public UUID uuid(String key) {
        return parse(key, v -> UUID.fromString(String.valueOf(v)));
    }

    public BigDecimal decimal(String key) {
        return parse(key, v -> v instanceof Number n ? new BigDecimal(n.toString()) : new BigDecimal(String.valueOf(v)));
    }

    public Integer integer(String key) {
        return parse(key, v -> v instanceof Number n ? Math.toIntExact(n.longValue()) : Integer.valueOf(String.valueOf(v)));
    }

    public Boolean bool(String key) {
        return parse(key, v -> {
            if (v instanceof Boolean b) return b;
            String s = String.valueOf(v);
            if ("true".equalsIgnoreCase(s)) return true;
            if ("false".equalsIgnoreCase(s)) return false;
            throw new IllegalArgumentException(s);
        });
    }

    public LocalDate date(String key) {
        return parse(key, v -> LocalDate.parse(String.valueOf(v)));
    }

    public LocalTime time(String key) {
        return parse(key, v -> LocalTime.parse(String.valueOf(v)));
    }

    /** Epoch milliseconds (what devices store) or ISO-8601. */
    public Instant instant(String key) {
        return parse(key, v -> v instanceof Number n ? Instant.ofEpochMilli(n.longValue()) : Instant.parse(String.valueOf(v)));
    }

    public <E extends Enum<E>> E enumValue(String key, Class<E> type) {
        return parse(key, v -> Enum.valueOf(type, String.valueOf(v).trim().toUpperCase()));
    }

    private <T> T parse(String key, Function<Object, T> parser) {
        Object v = raw.get(key);
        if (v == null) return null;
        try {
            return parser.apply(v);
        } catch (RuntimeException e) {
            throw SyncRejectedException.invalidField(key);
        }
    }
}
