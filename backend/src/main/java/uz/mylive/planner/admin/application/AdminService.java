package uz.mylive.planner.admin.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.admin.domain.AdminUser;
import uz.mylive.planner.admin.domain.AuditLog;
import uz.mylive.planner.admin.domain.FeatureFlag;
import uz.mylive.planner.admin.domain.SupportTicket;
import uz.mylive.planner.admin.infrastructure.AdminUserRepository;
import uz.mylive.planner.admin.infrastructure.AuditLogRepository;
import uz.mylive.planner.admin.infrastructure.FeatureFlagRepository;
import uz.mylive.planner.admin.infrastructure.SupportTicketRepository;
import uz.mylive.planner.ai.api.AiApi;
import uz.mylive.planner.billing.api.BillingApi;
import uz.mylive.planner.identity.api.IdentityApi;
import uz.mylive.planner.shared.config.AppProperties;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AdminService {

    private final AdminUserRepository adminRepo;
    private final AuditLogRepository auditRepo;
    private final FeatureFlagRepository flagRepo;
    private final SupportTicketRepository ticketRepo;
    private final IdentityApi identityApi;
    private final BillingApi billingApi;
    private final AiApi aiApi;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final AppProperties props;

    public AdminService(
            AdminUserRepository adminRepo,
            AuditLogRepository auditRepo,
            FeatureFlagRepository flagRepo,
            SupportTicketRepository ticketRepo,
            IdentityApi identityApi,
            BillingApi billingApi,
            AiApi aiApi,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            AppProperties props
    ) {
        this.adminRepo = adminRepo;
        this.auditRepo = auditRepo;
        this.flagRepo = flagRepo;
        this.ticketRepo = ticketRepo;
        this.identityApi = identityApi;
        this.billingApi = billingApi;
        this.aiApi = aiApi;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.props = props;
    }

    public record DashboardMetrics(
            long activeUsers,
            long premiumSubscribers,
            BigDecimal mrrUzs,
            long aiRequestsMonth,
            BigDecimal aiCostUsdMonth,
            double aiBudgetUsd
    ) {}

    public String login(String email, String password) {
        AdminUser admin = adminRepo.findByEmailAndActiveTrue(email)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "Admin hisobi topilmadi"));
        if (!passwordEncoder.matches(password, admin.getPasswordHash())) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Email yoki parol notoʻgʻri");
        }
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.security().jwt().issuer())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(8 * 3600L))
                .subject(admin.getId().toString())
                .claim("authorities", List.of("ROLE_ADMIN"))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    public DashboardMetrics getDashboardMetrics() {
        AiApi.UsageSummary aiUsage = aiApi.getMonthlyUsageSummary();
        return new DashboardMetrics(
                identityApi.countActiveUsers(),
                billingApi.countActiveSubscriptions(),
                billingApi.calculateMrrUzs(),
                aiUsage.totalRequests(),
                aiUsage.totalCostUsd(),
                aiUsage.monthlyBudgetUsd()
        );
    }

    public List<IdentityApi.UserMeta> listUsers(String q, String status, String plan, int page, int size) {
        return identityApi.searchUsers(q, status, plan, page, size);
    }

    @Transactional
    public void setUserBlocked(UUID adminId, UUID userId, boolean blocked, String reason, String ip) {
        String nextStatus = blocked ? "BLOCKED" : "ACTIVE";
        identityApi.updateStatus(userId, nextStatus);
        recordAudit(adminId, blocked ? "USER_BLOCK" : "USER_UNBLOCK", "USER", userId.toString(), reason,
                Map.of("status", nextStatus), ip);
    }

    @Transactional
    public void grantPremium(UUID adminId, UUID userId, int days, String reason, String ip) {
        billingApi.grantPromoPremium(userId, days);
        recordAudit(adminId, "GRANT_PREMIUM", "USER", userId.toString(), reason,
                Map.of("days", days), ip);
    }

    public AiApi.UsageSummary getAiUsage() {
        return aiApi.getMonthlyUsageSummary();
    }

    public List<AiApi.PromptView> listAiPrompts() {
        return aiApi.listPrompts();
    }

    @Transactional
    public AiApi.PromptView saveAiPrompt(UUID adminId, String key, String locale, String text, String model, int trafficPct, boolean active, String ip) {
        AiApi.PromptView saved = aiApi.savePrompt(key, locale, text, model, trafficPct, active);
        recordAudit(adminId, "AI_PROMPT_SAVE", "AI_PROMPT", saved.id().toString(), "Prompt update",
                Map.of("key", key, "version", saved.version()), ip);
        return saved;
    }

    public List<FeatureFlag> listFeatureFlags() {
        return flagRepo.findAll();
    }

    @Transactional
    public FeatureFlag upsertFeatureFlag(UUID adminId, String key, boolean enabled, int rolloutPct, String description, String ip) {
        FeatureFlag flag = flagRepo.findById(key).orElseGet(() -> {
            FeatureFlag f = new FeatureFlag();
            f.setFlagKey(key);
            return f;
        });
        flag.setEnabled(enabled);
        flag.setRolloutPct(rolloutPct);
        flag.setDescription(description);
        flag.setUpdatedAt(Instant.now());
        FeatureFlag saved = flagRepo.save(flag);
        recordAudit(adminId, "FEATURE_FLAG_UPDATE", "FEATURE_FLAG", key, "Flag updated",
                Map.of("enabled", enabled, "rolloutPct", rolloutPct), ip);
        return saved;
    }

    public List<AuditLog> listAuditLogs() {
        return auditRepo.findTop100ByOrderByCreatedAtDesc();
    }

    @Transactional
    public SupportTicket createTicket(UUID userId, String subject, String message) {
        SupportTicket t = new SupportTicket();
        t.setUserId(userId);
        t.setSubject(subject);
        t.setMessage(message);
        return ticketRepo.save(t);
    }

    public List<SupportTicket> listUserTickets(UUID userId) {
        return ticketRepo.findAllByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<SupportTicket> listAllTickets() {
        return ticketRepo.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public SupportTicket updateTicketStatus(UUID adminId, UUID ticketId, String status, String ip) {
        SupportTicket ticket = ticketRepo.findById(ticketId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Murojaat topilmadi"));
        ticket.setStatus(status.toUpperCase());
        SupportTicket saved = ticketRepo.save(ticket);
        recordAudit(adminId, "TICKET_STATUS_UPDATE", "SUPPORT_TICKET", ticketId.toString(), "Status -> " + ticket.getStatus(),
                Map.of("status", ticket.getStatus()), ip);
        return saved;
    }

    public List<BillingApi.SubscriptionSummary> listSubscriptions() {
        return billingApi.listRecentSubscriptions();
    }

    private void recordAudit(UUID adminId, String action, String entity, String entityId, String reason,
                             Map<String, Object> afterState, String ip) {
        AuditLog log = new AuditLog();
        log.setAdminId(adminId);
        log.setAction(action);
        log.setEntity(entity);
        log.setEntityId(entityId);
        log.setReason(reason);
        log.setAfterState(afterState);
        log.setIpAddress(ip);
        auditRepo.save(log);
    }
}
