package uz.mylive.planner.identity.infrastructure;

import org.junit.jupiter.api.Test;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.shared.ratelimit.InMemoryExpiringStore;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OtpServiceTest {

    private static final String PHONE = "+14155550100";

    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-18T00:00:00Z");
        void advance(Duration d) { now = now.plus(d); }
        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private final MutableClock clock = new MutableClock();
    private final InMemoryExpiringStore store = new InMemoryExpiringStore(clock);
    private final OtpService otp = new OtpService(store, false);

    private static ErrorCode code(Throwable t) {
        return ((ApiException) t).getErrorCode();
    }

    @Test
    void correctCodeWorksOnceAndOnlyOnce() {
        String code = otp.requestOtp(PHONE);
        assertThatCode(() -> otp.verifyOtp(PHONE, code)).doesNotThrowAnyException();
        assertThatThrownBy(() -> otp.verifyOtp(PHONE, code)).isInstanceOf(ApiException.class);
    }

    @Test
    void codeIsStoredHashedNotInClear() {
        String code = otp.requestOtp(PHONE);
        assertThat(store.get("otp:code:" + PHONE)).get().isNotEqualTo(code);
    }

    @Test
    void codeExpiresAfterTwoMinutes() {
        String code = otp.requestOtp(PHONE);
        clock.advance(Duration.ofSeconds(121));
        assertThatThrownBy(() -> otp.verifyOtp(PHONE, code)).satisfies(t -> assertThat(code(t)).isEqualTo(ErrorCode.OTP_INVALID));
    }

    @Test
    void fiveWrongAttemptsBurnTheCode() {
        String code = otp.requestOtp(PHONE);
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < OtpService.MAX_ATTEMPTS; i++) {
            assertThatThrownBy(() -> otp.verifyOtp(PHONE, wrong)).isInstanceOf(ApiException.class);
        }
        assertThatThrownBy(() -> otp.verifyOtp(PHONE, code)).isInstanceOf(ApiException.class);
    }

    @Test
    void oneRequestPerMinute() {
        otp.requestOtp(PHONE);
        assertThatThrownBy(() -> otp.requestOtp(PHONE)).satisfies(t -> assertThat(code(t)).isEqualTo(ErrorCode.OTP_RATE_LIMITED));
        clock.advance(Duration.ofSeconds(61));
        assertThatCode(() -> otp.requestOtp(PHONE)).doesNotThrowAnyException();
    }

    @Test
    void tenRequestsPerDay() {
        for (int i = 0; i < OtpService.MAX_DAILY_REQUESTS; i++) {
            otp.requestOtp(PHONE);
            clock.advance(Duration.ofSeconds(61));
        }
        assertThatThrownBy(() -> otp.requestOtp(PHONE)).satisfies(t -> assertThat(code(t)).isEqualTo(ErrorCode.OTP_RATE_LIMITED));
        clock.advance(Duration.ofDays(1));
        assertThatCode(() -> otp.requestOtp(PHONE)).doesNotThrowAnyException();
    }

    @Test
    void stateIsSharedThroughTheStoreAcrossInstances() {
        String code = otp.requestOtp(PHONE);
        OtpService otherInstance = new OtpService(store, false);
        assertThatThrownBy(() -> otherInstance.requestOtp(PHONE)).isInstanceOf(ApiException.class);
        assertThatCode(() -> otherInstance.verifyOtp(PHONE, code)).doesNotThrowAnyException();
    }
}
