package uz.mylive.planner.analytics.application;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AnalyticsServiceTest {

    @Test
    void propsKeepOnlyAllowListedShortCodes() {
        Map<String, Object> raw = new HashMap<>();
        raw.put("locale", "uz-Latn");
        raw.put("type", "EXPENSE");
        raw.put("taskId", UUID.randomUUID().toString());
        raw.put("title", "Shifokorga borish");
        assertThat(AnalyticsService.sanitize(raw)).containsOnlyKeys("locale", "type");
        assertThat(AnalyticsService.sanitize(Map.of("type", "Oziq-ovqat uchun 50 000 so'm"))).isEmpty();
    }

    @Test
    void retentionCountsOnlyTheEligibleCohort() {
        LocalDate today = LocalDate.of(2026, 12, 18);
        UUID back = UUID.randomUUID();
        UUID gone = UUID.randomUUID();
        UUID tooNew = UUID.randomUUID();
        Map<UUID, LocalDate> signups = Map.of(
                back, today.minusDays(10),
                gone, today.minusDays(8),
                tooNew, today.minusDays(3));
        Set<String> active = Set.of(back + "|" + today.minusDays(3), tooNew + "|" + today);
        assertThat(AnalyticsService.retention(signups, active, today, 7)).isEqualTo(0.5);
        assertThat(AnalyticsService.retention(signups, active, today, 30)).isNull();
    }
}
