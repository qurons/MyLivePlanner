package uz.mylive.planner.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Security security,
        Ai ai,
        Storage storage,
        Admin admin
) {
    public AppProperties {
        admin = admin == null ? new Admin(null, null, null, null, null) : admin;
    }

    /**
     * @param jwtSecret    HMAC key for admin session tokens, separate from the user token key
     * @param requireMfa   admins must pass TOTP before any admin action (default true)
     * @param cookieSecure send the admin session cookie only over HTTPS (default true)
     */
    public record Admin(String bootstrapEmail, String bootstrapPassword, String jwtSecret,
                        Boolean requireMfa, Boolean cookieSecure) {
        public Admin {
            requireMfa = requireMfa == null || requireMfa;
            cookieSecure = cookieSecure == null || cookieSecure;
        }
    }

    public record Security(
            Jwt jwt,
            String journalEncryptionKey,
            java.util.List<String> googleClientIds
    ) {
        public Security {
            googleClientIds = googleClientIds == null ? java.util.List.of() : java.util.List.copyOf(googleClientIds);
        }

        public record Jwt(
                String secret,
                String issuer,
                long accessTtlSeconds,
                long refreshTtlDays
        ) {
        }
    }

    public record Ai(
            double monthlyBudgetUsd,
            String defaultHeavyModel,
            String defaultLightModel
    ) {
    }

    public record Storage(
            String minioEndpoint,
            String minioBucket,
            String minioAccessKey,
            String minioSecretKey,
            String minioRegion
    ) {
        public boolean configured() {
            return minioEndpoint != null && !minioEndpoint.isBlank() && minioBucket != null && !minioBucket.isBlank()
                    && minioAccessKey != null && !minioAccessKey.isBlank() && minioSecretKey != null && !minioSecretKey.isBlank();
        }

        public String region() {
            return minioRegion == null || minioRegion.isBlank() ? "us-east-1" : minioRegion;
        }
    }
}
