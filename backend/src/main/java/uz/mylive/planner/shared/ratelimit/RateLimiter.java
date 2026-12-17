package uz.mylive.planner.shared.ratelimit;

import org.springframework.stereotype.Component;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;

import java.time.Duration;

/** Fixed-window counters on the shared store. */
@Component
public class RateLimiter {

    private final ExpiringStore store;

    public RateLimiter(ExpiringStore store) {
        this.store = store;
    }

    /** Counts one hit and throws {@code errorCode} once more than {@code limit} hits fall in the window. */
    public void hit(String bucket, String subject, int limit, Duration window, ErrorCode errorCode) {
        long count = store.increment("rl:" + bucket + ":" + subject, window);
        if (count > limit) {
            throw new ApiException(errorCode, "Too many requests, try again later",
                    java.util.Map.of("retryAfterSeconds", window.toSeconds()));
        }
    }

    public void reset(String bucket, String subject) {
        store.delete("rl:" + bucket + ":" + subject);
    }
}
