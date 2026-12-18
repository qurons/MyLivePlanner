package uz.mylive.planner.admin.web;

import uz.mylive.planner.admin.application.AdminAuthService;
import uz.mylive.planner.admin.security.AdminSessionTokens;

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

    private final AdminAuthService authService;
    private final boolean cookieSecure;
    private final uz.mylive.planner.admin.application.AdminAccountService accountService;

    public AdminController(AdminService adminService, uz.mylive.planner.shared.ratelimit.RateLimiter rateLimiter,
                           AdminAuthService authService, uz.mylive.planner.shared.config.AppProperties props,
                           uz.mylive.planner.admin.application.AdminAccountService accountService) {
        this.accountService = accountService;
        this.authService = authService;
        this.cookieSecure = props.admin().cookieSecure();
        this.adminService = adminService;
        this.rateLimiter = rateLimiter;
    }

    public record AdminLoginRequest(@NotBlank String email, @NotBlank String password, String totpCode) {}

    public record MfaCodeRequest(@NotBlank String code) {}

    @PostMapping("/auth/login")
    public AdminAuthService.AdminProfile login(@Valid @RequestBody AdminLoginRequest req,
                                               jakarta.servlet.http.HttpServletRequest http,
                                               jakarta.servlet.http.HttpServletResponse response) {
        // 10 attempts per 15 minutes per IP and per account, against password and code guessing.
        java.time.Duration window = java.time.Duration.ofMinutes(15);
        rateLimiter.hit("admin-login-ip", http.getRemoteAddr(), 10, window, uz.mylive.planner.shared.error.ErrorCode.RATE_LIMITED);
        rateLimiter.hit("admin-login-email", req.email().trim().toLowerCase(), 10, window, uz.mylive.planner.shared.error.ErrorCode.RATE_LIMITED);
        AdminAuthService.Session session = authService.login(req.email(), req.password(), req.totpCode(), http.getRemoteAddr());
        setSessionCookie(response, session.token(), AdminSessionTokens.TTL_SECONDS);
        return session.profile();
    }

    @PostMapping("/auth/logout")
    public Map<String, Boolean> logout(jakarta.servlet.http.HttpServletResponse response) {
        setSessionCookie(response, "", 0);
        return Map.of("ok", true);
    }

    @GetMapping("/auth/me")
    public AdminAuthService.AdminProfile me(@AuthenticationPrincipal Jwt jwt) {
        return authService.profile(CurrentUser.id(jwt), mfaPassed(jwt));
    }

    @PostMapping("/auth/mfa/setup")
    public AdminAuthService.MfaSetup setupMfa(@AuthenticationPrincipal Jwt jwt) {
        return authService.setupMfa(CurrentUser.id(jwt));
    }

    @PostMapping("/auth/mfa/enable")
    public AdminAuthService.AdminProfile enableMfa(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MfaCodeRequest req,
                                                   jakarta.servlet.http.HttpServletRequest http,
                                                   jakarta.servlet.http.HttpServletResponse response) {
        rateLimiter.hit("admin-mfa", jwt.getSubject(), 10, java.time.Duration.ofMinutes(15),
                uz.mylive.planner.shared.error.ErrorCode.RATE_LIMITED);
        AdminAuthService.Session session = authService.enableMfa(CurrentUser.id(jwt), req.code(), http.getRemoteAddr());
        setSessionCookie(response, session.token(), AdminSessionTokens.TTL_SECONDS);
        return session.profile();
    }

    private static boolean mfaPassed(Jwt jwt) {
        java.util.List<String> authorities = jwt.getClaimAsStringList("authorities");
        return authorities != null && authorities.contains(AdminSessionTokens.AUTHORITY_MFA);
    }

    private void setSessionCookie(jakarta.servlet.http.HttpServletResponse response, String value, long maxAgeSeconds) {
        // httpOnly: page scripts cannot read it; SameSite=Strict: other sites cannot send it.
        org.springframework.http.ResponseCookie cookie = org.springframework.http.ResponseCookie.from(AdminSessionTokens.COOKIE, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path("/api/admin")
                .maxAge(maxAgeSeconds)
                .build();
        response.addHeader(org.springframework.http.HttpHeaders.SET_COOKIE, cookie.toString());
    }

    // --- Admin accounts (Super Admin) ---

    public record CreateAdminRequest(@NotBlank String email, String fullName, @NotBlank String role, @NotBlank String password) {}

    public record UpdateAdminRequest(String role, Boolean active) {}

    @GetMapping("/admins/roles")
    public List<uz.mylive.planner.admin.application.AdminAccountService.RoleInfo> adminRoles() {
        return accountService.roles();
    }

    @GetMapping("/admins")
    public List<uz.mylive.planner.admin.application.AdminAccountService.AdminAccount> admins() {
        return accountService.list();
    }

    @PostMapping("/admins")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public uz.mylive.planner.admin.application.AdminAccountService.AdminAccount createAdmin(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateAdminRequest req, HttpServletRequest http) {
        return accountService.create(CurrentUser.id(jwt), req.email(), req.fullName(), req.role(), req.password(), http.getRemoteAddr());
    }

    @PatchMapping("/admins/{id}")
    public uz.mylive.planner.admin.application.AdminAccountService.AdminAccount updateAdmin(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @RequestBody UpdateAdminRequest req, HttpServletRequest http) {
        return accountService.update(CurrentUser.id(jwt), id, req.role(), req.active(), http.getRemoteAddr());
    }

    @PostMapping("/admins/{id}/mfa/reset")
    public uz.mylive.planner.admin.application.AdminAccountService.AdminAccount resetAdminMfa(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, HttpServletRequest http) {
        return accountService.resetMfa(CurrentUser.id(jwt), id, http.getRemoteAddr());
    }

    @GetMapping("/dashboard/metrics")
    public AdminService.DashboardMetrics dashboardMetrics() {
        return adminService.getDashboardMetrics();
    }

    /** Aggregate product metrics for the free launch: counts and ratios only, no user content. */
    @GetMapping("/dashboard/product")
    public AdminService.ProductMetrics productMetrics() {
        return adminService.getProductMetrics();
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
