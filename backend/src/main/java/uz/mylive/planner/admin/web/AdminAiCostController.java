package uz.mylive.planner.admin.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.mylive.planner.admin.infrastructure.AdminAiCostQuery;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * Per-user AI cost for the admin console. Read-only; guarded by {@code AI_READ} through the
 * {@code GET /api/admin/v1/ai/**} rule in {@code AdminSecurityConfig}.
 */
@RestController
@RequestMapping("/api/admin/v1/ai/costs")
public class AdminAiCostController {

    static final int MIN_DAYS = 1;
    static final int MAX_DAYS = 365;
    static final int MIN_LIMIT = 1;
    static final int MAX_LIMIT = 200;

    private final AdminAiCostQuery query;
    private final Clock clock = Clock.systemUTC();

    public AdminAiCostController(AdminAiCostQuery query) {
        this.query = query;
    }

    @GetMapping("/users")
    public List<AdminAiCostQuery.UserCost> costsByUser(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "50") int limit
    ) {
        // IllegalArgumentException is rendered as a 400 VALIDATION_ERROR problem by GlobalExceptionHandler.
        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new IllegalArgumentException("days must be between " + MIN_DAYS + " and " + MAX_DAYS);
        }
        if (limit < MIN_LIMIT || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit must be between " + MIN_LIMIT + " and " + MAX_LIMIT);
        }
        return query.costsByUser(clock.instant().minus(Duration.ofDays(days)), limit);
    }
}
