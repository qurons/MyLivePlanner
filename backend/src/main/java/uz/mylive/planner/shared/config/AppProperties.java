package uz.mylive.planner.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Security security,
        Ai ai,
        Storage storage
) {
    public record Security(
            Jwt jwt,
            String journalEncryptionKey
    ) {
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
