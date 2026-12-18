package uz.mylive.planner.billing.application;

import org.junit.jupiter.api.Test;
import uz.mylive.planner.billing.api.EntitlementApi.AiQuota;
import uz.mylive.planner.billing.api.EntitlementApi.Window;
import uz.mylive.planner.billing.domain.Plan;
import uz.mylive.planner.billing.infrastructure.PlanRepository;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EntitlementServiceTest {

    private final PlanRepository plans = mock(PlanRepository.class);

    private EntitlementService service(Boolean freeLaunch) {
        return new EntitlementService(plans, new BillingProperties(null, freeLaunch));
    }

    @Test
    void freeLaunchDefaultsAreGenerousAndSellNothing() {
        when(plans.findByCode("FREE")).thenReturn(Optional.empty());
        var e = service(null).forPlan(false);
        assertThat(e.freeLaunch()).isTrue();
        assertThat(e.paymentsEnabled()).isFalse();
        assertThat(e.maxGoals()).isEqualTo(-1);
        assertThat(e.maxHabits()).isEqualTo(-1);
        assertThat(e.quota(AiQuota.CHAT).limit()).isEqualTo(20);
        assertThat(e.quota(AiQuota.GOAL_DECOMPOSE).window()).isEqualTo(Window.MONTH);
        assertThat(e.quota(AiQuota.WEEK_PLAN).window()).isEqualTo(Window.WEEK);
    }

    @Test
    void planRowOverridesDefaults() {
        Plan free = new Plan();
        free.setFeatures(Map.of("maxGoals", 50, "ai", Map.of("CHAT", Map.of("limit", 7, "window", "WEEK"),
                "NL_PARSE", Map.of("window", "NOT_A_WINDOW"))));
        when(plans.findByCode("FREE")).thenReturn(Optional.of(free));
        var e = service(false).forPlan(false);
        assertThat(e.paymentsEnabled()).isTrue();
        assertThat(e.maxGoals()).isEqualTo(50);
        assertThat(e.quota(AiQuota.CHAT).limit()).isEqualTo(7);
        assertThat(e.quota(AiQuota.CHAT).window()).isEqualTo(Window.WEEK);
        assertThat(e.quota(AiQuota.NL_PARSE).window()).isEqualTo(Window.DAY);
        assertThat(e.quota(AiQuota.NL_PARSE).limit()).isEqualTo(50);
    }

    @Test
    void premiumIsUnlimitedForHeavyTools() {
        when(plans.findByCode("PREMIUM_MONTHLY")).thenReturn(Optional.empty());
        var e = service(null).forPlan(true);
        assertThat(e.plan()).isEqualTo("PREMIUM");
        assertThat(e.quota(AiQuota.PERIOD_REVIEW).unlimited()).isTrue();
    }

    @Test
    void resetTimesFollowTheWindowNotAlwaysTomorrow() {
        ZoneId tz = ZoneId.of("Asia/Tashkent");
        ZonedDateTime wed = ZonedDateTime.of(2026, 12, 16, 15, 30, 0, 0, tz);
        assertThat(Window.DAY.nextReset(wed)).isEqualTo(ZonedDateTime.of(2026, 12, 17, 0, 0, 0, 0, tz));
        assertThat(Window.WEEK.start(wed)).isEqualTo(ZonedDateTime.of(2026, 12, 14, 0, 0, 0, 0, tz));
        assertThat(Window.WEEK.nextReset(wed)).isEqualTo(ZonedDateTime.of(2026, 12, 21, 0, 0, 0, 0, tz));
        assertThat(Window.MONTH.nextReset(wed)).isEqualTo(ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, tz));
    }
}
