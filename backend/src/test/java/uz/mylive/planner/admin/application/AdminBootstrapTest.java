package uz.mylive.planner.admin.application;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import uz.mylive.planner.admin.domain.AdminUser;
import uz.mylive.planner.admin.infrastructure.AdminRoleRepository;
import uz.mylive.planner.admin.infrastructure.AdminUserRepository;
import uz.mylive.planner.admin.infrastructure.FeatureFlagRepository;
import uz.mylive.planner.shared.config.AppProperties;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

class AdminBootstrapTest {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final AdminUserRepository adminRepo = mock(AdminUserRepository.class);

    private AdminBootstrap bootstrap(String password) {
        AppProperties props = new AppProperties(null, null, null, new AppProperties.Admin("root@example.com", password, null, null, null));
        return new AdminBootstrap(mock(AdminRoleRepository.class), adminRepo, mock(FeatureFlagRepository.class), encoder, props);
    }

    private AdminUser adminWith(String password) {
        AdminUser a = new AdminUser();
        a.setPasswordHash(encoder.encode(password));
        a.setActive(true);
        return a;
    }

    @Test
    void deactivatesAdminStillOnPublishedPasswordWhenNoReplacement() {
        AdminUser leaked = adminWith(AdminBootstrap.LEAKED_DEFAULT_PASSWORD);
        when(adminRepo.findAll()).thenReturn(List.of(leaked));
        bootstrap(null).retireLeakedDefaultPassword();
        assertThat(leaked.isActive()).isFalse();
        verify(adminRepo).save(leaked);
    }

    @Test
    void replacesPublishedPasswordWithBootstrapPassword() {
        AdminUser leaked = adminWith(AdminBootstrap.LEAKED_DEFAULT_PASSWORD);
        when(adminRepo.findAll()).thenReturn(List.of(leaked));
        bootstrap("a-long-private-password").retireLeakedDefaultPassword();
        assertThat(leaked.isActive()).isTrue();
        assertThat(encoder.matches("a-long-private-password", leaked.getPasswordHash())).isTrue();
        assertThat(encoder.matches(AdminBootstrap.LEAKED_DEFAULT_PASSWORD, leaked.getPasswordHash())).isFalse();
    }

    @Test
    void leavesOtherAdminsAlone() {
        AdminUser fine = adminWith("someone-elses-password");
        when(adminRepo.findAll()).thenReturn(List.of(fine));
        bootstrap(null).retireLeakedDefaultPassword();
        assertThat(fine.isActive()).isTrue();
        verify(adminRepo, never()).save(any());
    }
}
