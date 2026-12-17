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
        admin = admin == null ? new Admin(null, null) : admin;
    }

    public record Admin(String bootstrapEmail, String bootstrapPassword) {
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
            String minioSecretKey
    ) {
    }
}
