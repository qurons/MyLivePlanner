package uz.mylive.planner.identity.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.shared.ratelimit.ExpiringStore;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;

/**
 * OTP issuance and verification (TZ 15.1): 6 digits, 2-minute TTL, max 5 attempts,
 * 1 request/min and 10 requests/day per phone. State lives in the shared store (Valkey),
 * so limits hold across instances and restarts. Only a hash of the code is stored, and the
 * code is never logged unless {@code app.otp.log-codes} is on (local development).
 */
@Component
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    static final Duration OTP_TTL = Duration.ofMinutes(2);
    static final Duration COOLDOWN = Duration.ofMinutes(1);
    static final Duration DAY = Duration.ofDays(1);
    static final int MAX_ATTEMPTS = 5;
    static final int MAX_DAILY_REQUESTS = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ExpiringStore store;
    private final boolean logCodes;

    public OtpService(ExpiringStore store, @Value("${app.otp.log-codes:false}") boolean logCodes) {
        this.store = store;
        this.logCodes = logCodes;
    }

    public String requestOtp(String normalizedPhone) {
        if (!store.putIfAbsent("otp:cooldown:" + normalizedPhone, "1", COOLDOWN)) {
            throw new ApiException(ErrorCode.OTP_RATE_LIMITED, "One code per minute",
                    java.util.Map.of("retryAfterSeconds", COOLDOWN.toSeconds()));
        }
        if (store.increment("otp:daily:" + normalizedPhone, DAY) > MAX_DAILY_REQUESTS) {
            throw new ApiException(ErrorCode.OTP_RATE_LIMITED, "Daily code limit reached");
        }

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        store.put("otp:code:" + normalizedPhone, hash(normalizedPhone, code), OTP_TTL);
        store.delete("otp:attempts:" + normalizedPhone);
        // SMS delivery is not wired yet: production needs an SMS provider client here.
        if (logCodes) {
            log.info("[DEV] OTP for phone ending {}: {}", tail(normalizedPhone), code);
        } else {
            log.info("OTP issued for phone ending {}", tail(normalizedPhone));
        }
        return code;
    }

    public void verifyOtp(String normalizedPhone, String code) {
        String codeKey = "otp:code:" + normalizedPhone;
        String attemptsKey = "otp:attempts:" + normalizedPhone;
        String expected = store.get(codeKey).orElse(null);
        if (expected == null) {
            throw new ApiException(ErrorCode.OTP_INVALID, "Code expired or not found");
        }
        long attempts = store.increment(attemptsKey, OTP_TTL);
        if (attempts > MAX_ATTEMPTS) {
            store.delete(codeKey);
            throw new ApiException(ErrorCode.OTP_INVALID, "Too many attempts, request a new code");
        }
        String actual = hash(normalizedPhone, code == null ? "" : code);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(ErrorCode.OTP_INVALID, "Wrong code");
        }
        store.delete(codeKey);
        store.delete(attemptsKey);
    }

    private static String hash(String phone, String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest((phone + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String tail(String phone) {
        return phone.length() >= 4 ? phone.substring(phone.length() - 4) : "****";
    }
}
