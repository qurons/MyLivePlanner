package uz.mylive.planner.identity.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * OTP issuance and verification with rate limiting:
 * 6 digits, 2-minute TTL, max 5 attempts, 1 request/min and 10 requests/day per phone (TZ 15.1).
 */
@Component
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private static final Duration OTP_TTL = Duration.ofMinutes(2);
    private static final Duration COOLDOWN = Duration.ofMinutes(1);
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_DAILY_REQUESTS = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Map<String, OtpEntry> entries = new ConcurrentHashMap<>();
    private final Map<String, DailyCounter> dailyCounters = new ConcurrentHashMap<>();

    public record OtpEntry(String code, Instant issuedAt, Instant expiresAt, int attempts) {
        OtpEntry incrementAttempts() {
            return new OtpEntry(code, issuedAt, expiresAt, attempts + 1);
        }
    }

    private record DailyCounter(LocalDate day, int count) {
    }

    public String requestOtp(String normalizedPhone) {
        Instant now = Instant.now();
        OtpEntry existing = entries.get(normalizedPhone);
        if (existing != null && Duration.between(existing.issuedAt(), now).compareTo(COOLDOWN) < 0) {
            throw new ApiException(ErrorCode.OTP_RATE_LIMITED, "Kod 1 daqiqada bir marta yuboriladi");
        }

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        DailyCounter counter = dailyCounters.compute(normalizedPhone, (k, v) -> {
            if (v == null || !v.day().equals(today)) {
                return new DailyCounter(today, 1);
            }
            return new DailyCounter(today, v.count() + 1);
        });
        if (counter.count() > MAX_DAILY_REQUESTS) {
            throw new ApiException(ErrorCode.OTP_RATE_LIMITED, "Kunlik OTP limiti tugadi (maksimal 10 ta)");
        }

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        entries.put(normalizedPhone, new OtpEntry(code, now, now.plus(OTP_TTL), 0));
        // Production: dispatch via Eskiz / Play Mobile @HttpExchange SMS client
        log.info("OTP generated for phone ending {}: [DEV CODE={}]",
                normalizedPhone.length() >= 4 ? normalizedPhone.substring(normalizedPhone.length() - 4) : "****",
                code);
        return code;
    }

    public void verifyOtp(String normalizedPhone, String code) {
        OtpEntry entry = entries.get(normalizedPhone);
        Instant now = Instant.now();
        if (entry == null || now.isAfter(entry.expiresAt())) {
            entries.remove(normalizedPhone);
            throw new ApiException(ErrorCode.OTP_INVALID, "Tasdiqlash kodi muddati tugagan yoki topilmadi");
        }
        if (entry.attempts() >= MAX_ATTEMPTS) {
            entries.remove(normalizedPhone);
            throw new ApiException(ErrorCode.OTP_INVALID, "Urinishlar soni tugadi, yangi kod soʻrang");
        }
        if (!entry.code().equals(code)) {
            entries.put(normalizedPhone, entry.incrementAttempts());
            throw new ApiException(ErrorCode.OTP_INVALID, "Tasdiqlash kodi notoʻgʻri");
        }
        entries.remove(normalizedPhone);
    }
}
