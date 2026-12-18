package uz.mylive.planner.billing.infrastructure;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import uz.mylive.planner.billing.application.BillingProperties;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class GooglePlayApiClientTest {

    @Test
    void parsesSubscriptionsV2Response() {
        var body = JsonMapper.builder().build().readTree("""
                {"subscriptionState":"SUBSCRIPTION_STATE_IN_GRACE_PERIOD",
                 "acknowledgementState":"ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED",
                 "linkedPurchaseToken":"old-token",
                 "lineItems":[{"productId":"premium_yearly","expiryTime":"2027-12-18T10:00:00.123Z"}]}
                """);
        var p = GooglePlayApiClient.parse(body);
        assertThat(p.state()).isEqualTo("SUBSCRIPTION_STATE_IN_GRACE_PERIOD");
        assertThat(p.grantsAccess()).isTrue();
        assertThat(p.productId()).isEqualTo("premium_yearly");
        assertThat(p.expiryTime()).isEqualTo(Instant.parse("2027-12-18T10:00:00.123Z"));
        assertThat(p.acknowledged()).isTrue();
        assertThat(p.linkedPurchaseToken()).isEqualTo("old-token");
        assertThat(p.testPurchase()).isFalse();
    }

    @Test
    void isUnconfiguredWithoutPackageAndKey() {
        var client = new GooglePlayApiClient(new BillingProperties(null, null), JsonMapper.builder().build());
        assertThat(client.isConfigured()).isFalse();
    }
}
