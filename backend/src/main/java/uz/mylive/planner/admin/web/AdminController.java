package uz.mylive.planner.admin.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import uz.mylive.planner.admin.application.AdminService;
import uz.mylive.planner.admin.domain.AuditLog;
import uz.mylive.planner.admin.domain.FeatureFlag;
import uz.mylive.planner.admin.domain.SupportTicket;
import uz.mylive.planner.ai.api.AiApi;
import uz.mylive.planner.identity.api.IdentityApi;
import uz.mylive.planner.shared.security.CurrentUser;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/v1")
public class AdminController {

    private final AdminService adminService;
    private final uz.mylive.planner.shared.ratelimit.RateLimiter rateLimiter;

    public AdminController(AdminService adminService, uz.mylive.planner.shared.ratelimit.RateLimiter rateLimiter) {
        this.adminService = adminService;
        this.rateLimiter = rateLimiter;
    }

    public record AdminLoginRequest(@NotBlank String email, @NotBlank String password) {}

    @PostMapping("/auth/login")
    public Map<String, String> login(@Valid @RequestBody AdminLoginRequest req, jakarta.servlet.http.HttpServletRequest http) {
        // 10 attempts per 15 minutes per IP and per account, against password guessing.
        java.time.Duration window = java.time.Duration.ofMinutes(15);
        rateLimiter.hit("admin-login-ip", http.getRemoteAddr(), 10, window, uz.mylive.planner.shared.error.ErrorCode.RATE_LIMITED);
        rateLimiter.hit("admin-login-email", req.email().trim().toLowerCase(), 10, window, uz.mylive.planner.shared.error.ErrorCode.RATE_LIMITED);
        return Map.of("accessToken", adminService.login(req.email(), req.password()));
    }

    @GetMapping("/dashboard/metrics")
    public AdminService.DashboardMetrics dashboardMetrics() {
        return adminService.getDashboardMetrics();
    }

    @GetMapping("/users")
    public List<IdentityApi.UserMeta> users(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String plan,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return adminService.listUsers(q, status, plan, page, size);
    }

    public record BlockRequest(boolean blocked, @NotBlank String reason) {}

    @PostMapping("/users/{id}/block")
    public Map<String, Object> blockUser(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody BlockRequest req,
            HttpServletRequest http
    ) {
        adminService.setUserBlocked(CurrentUser.id(jwt), id, req.blocked(), req.reason(), http.getRemoteAddr());
        return Map.of("userId", id, "blocked", req.blocked());
    }

    public record GrantPremiumRequest(int days, @NotBlank String reason) {}

    @PostMapping("/users/{id}/premium")
    public Map<String, Object> grantPremium(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody GrantPremiumRequest req,
            HttpServletRequest http
    ) {
        adminService.grantPremium(CurrentUser.id(jwt), id, Math.max(1, req.days()), req.reason(), http.getRemoteAddr());
        return Map.of("userId", id, "plan", "PREMIUM");
    }

    @GetMapping("/ai/usage")
    public AiApi.UsageSummary aiUsage() {
        return adminService.getAiUsage();
    }

    @GetMapping("/ai/prompts")
    public List<AiApi.PromptView> aiPrompts() {
        return adminService.listAiPrompts();
    }

    public record SavePromptRequest(
            @NotBlank String promptKey,
            String locale,
            @NotBlank String text,
            String model,
            int trafficPct,
            boolean active
    ) {}

    @PostMapping("/ai/prompts")
    public AiApi.PromptView saveAiPrompt(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SavePromptRequest req,
            HttpServletRequest http
    ) {
        return adminService.saveAiPrompt(
                CurrentUser.id(jwt), req.promptKey(),
                req.locale() != null ? req.locale() : "uz-Latn",
                req.text(), req.model(), req.trafficPct(), req.active(), http.getRemoteAddr());
    }

    @GetMapping("/feature-flags")
    public List<FeatureFlag> featureFlags() {
        return adminService.listFeatureFlags();
    }

    public record FeatureFlagRequest(@NotBlank String flagKey, boolean enabled, int rolloutPct, String description) {}

    @PutMapping("/feature-flags")
    public FeatureFlag upsertFlag(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody FeatureFlagRequest req,
            HttpServletRequest http
    ) {
        return adminService.upsertFeatureFlag(
                CurrentUser.id(jwt), req.flagKey(), req.enabled(), req.rolloutPct(), req.description(), http.getRemoteAddr());
    }

    @GetMapping("/audit-logs")
    public List<AuditLog> auditLogs() {
        return adminService.listAuditLogs();
    }

    @GetMapping("/tickets")
    public List<SupportTicket> tickets() {
        return adminService.listAllTickets();
    }

    public record TicketStatusRequest(@NotBlank String status) {}

    @PatchMapping("/tickets/{id}")
    public SupportTicket updateTicketStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody TicketStatusRequest req,
            HttpServletRequest http
    ) {
        return adminService.updateTicketStatus(CurrentUser.id(jwt), id, req.status(), http.getRemoteAddr());
    }

    @GetMapping("/subscriptions")
    public List<uz.mylive.planner.billing.api.BillingApi.SubscriptionSummary> subscriptions() {
        return adminService.listSubscriptions();
    }
}
