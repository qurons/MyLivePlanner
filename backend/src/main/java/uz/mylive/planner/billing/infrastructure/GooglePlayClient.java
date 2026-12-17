package uz.mylive.planner.billing.infrastructure;

import java.time.Instant;

/** Reads subscription purchases from the Google Play Developer API (purchases.subscriptionsv2). */
public interface GooglePlayClient {

    /**
     * @param state            Play subscriptionState, e.g. SUBSCRIPTION_STATE_ACTIVE
     * @param productId        the subscription product id of the purchase's line item
     * @param expiryTime       end of the paid period
     * @param acknowledged     whether the purchase has been acknowledged
     * @param linkedPurchaseToken token of the purchase this one replaces (upgrade/resubscribe), or null
     */
    record PlaySubscription(String state, String productId, Instant expiryTime, boolean acknowledged,
                            String linkedPurchaseToken, boolean testPurchase) {

        public boolean grantsAccess() {
            return "SUBSCRIPTION_STATE_ACTIVE".equals(state) || "SUBSCRIPTION_STATE_IN_GRACE_PERIOD".equals(state);
        }
    }

    boolean isConfigured();

    /** Returns the purchase, or null when Google does not know the token. */
    PlaySubscription getSubscription(String purchaseToken);

    void acknowledge(String productId, String purchaseToken);
}
