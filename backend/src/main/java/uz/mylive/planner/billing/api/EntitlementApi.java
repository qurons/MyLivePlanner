package uz.mylive.planner.billing.api;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The single source of what a user's plan allows: plan limits and AI quotas.
 * Other modules ask here instead of hardcoding numbers; the mobile app shows what the server returns.
 */
public interface EntitlementApi {

    /** A limit of {@code UNLIMITED} means no cap. */
    int UNLIMITED = -1;

    /** When a quota's counter starts again, in the user's own time zone. */
    enum Window {
        DAY, WEEK, MONTH;

        public ZonedDateTime start(ZonedDateTime now) {
            ZonedDateTime day = now.toLocalDate().atStartOfDay(now.getZone());
            return switch (this) {
                case DAY -> day;
                case WEEK -> day.minusDays(now.getDayOfWeek().getValue() - 1L);
                case MONTH -> now.toLocalDate().withDayOfMonth(1).atStartOfDay(now.getZone());
            };
        }

        public ZonedDateTime nextReset(ZonedDateTime now) {
            ZonedDateTime start = start(now);
            return switch (this) {
                case DAY -> start.plusDays(1);
                case WEEK -> start.plusWeeks(1);
                case MONTH -> start.plusMonths(1);
            };
        }

        public Instant start(ZoneId zone) {
            return start(ZonedDateTime.now(zone)).toInstant();
        }
    }

    /**
     * An AI quota. {@code features} are the ai_usage feature names that count against it.
     */
    enum AiQuota {
        CHAT(Set.of("COACH_CHAT", "VISION_WIZARD", "MISSION_WIZARD", "ODYSSEY_PLANS", "HABIT_DESIGN", "SMART_CHECK")),
        NL_PARSE(Set.of("NL_PARSE")),
        GOAL_DECOMPOSE(Set.of("GOAL_DECOMPOSE")),
        WEEK_PLAN(Set.of("WEEK_PLAN")),
        PERIOD_REVIEW(Set.of("PERIOD_REVIEW"));

        private final Set<String> features;

        AiQuota(Set<String> features) {
            this.features = features;
        }

        public Set<String> features() {
            return features;
        }
    }

    record QuotaLimit(AiQuota quota, int limit, Window window) {
        public boolean unlimited() {
            return limit == UNLIMITED;
        }
    }

    /**
     * @param plan            FREE or PREMIUM
     * @param freeLaunch      the free launch period is on: everything below is free and nothing is sold
     * @param paymentsEnabled purchase and upgrade screens may be shown
     */
    record Entitlements(String plan, boolean freeLaunch, boolean paymentsEnabled,
                        int maxGoals, int maxHabits, int maxAccounts,
                        Map<AiQuota, QuotaLimit> ai) {
        public QuotaLimit quota(AiQuota q) {
            return ai.get(q);
        }

        public List<QuotaLimit> quotas() {
            return List.copyOf(ai.values());
        }
    }

    Entitlements forPlan(boolean premium);
}
