package uz.mylive.planner.admin.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.admin.domain.AdminRole;
import uz.mylive.planner.admin.domain.AdminUser;
import uz.mylive.planner.admin.infrastructure.AdminRoleRepository;
import uz.mylive.planner.admin.infrastructure.AdminUserRepository;
import uz.mylive.planner.admin.security.AdminPermissions;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Super Admin management of admin accounts: create, change role, deactivate, reset MFA. */
@Service
public class AdminAccountService {

    public record AdminAccount(UUID id, String email, String fullName, String role, boolean active,
                               boolean mfaEnabled, Instant createdAt) {}

    public record RoleInfo(String code, String name, List<String> permissions) {}

    private final AdminUserRepository adminRepo;
    private final AdminRoleRepository roleRepo;
    private final PasswordEncoder passwordEncoder;
    private final AdminService adminService;

    public AdminAccountService(AdminUserRepository adminRepo, AdminRoleRepository roleRepo,
                               PasswordEncoder passwordEncoder, AdminService adminService) {
        this.adminRepo = adminRepo;
        this.roleRepo = roleRepo;
        this.passwordEncoder = passwordEncoder;
        this.adminService = adminService;
    }

    public List<RoleInfo> roles() {
        return AdminPermissions.ROLES.values().stream()
                .map(r -> new RoleInfo(r.code(), r.name(), r.permissions().stream().map(Enum::name).sorted().toList()))
                .sorted(java.util.Comparator.comparing(RoleInfo::code))
                .toList();
    }

    public List<AdminAccount> list() {
        Map<UUID, String> codes = roleCodes();
        return adminRepo.findAllByOrderByCreatedAtAsc().stream().map(a -> toAccount(a, codes)).toList();
    }

    @Transactional
    public AdminAccount create(UUID actorId, String email, String fullName, String roleCode, String password, String ip) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!normalized.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "email: notoʻgʻri format");
        }
        if (password == null || password.length() < 12) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "password: kamida 12 belgi boʻlishi kerak");
        }
        if (adminRepo.findByEmailIgnoreCase(normalized).isPresent()) {
            throw new ApiException(ErrorCode.CONFLICT, "Bu email bilan admin allaqachon bor");
        }
        AdminRole role = role(roleCode);
        AdminUser admin = new AdminUser();
        admin.setEmail(normalized);
        admin.setFullName(fullName == null || fullName.isBlank() ? normalized : fullName.trim());
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRoleId(role.getId());
        admin.setActive(true);
        admin = adminRepo.save(admin);
        adminService.recordAudit(actorId, "ADMIN_CREATE", "ADMIN", admin.getId().toString(), null,
                Map.of("email", normalized, "role", role.getCode()), ip);
        return toAccount(admin, roleCodes());
    }

    @Transactional
    public AdminAccount update(UUID actorId, UUID adminId, String roleCode, Boolean active, String ip) {
        AdminUser admin = adminRepo.findById(adminId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Admin topilmadi"));
        if (admin.getId().equals(actorId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Oʻz rolingizni yoki holatingizni oʻzgartira olmaysiz");
        }
        Map<String, Object> changes = new HashMap<>();
        if (roleCode != null) {
            AdminRole role = role(roleCode);
            changes.put("role", role.getCode());
            admin.setRoleId(role.getId());
        }
        if (active != null) {
            changes.put("active", active);
            admin.setActive(active);
        }
        admin = adminRepo.save(admin);
        requireAnActiveSuperAdmin();
        adminService.recordAudit(actorId, "ADMIN_UPDATE", "ADMIN", admin.getId().toString(), null, changes, ip);
        return toAccount(admin, roleCodes());
    }

    /** For a lost phone: the admin enrolls a new authenticator at next sign-in. */
    @Transactional
    public AdminAccount resetMfa(UUID actorId, UUID adminId, String ip) {
        AdminUser admin = adminRepo.findById(adminId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Admin topilmadi"));
        if (admin.getId().equals(actorId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Oʻz MFA kalitingizni bu yerda tiklay olmaysiz");
        }
        admin.setTotpEnabled(false);
        admin.setTotpSecretEnc(null);
        admin = adminRepo.save(admin);
        adminService.recordAudit(actorId, "ADMIN_MFA_RESET", "ADMIN", admin.getId().toString(), null, Map.of(), ip);
        return toAccount(admin, roleCodes());
    }

    private void requireAnActiveSuperAdmin() {
        AdminRole superAdmin = roleRepo.findByCode(AdminPermissions.SUPER_ADMIN).orElse(null);
        if (superAdmin == null || adminRepo.countByRoleIdAndActiveTrue(superAdmin.getId()) == 0) {
            throw new ApiException(ErrorCode.CONFLICT, "Kamida bitta faol Super Admin qolishi kerak");
        }
    }

    private AdminRole role(String code) {
        String c = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        if (!AdminPermissions.ROLES.containsKey(c)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "role: ruxsat etilgan qiymatlar " + AdminPermissions.ROLES.keySet());
        }
        return roleRepo.findByCode(c).orElseGet(() -> {
            AdminRole r = new AdminRole();
            r.setCode(c);
            r.setName(AdminPermissions.ROLES.get(c).name());
            return roleRepo.save(r);
        });
    }

    private Map<UUID, String> roleCodes() {
        Map<UUID, String> m = new HashMap<>();
        roleRepo.findAll().forEach(r -> m.put(r.getId(), r.getCode()));
        return m;
    }

    private static AdminAccount toAccount(AdminUser a, Map<UUID, String> codes) {
        return new AdminAccount(a.getId(), a.getEmail(), a.getFullName(), codes.get(a.getRoleId()), a.isActive(),
                a.isTotpEnabled(), a.getCreatedAt());
    }
}
