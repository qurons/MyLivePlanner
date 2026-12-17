package uz.mylive.planner.billing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface BillingApi {
    record SubscriptionSummary(UUID id, UUID userId, String provider, String status, Instant currentPeriodEnd) {}

    long countActiveSubscriptions();
    BigDecimal calculateMrrUzs();
    void grantPromoPremium(UUID userId, int days);
    List<SubscriptionSummary> listRecentSubscriptions();
}
