package uz.mylive.planner.admin.application;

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

/**
 * Seeds default Super Admin account and initial feature flags when database is empty.
 */
@Component
public class AdminBootstrap {

    private final AdminRoleRepository roleRepo;
    private final AdminUserRepository adminRepo;
    private final FeatureFlagRepository flagRepo;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(
            AdminRoleRepository roleRepo,
            AdminUserRepository adminRepo,
            FeatureFlagRepository flagRepo,
            PasswordEncoder passwordEncoder
    ) {
        this.roleRepo = roleRepo;
        this.adminRepo = adminRepo;
        this.flagRepo = flagRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedDefaults() {
        if (adminRepo.count() == 0) {
            AdminRole role = roleRepo.findByCode("SUPER_ADMIN").orElseGet(() -> {
                AdminRole r = new AdminRole();
                r.setCode("SUPER_ADMIN");
                r.setName("Super Admin");
                return roleRepo.save(r);
            });
            AdminUser admin = new AdminUser();
            admin.setEmail("admin@myliveplanner.uz");
            admin.setFullName("Aziza K.");
            admin.setPasswordHash(passwordEncoder.encode("Admin2026!"));
            admin.setRoleId(role.getId());
            admin.setActive(true);
            adminRepo.save(admin);
        }

        if (flagRepo.count() == 0) {
            seedFlag("ai.voice_stt", false, 0, "Oʻzbekcha ovozli kiritish (v1.1)");
            seedFlag("planning.odyssey_plans", true, 100, "3 ta hayot varianti (Odisseya)");
            seedFlag("finance.cbu_auto_sync", true, 100, "Markaziy bank kurslari sinxroni");
        }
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
