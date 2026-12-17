package uz.mylive.planner.shared.config;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Refuses to start outside the {@code dev} and {@code test} profiles when a secret is missing,
 * too short, or one of the public development values from this repository.
 */
@Component
public class StartupSecretsGuard {

    static final Set<String> PUBLIC_DEV_VALUES = Set.of(
            "dev-only-change-this-256-bit-secret-key-for-my-live-planner-2026",
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
            "mlp_dev_password",
            "mlp_minio_password",
            "test-only-jwt-secret-key-that-is-at-least-32-bytes-long",
            "dev-only-admin-session-key-change-me-for-my-live-planner-2026",
            "test-only-admin-session-key-that-is-at-least-32-bytes"
    );

    public StartupSecretsGuard(Environment env, AppProperties props) {
        if (env.acceptsProfiles(Profiles.of("dev", "test"))) {
            return;
        }
        List<String> problems = check(props, env.getProperty("spring.datasource.password"));
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Refusing to start with unsafe secrets: " + String.join("; ", problems)
                    + ". Set them in the environment, or use the dev profile for local development.");
        }
    }

    static List<String> check(AppProperties props, String dbPassword) {
        List<String> problems = new ArrayList<>();
        String jwt = props.security().jwt().secret();
        if (jwt == null || jwt.getBytes(StandardCharsets.UTF_8).length < 32 || PUBLIC_DEV_VALUES.contains(jwt)) {
            problems.add("JWT_SECRET must be a private value of at least 32 bytes");
        }
        String journal = props.security().journalEncryptionKey();
        if (journal == null || journal.length() < 32 || PUBLIC_DEV_VALUES.contains(journal)) {
            problems.add("JOURNAL_ENC_KEY must be a private value of at least 32 characters");
        }
        if (dbPassword == null || dbPassword.isBlank() || PUBLIC_DEV_VALUES.contains(dbPassword)) {
            problems.add("DB_PASSWORD must be a private value");
        }
        String minio = props.storage() == null ? null : props.storage().minioSecretKey();
        if (minio != null && PUBLIC_DEV_VALUES.contains(minio)) {
            problems.add("MINIO_SECRET_KEY must not be the development value");
        }
        String adminJwt = props.admin().jwtSecret();
        if (adminJwt == null || adminJwt.getBytes(StandardCharsets.UTF_8).length < 32 || PUBLIC_DEV_VALUES.contains(adminJwt)
                || adminJwt.equals(jwt)) {
            problems.add("ADMIN_JWT_SECRET must be a private value of at least 32 bytes, different from JWT_SECRET");
        }
        String adminPassword = props.admin().bootstrapPassword();
        if (adminPassword != null && !adminPassword.isBlank() && adminPassword.length() < 12) {
            problems.add("ADMIN_BOOTSTRAP_PASSWORD must be at least 12 characters");
        }
        return problems;
    }
}
