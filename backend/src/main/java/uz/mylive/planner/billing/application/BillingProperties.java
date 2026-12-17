package uz.mylive.planner.billing.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.billing")
public record BillingProperties(GooglePlay googlePlay) {

    public BillingProperties {
        googlePlay = googlePlay == null ? new GooglePlay(null, null, null) : googlePlay;
    }

    /**
     * @param packageName              Android application id
     * @param serviceAccountJsonBase64 base64 of the service account JSON key with Play Console finance access
     * @param notificationToken        secret query token on the Pub/Sub push URL for real-time developer notifications
     */
    public record GooglePlay(String packageName, String serviceAccountJsonBase64, String notificationToken) {
    }
}
