package uz.mylive.planner.billing.application;

import org.springframework.stereotype.Service;
import uz.mylive.planner.billing.api.EntitlementApi;
import uz.mylive.planner.billing.domain.Plan;
import uz.mylive.planner.billing.infrastructure.PlanRepository;

import java.util.EnumMap;
import java.util.Map;

/**
 * Resolves plan limits and AI quotas. The defaults below are the only place these numbers live in code;
 * a plan row's {@code features} JSON (see V11 migration) overrides any of them without a deploy.
 *
 * <p>Free launch policy (audit FREE-001): goals, habits and accounts are not capped, AI keeps a daily or
 * monthly quota because each request has a real provider cost, and nothing is offered for sale.
 */
@Service
public class EntitlementService implements EntitlementApi {

    static final String FREE_PLAN = "FREE";
    static final String PREMIUM_PLAN = "PREMIUM_MONTHLY";

    private static final Map<AiQuota, QuotaLimit> FREE_AI = quotas(20, 50, 10, 3, 4);
    private static final Map<AiQuota, QuotaLimit> PREMIUM_AI = quotas(200, 300, UNLIMITED, UNLIMITED, UNLIMITED);

    private final PlanRepository planRepo;
    private final BillingProperties props;

    public EntitlementService(PlanRepository planRepo, BillingProperties props) {
        this.planRepo = planRepo;
        this.props = props;
    }

    @Override
    public Entitlements forPlan(boolean premium) {
        boolean freeLaunch = props.isFreeLaunch();
        Map<String, Object> overrides = planRepo.findByCode(premium ? PREMIUM_PLAN : FREE_PLAN)
                .map(Plan::getFeatures)
                .orElse(Map.of());
        Map<AiQuota, QuotaLimit> ai = new EnumMap<>(premium ? PREMIUM_AI : FREE_AI);
        if (overrides.get("ai") instanceof Map<?, ?> aiOverrides) {
            ai.replaceAll((quota, base) -> override(base, aiOverrides.get(quota.name())));
        }
        return new Entitlements(
                premium ? "PREMIUM" : "FREE",
                freeLaunch,
                !freeLaunch,
                intOr(overrides.get("maxGoals"), UNLIMITED),
                intOr(overrides.get("maxHabits"), UNLIMITED),
                intOr(overrides.get("maxAccounts"), UNLIMITED),
                java.util.Collections.unmodifiableMap(ai));
    }

    private static QuotaLimit override(QuotaLimit base, Object raw) {
        if (!(raw instanceof Map<?, ?> m)) {
            return base;
        }
        int limit = intOr(m.get("limit"), base.limit());
        Window window = base.window();
        if (m.get("window") instanceof String w) {
            try {
                window = Window.valueOf(w);
            } catch (IllegalArgumentException ignored) {
                // A typo in the plan row keeps the default window.
            }
        }
        return new QuotaLimit(base.quota(), limit < 0 ? UNLIMITED : limit, window);
    }

    private static int intOr(Object value, int fallback) {
        return value instanceof Number n ? n.intValue() : fallback;
    }

    private static Map<AiQuota, QuotaLimit> quotas(int chat, int parse, int decompose, int weekPlan, int review) {
        Map<AiQuota, QuotaLimit> m = new EnumMap<>(AiQuota.class);
        m.put(AiQuota.CHAT, new QuotaLimit(AiQuota.CHAT, chat, Window.DAY));
        m.put(AiQuota.NL_PARSE, new QuotaLimit(AiQuota.NL_PARSE, parse, Window.DAY));
        m.put(AiQuota.GOAL_DECOMPOSE, new QuotaLimit(AiQuota.GOAL_DECOMPOSE, decompose, Window.MONTH));
        m.put(AiQuota.WEEK_PLAN, new QuotaLimit(AiQuota.WEEK_PLAN, weekPlan, Window.WEEK));
        m.put(AiQuota.PERIOD_REVIEW, new QuotaLimit(AiQuota.PERIOD_REVIEW, review, Window.MONTH));
        return m;
    }
}
