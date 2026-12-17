package uz.mylive.planner.admin.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.admin.domain.AdminUser;
import uz.mylive.planner.admin.infrastructure.AdminUserRepository;
import uz.mylive.planner.admin.security.AdminSessionTokens;
import uz.mylive.planner.admin.security.Totp;
import uz.mylive.planner.shared.config.AppProperties;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.shared.ratelimit.ExpiringStore;
import uz.mylive.planner.shared.security.AesGcmEncryptor;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;

/** Admin sign-in with password and TOTP, and TOTP enrollment. */
@Service
public class AdminAuthService {

    private static final String ISSUER = "MyLivePlanner Admin";

    private final AdminUserRepository adminRepo;
    private final PasswordEncoder passwordEncoder;
    private final AdminSessionTokens tokens;
    private final AesGcmEncryptor encryptor;
    private final ExpiringStore store;
    private final AdminService adminService;
    private final AppProperties props;
    private final Clock clock;
    private final uz.mylive.planner.admin.infrastructure.AdminRoleRepository roleRepo;

    public AdminAuthService(AdminUserRepository adminRepo, PasswordEncoder passwordEncoder, AdminSessionTokens tokens,
                            AesGcmEncryptor encryptor, ExpiringStore store, AdminService adminService,
                            AppProperties props, uz.mylive.planner.admin.infrastructure.AdminRoleRepository roleRepo) {
        this.roleRepo = roleRepo;
        this.adminRepo = adminRepo;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.encryptor = encryptor;
        this.store = store;
        this.adminService = adminService;
        this.props = props;
        this.clock = Clock.systemUTC();
    }

    /** A signed-in admin session. mfaPassed false means only MFA enrollment is allowed. */
    public record Session(String token, AdminProfile profile) {}

    public record AdminProfile(UUID id, String email, String fullName, boolean mfaEnabled, boolean mfaPassed,
                               String role, java.util.List<String> permissions) {}

    public record MfaSetup(String secret, String otpauthUri) {}

    public Session login(String email, String password, String totpCode, String ip) {
        AdminUser admin = adminRepo.findByEmailAndActiveTrue(email.trim().toLowerCase())
                .or(() -> adminRepo.findByEmailAndActiveTrue(email.trim()))
                .orElse(null);
        // Same answer for an unknown email and a wrong password.
        if (admin == null || !passwordEncoder.matches(password, admin.getPasswordHash())) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Email yoki parol notoʻgʻri");
        }
        boolean mfaPassed;
        if (admin.isTotpEnabled()) {
            if (totpCode == null || totpCode.isBlank()) {
                throw new ApiException(ErrorCode.MFA_REQUIRED, "Autentifikator ilovasidagi 6 xonali kodni kiriting");
            }
            requireValidCode(admin, decryptSecret(admin), totpCode);
            mfaPassed = true;
        } else {
            mfaPassed = !props.admin().requireMfa();
        }
        adminService.recordAudit(admin.getId(), "ADMIN_LOGIN", "ADMIN", admin.getId().toString(),
                mfaPassed ? "password+totp" : "password, MFA not enrolled", Map.of(), ip);
        return session(admin, mfaPassed);
    }

    public AdminProfile profile(UUID adminId, boolean mfaPassed) {
        return toProfile(requireAdmin(adminId), mfaPassed);
    }

    /** Starts enrollment: a fresh secret, stored encrypted, active only after {@link #enableMfa}. */
    @Transactional
    public MfaSetup setupMfa(UUID adminId) {
        AdminUser admin = requireAdmin(adminId);
        if (admin.isTotpEnabled()) {
            throw new ApiException(ErrorCode.CONFLICT, "Ikki bosqichli tasdiqlash allaqachon yoqilgan");
        }
        String secret = Totp.newSecret();
        admin.setTotpSecretEnc(encryptor.encrypt(secret));
        adminRepo.save(admin);
        return new MfaSetup(secret, Totp.otpauthUri(ISSUER, admin.getEmail(), secret));
    }

    @Transactional
    public Session enableMfa(UUID adminId, String code, String ip) {
        AdminUser admin = requireAdmin(adminId);
        if (admin.isTotpEnabled()) {
            throw new ApiException(ErrorCode.CONFLICT, "Ikki bosqichli tasdiqlash allaqachon yoqilgan");
        }
        if (admin.getTotpSecretEnc() == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Avval kalitni yarating");
        }
        requireValidCode(admin, decryptSecret(admin), code);
        admin.setTotpEnabled(true);
        adminRepo.save(admin);
        adminService.recordAudit(admin.getId(), "ADMIN_MFA_ENABLED", "ADMIN", admin.getId().toString(),
                "TOTP enrolled", Map.of(), ip);
        return session(admin, true);
    }

    private void requireValidCode(AdminUser admin, String secret, String code) {
        OptionalLong step = Totp.verify(secret, code == null ? null : code.trim(), clock.instant());
        // Each code works once: a code seen on the wire cannot be replayed within its window.
        if (step.isEmpty() || !store.putIfAbsent("admin:totp:" + admin.getId() + ":" + step.getAsLong(), "1", Duration.ofMinutes(3))) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Tasdiqlash kodi notoʻgʻri");
        }
    }

    private String decryptSecret(AdminUser admin) {
        return encryptor.decrypt(admin.getTotpSecretEnc());
    }

    private AdminUser requireAdmin(UUID adminId) {
        return adminRepo.findById(adminId).filter(AdminUser::isActive)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "Admin hisobi topilmadi"));
    }

    private Session session(AdminUser admin, boolean mfaPassed) {
        return new Session(tokens.issue(admin.getId(), mfaPassed), toProfile(admin, mfaPassed));
    }

    private AdminProfile toProfile(AdminUser admin, boolean mfaPassed) {
        String role = roleRepo.findById(admin.getRoleId()).map(r -> r.getCode()).orElse(null);
        // Permissions apply only once the session has passed TOTP, so show none before that.
        java.util.List<String> permissions = mfaPassed
                ? uz.mylive.planner.admin.security.AdminPermissions.of(role).stream().map(Enum::name).sorted().toList()
                : java.util.List.of();
        return new AdminProfile(admin.getId(), admin.getEmail(), admin.getFullName(), admin.isTotpEnabled(), mfaPassed,
                role, permissions);
    }
}
