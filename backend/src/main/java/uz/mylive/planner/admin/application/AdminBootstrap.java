package uz.mylive.planner.admin.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.admin.domain.AdminRole;
import uz.mylive.planner.admin.domain.AdminUser;
import uz.mylive.planner.admin.domain.FeatureFlag;
import uz.mylive.planner.admin.infrastructure.AdminRoleRepository;
import uz.mylive.planner.admin.infrastructure.AdminUserRepository;
import uz.mylive.planner.admin.infrastructure.FeatureFlagRepository;
import uz.mylive.planner.shared.config.AppProperties;

/**
 * Seeds the first Super Admin from environment variables and initial feature flags when database is empty.
 */
@Component
public class AdminBootstrap {

    private final AdminRoleRepository roleRepo;
    private final AdminUserRepository adminRepo;
    private final FeatureFlagRepository flagRepo;
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    static final String LEAKED_DEFAULT_PASSWORD = "Admin2026!";

    private final PasswordEncoder passwordEncoder;
    private final AppProperties props;

    public AdminBootstrap(
            AdminRoleRepository roleRepo,
            AdminUserRepository adminRepo,
            FeatureFlagRepository flagRepo,
            PasswordEncoder passwordEncoder,
            AppProperties props
    ) {
        this.props = props;
        this.roleRepo = roleRepo;
        this.adminRepo = adminRepo;
        this.flagRepo = flagRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedDefaults() {
        retireLeakedDefaultPassword();
        // Every role the code defines exists as a row, so admins can be assigned to it.
        uz.mylive.planner.admin.security.AdminPermissions.ROLES.values().forEach(def ->
                roleRepo.findByCode(def.code()).orElseGet(() -> {
                    AdminRole r = new AdminRole();
                    r.setCode(def.code());
                    r.setName(def.name());
                    return roleRepo.save(r);
                }));
        String email = props.admin().bootstrapEmail();
        String password = props.admin().bootstrapPassword();
        if (adminRepo.count() == 0) {
            if (isBlank(email) || isBlank(password) || password.length() < 12) {
                log.warn("No admin account exists. Set ADMIN_BOOTSTRAP_EMAIL and ADMIN_BOOTSTRAP_PASSWORD "
                        + "(12+ characters) to create the first Super Admin.");
            } else {
                AdminRole role = roleRepo.findByCode("SUPER_ADMIN").orElseGet(() -> {
                    AdminRole r = new AdminRole();
                    r.setCode("SUPER_ADMIN");
                    r.setName("Super Admin");
                    return roleRepo.save(r);
                });
                AdminUser admin = new AdminUser();
                admin.setEmail(email.trim().toLowerCase());
                admin.setFullName("Super Admin");
                admin.setPasswordHash(passwordEncoder.encode(password));
                admin.setRoleId(role.getId());
                admin.setActive(true);
                adminRepo.save(admin);
                log.info("Created the first Super Admin from ADMIN_BOOTSTRAP_EMAIL");
            }
        }

        if (flagRepo.count() == 0) {
            seedFlag("ai.voice_stt", false, 0, "Oʻzbekcha ovozli kiritish (v1.1)");
            seedFlag("planning.odyssey_plans", true, 100, "3 ta hayot varianti (Odisseya)");
            seedFlag("finance.cbu_auto_sync", true, 100, "Markaziy bank kurslari sinxroni");
        }
    }

    /**
     * Earlier builds seeded every install with a password that is published in this public repository.
     * Any admin still using it gets the bootstrap password if one is configured, otherwise it is deactivated.
     */
    void retireLeakedDefaultPassword() {
        String password = props.admin().bootstrapPassword();
        boolean replacementAvailable = !isBlank(password) && password.length() >= 12;
        for (AdminUser admin : adminRepo.findAll()) {
            if (admin.getPasswordHash() == null || !passwordEncoder.matches(LEAKED_DEFAULT_PASSWORD, admin.getPasswordHash())) {
                continue;
            }
            if (replacementAvailable) {
                admin.setPasswordHash(passwordEncoder.encode(password));
                log.warn("Admin {} used the published default password; replaced with ADMIN_BOOTSTRAP_PASSWORD", admin.getId());
            } else {
                admin.setActive(false);
                log.warn("Admin {} used the published default password and was deactivated; "
                        + "set ADMIN_BOOTSTRAP_PASSWORD to restore access", admin.getId());
            }
            adminRepo.save(admin);
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private void seedFlag(String key, boolean enabled, int pct, String desc) {
        FeatureFlag f = new FeatureFlag();
        f.setFlagKey(key);
        f.setEnabled(enabled);
        f.setRolloutPct(pct);
        f.setDescription(desc);
        flagRepo.save(f);
    }
}
