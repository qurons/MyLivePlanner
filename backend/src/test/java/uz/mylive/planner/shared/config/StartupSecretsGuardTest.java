package uz.mylive.planner.shared.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StartupSecretsGuardTest {

    private static final String STRONG = "f3a9c1e07b8d4a6e9c2b5f1d0e7a3c8b-strong";

    private static final String ADMIN_KEY = "0b7e2c9d4f1a8e6c3b5d7f9a1c2e4b6d-admin";

    private static AppProperties props(String jwt, String journal, String adminPassword) {
        return props(jwt, journal, adminPassword, ADMIN_KEY);
    }

    private static AppProperties props(String jwt, String journal, String adminPassword, String adminKey) {
        return new AppProperties(
                new AppProperties.Security(new AppProperties.Security.Jwt(jwt, "iss", 900, 30), journal, null),
                new AppProperties.Ai(1, "h", "l"),
                new AppProperties.Storage("http://minio", "b", "", "", null),
                new AppProperties.Admin("a@b.c", adminPassword, adminKey, null, null));
    }

    @Test
    void adminSessionKeyMustBePrivateAndDifferentFromTheUserKey() {
        assertThat(StartupSecretsGuard.check(props(STRONG, STRONG, null, null), "db-" + STRONG)).hasSize(1);
        assertThat(StartupSecretsGuard.check(props(STRONG, STRONG, null, STRONG), "db-" + STRONG)).hasSize(1);
        assertThat(StartupSecretsGuard.check(props(STRONG, STRONG, null,
                "dev-only-admin-session-key-change-me-for-my-live-planner-2026"), "db-" + STRONG)).hasSize(1);
    }

    @Test
    void acceptsPrivateSecrets() {
        assertThat(StartupSecretsGuard.check(props(STRONG, STRONG, null), "db-" + STRONG)).isEmpty();
    }

    @Test
    void rejectsPublicDevValuesAndShortSecrets() {
        var problems = StartupSecretsGuard.check(props(
                "dev-only-change-this-256-bit-secret-key-for-my-live-planner-2026",
                "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                "short"), "mlp_dev_password");
        assertThat(problems).hasSize(4);
        assertThat(StartupSecretsGuard.check(props("too-short", STRONG, null), "x")).hasSize(1);
        assertThat(StartupSecretsGuard.check(props(null, null, null), null)).hasSize(3);
    }

    @Test
    void failsStartupOutsideDevAndTest() {
        MockEnvironment prod = new MockEnvironment();
        prod.setActiveProfiles("prod");
        prod.setProperty("spring.datasource.password", "mlp_dev_password");
        assertThatThrownBy(() -> new StartupSecretsGuard(prod, props(STRONG, STRONG, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB_PASSWORD");

        MockEnvironment dev = new MockEnvironment();
        dev.setActiveProfiles("dev");
        assertThatCode(() -> new StartupSecretsGuard(dev, props("x", "y", null))).doesNotThrowAnyException();
    }
}
