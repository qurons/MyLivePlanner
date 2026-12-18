package uz.mylive.planner.admin.application;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import uz.mylive.planner.admin.domain.AdminRole;
import uz.mylive.planner.admin.domain.AdminUser;
import uz.mylive.planner.admin.infrastructure.AdminRoleRepository;
import uz.mylive.planner.admin.infrastructure.AdminUserRepository;
import uz.mylive.planner.admin.infrastructure.FeatureFlagRepository;
import uz.mylive.planner.shared.config.AppProperties;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminBootstrapTest {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final AdminUserRepository adminRepo = mock(AdminUserRepository.class);
    private final AdminRoleRepository roleRepo = mock(AdminRoleRepository.class);

    private AdminBootstrap bootstrap(String password) {
        AppProperties props = new AppProperties(null, null, null, new AppProperties.Admin("Root@Example.com", password, null, null, null));
        when(roleRepo.findByCode(any())).thenReturn(Optional.empty());
        when(roleRepo.save(any(AdminRole.class))).thenAnswer(i -> i.getArgument(0));
        return new AdminBootstrap(roleRepo, adminRepo, mock(FeatureFlagRepository.class), encoder, props);
    }

    @Test
    void createsFirstSuperAdminFromEnvironmentOnly() {
        when(adminRepo.count()).thenReturn(0L);
        bootstrap("a-long-private-password").seedDefaults();
        verify(adminRepo).save(org.mockito.ArgumentMatchers.<AdminUser>argThat(a ->
                a.getEmail().equals("root@example.com") && encoder.matches("a-long-private-password", a.getPasswordHash())));
    }

    @Test
    void refusesShortOrMissingBootstrapPassword() {
        when(adminRepo.count()).thenReturn(0L);
        bootstrap("short").seedDefaults();
        bootstrap(null).seedDefaults();
        verify(adminRepo, never()).save(any());
    }

    @Test
    void neverTouchesExistingAdmins() {
        when(adminRepo.count()).thenReturn(1L);
        bootstrap("a-long-private-password").seedDefaults();
        verify(adminRepo, never()).save(any());
        verify(adminRepo, never()).findAll();
    }

    /** AUD-019: the password once published in this repository must not come back into the code. */
    @Test
    void noDefaultAdminPasswordInSources() throws Exception {
        String leaked = new StringBuilder("!6202nimdA").reverse().toString();
        try (Stream<Path> files = Files.walk(Path.of("src/main"))) {
            assertThat(files.filter(Files::isRegularFile)
                    .filter(p -> {
                        try {
                            return Files.readString(p).contains(leaked);
                        } catch (Exception e) {
                            return false;
                        }
                    })
                    .toList()).isEmpty();
        }
    }
}
