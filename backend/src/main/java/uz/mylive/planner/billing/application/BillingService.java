package uz.mylive.planner.billing.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.billing.api.BillingApi;
import uz.mylive.planner.billing.domain.Plan;
import uz.mylive.planner.billing.domain.Subscription;
import uz.mylive.planner.billing.infrastructure.PlanRepository;
import uz.mylive.planner.billing.infrastructure.SubscriptionRepository;
import uz.mylive.planner.identity.api.IdentityApi;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.billing.infrastructure.GooglePlayClient;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@EnableConfigurationProperties(BillingProperties.class)
public class BillingService implements BillingApi {

    static final String GOOGLE_PLAY = "GOOGLE_PLAY";
    static final Set<String> ENTITLED = Set.of("ACTIVE", "GRACE");
    private static final Logger log = LoggerFactory.getLogger(BillingService.class);

    private final PlanRepository planRepo;
    private final SubscriptionRepository subRepo;
    private final IdentityApi identityApi;
    private final GooglePlayClient googlePlay;
    private final BillingProperties props;
    private final ObjectMapper json;

    public BillingService(PlanRepository planRepo, SubscriptionRepository subRepo, IdentityApi identityApi,
                          GooglePlayClient googlePlay, BillingProperties props, ObjectMapper json) {
        this.planRepo = planRepo;
        this.subRepo = subRepo;
        this.identityApi = identityApi;
        this.googlePlay = googlePlay;
        this.props = props;
        this.json = json;
    }

    /**
     * Verifies a Google Play subscription purchase with Google before granting anything. The plan comes from
     * the purchase's product id (Play product id == plan code, case-insensitive), not from the client.
     * A purchase token belongs to the first account that redeems it.
     */
    @Transactional
    public Subscription verifyGooglePlayPurchase(UUID userId, String purchaseToken) {
        if (props.isFreeLaunch()) {
            throw new ApiException(ErrorCode.FEATURE_UNAVAILABLE, "Purchases are off during the free launch");
        }
        if (!googlePlay.isConfigured()) {
            throw new ApiException(ErrorCode.FEATURE_UNAVAILABLE, "Google Play billing is not configured");
        }
        Optional<Subscription> existing = subRepo.findByProviderAndExternalSubId(GOOGLE_PLAY, purchaseToken);
        if (existing.isPresent() && !existing.get().getUserId().equals(userId)) {
            throw new ApiException(ErrorCode.CONFLICT, "This purchase belongs to another account");
        }
        GooglePlayClient.PlaySubscription purchase = googlePlay.getSubscription(purchaseToken);
        if (purchase == null || !purchase.grantsAccess() || purchase.productId() == null || purchase.expiryTime() == null) {
            throw new ApiException(ErrorCode.PURCHASE_INVALID, "Purchase is unknown or not active");
        }
        Plan plan = planRepo.findByCode(purchase.productId().toUpperCase().replace('.', '_'))
                .filter(p -> !"FREE".equalsIgnoreCase(p.getCode()))
                .orElseThrow(() -> new ApiException(ErrorCode.PURCHASE_INVALID, "Unknown product " + purchase.productId()));

        if (purchase.linkedPurchaseToken() != null) {
            subRepo.findByProviderAndExternalSubId(GOOGLE_PLAY, purchase.linkedPurchaseToken())
                    .filter(old -> old.getUserId().equals(userId))
                    .ifPresent(old -> {
                        old.setStatus("CANCELLED");
                        subRepo.save(old);
                    });
        }

        Subscription sub = existing.orElseGet(Subscription::new);
        sub.setUserId(userId);
        sub.setPlanId(plan.getId());
        sub.setProvider(GOOGLE_PLAY);
        sub.setExternalSubId(purchaseToken);
        applyPlayState(sub, purchase);
        Subscription saved = subRepo.save(sub);

        if (!purchase.acknowledged()) {
            googlePlay.acknowledge(purchase.productId(), purchaseToken);
        }
        refreshPlan(userId);
        return saved;
    }

    /**
     * Google Play real-time developer notification delivered by a Pub/Sub push subscription whose URL carries
     * {@code ?token=<app.billing.google-play.notification-token>}. The notification only says which purchase
     * changed; its state is re-read from Google.
     */
    @Transactional
    public void handleGooglePlayNotification(String token, Map<String, Object> pushBody) {
        String expected = props.googlePlay().notificationToken();
        if (expected == null || expected.isBlank() || token == null
                || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Invalid notification token");
        }
        String purchaseToken = purchaseTokenFrom(pushBody);
        if (purchaseToken == null || !googlePlay.isConfigured()) {
            return;
        }
        Optional<Subscription> known = subRepo.findByProviderAndExternalSubId(GOOGLE_PLAY, purchaseToken);
        if (known.isEmpty()) {
            return; // not redeemed by any account yet; the app's verify call will create it
        }
        Subscription sub = known.get();
        GooglePlayClient.PlaySubscription purchase = googlePlay.getSubscription(purchaseToken);
        if (purchase == null) {
            sub.setStatus("EXPIRED");
        } else {
            applyPlayState(sub, purchase);
        }
        subRepo.save(sub);
        refreshPlan(sub.getUserId());
    }

    @SuppressWarnings("unchecked")
    String purchaseTokenFrom(Map<String, Object> pushBody) {
        try {
            Object message = pushBody == null ? null : pushBody.get("message");
            Object data = message instanceof Map<?, ?> m ? ((Map<String, Object>) m).get("data") : null;
            if (!(data instanceof String encoded)) {
                return null;
            }
            JsonNode n = json.readTree(new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8));
            return n.path("subscriptionNotification").path("purchaseToken").asText(null);
        } catch (RuntimeException ex) {
            log.warn("Ignoring malformed Google Play notification");
            return null;
        }
    }

    private static void applyPlayState(Subscription sub, GooglePlayClient.PlaySubscription purchase) {
        sub.setStatus(switch (purchase.state()) {
            case "SUBSCRIPTION_STATE_ACTIVE" -> "ACTIVE";
            case "SUBSCRIPTION_STATE_IN_GRACE_PERIOD" -> "GRACE";
            case "SUBSCRIPTION_STATE_CANCELED" -> "CANCELLED";
            default -> "EXPIRED";
        });
        sub.setAutoRenew("SUBSCRIPTION_STATE_ACTIVE".equals(purchase.state()));
        if (purchase.expiryTime() != null) {
            sub.setCurrentPeriodEnd(purchase.expiryTime());
        }
    }

    /** A cancelled subscription keeps access until its paid period ends. */
    void refreshPlan(UUID userId) {
        Instant now = Instant.now();
        boolean premium = subRepo.existsByUserIdAndStatusInAndCurrentPeriodEndAfter(
                userId, Set.of("ACTIVE", "GRACE", "CANCELLED"), now);
        identityApi.updatePlan(userId, premium ? "PREMIUM" : "FREE");
    }

    /** Downgrades users whose paid period has ended (hourly; safe to run on several instances). */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT2M")
    @Transactional
    public int expireLapsedSubscriptions() {
        List<Subscription> lapsed = subRepo.findAllByStatusInAndCurrentPeriodEndBefore(
                Set.of("ACTIVE", "GRACE", "CANCELLED"), Instant.now());
        Set<UUID> users = new java.util.HashSet<>();
        for (Subscription s : lapsed) {
            s.setStatus("EXPIRED");
            subRepo.save(s);
            users.add(s.getUserId());
        }
        users.forEach(this::refreshPlan);
        return lapsed.size();
    }

    /** During the free launch nothing is for sale, so only free plans are listed. */
    public List<Plan> listPlans() {
        List<Plan> plans = planRepo.findAllByActiveTrueOrderByPriceAsc();
        if (props.isFreeLaunch()) {
            return plans.stream().filter(p -> p.getPrice() == null || p.getPrice().signum() == 0).toList();
        }
        return plans;
    }

    @Override
    public long countActiveSubscriptions() {
        return subRepo.countByStatus("ACTIVE");
    }

    @Override
    public BigDecimal calculateMrrUzs() {
        // Monthly-normalised price of each paying subscription, from the plan it is on (plans are priced in UZS).
        return subRepo.sumMonthlyRevenue(List.of("ACTIVE", "GRACE"), "UZS").setScale(0, java.math.RoundingMode.HALF_UP);
    }

    @Override
    @Transactional
    public void grantPromoPremium(UUID userId, int days) {
        Plan plan = planRepo.findByCode("PREMIUM_MONTHLY")
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Plan PREMIUM_MONTHLY is missing"));
        Subscription sub = new Subscription();
        sub.setUserId(userId);
        sub.setPlanId(plan.getId());
        sub.setProvider("PROMO");
        sub.setStatus("ACTIVE");
        sub.setAutoRenew(false);
        sub.setCurrentPeriodEnd(Instant.now().plus(days, ChronoUnit.DAYS));
        subRepo.save(sub);
        identityApi.updatePlan(userId, "PREMIUM");
    }

    @Override
    public List<SubscriptionSummary> listRecentSubscriptions() {
        return subRepo.findTop200ByOrderByCreatedAtDesc().stream()
                .map(s -> new SubscriptionSummary(s.getId(), s.getUserId(), s.getProvider(), s.getStatus(), s.getCurrentPeriodEnd()))
                .toList();
    }
}
