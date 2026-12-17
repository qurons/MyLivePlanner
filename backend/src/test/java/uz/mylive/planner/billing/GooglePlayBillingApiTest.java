package uz.mylive.planner.billing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.billing.application.BillingService;
import uz.mylive.planner.billing.infrastructure.GooglePlayClient;
import uz.mylive.planner.billing.infrastructure.GooglePlayClient.PlaySubscription;
import uz.mylive.planner.billing.domain.Plan;
import uz.mylive.planner.billing.infrastructure.PlanRepository;
import uz.mylive.planner.billing.infrastructure.SubscriptionRepository;
import uz.mylive.planner.identity.infrastructure.UserRepository;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "app.billing.google-play.notification-token=test-push-token")
class GooglePlayBillingApiTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepo;
    @Autowired private SubscriptionRepository subRepo;
    @Autowired private BillingService billingService;
    @Autowired private PlanRepository planRepo;
    @MockitoBean private GooglePlayClient play;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        when(play.isConfigured()).thenReturn(true);
        for (String code : new String[]{"FREE", "PREMIUM_MONTHLY", "PREMIUM_YEARLY"}) {
            if (planRepo.findByCode(code).isEmpty()) {
                Plan p = new Plan();
                p.setCode(code);
                p.setName(code);
                p.setPeriod(code.endsWith("YEARLY") ? "YEARLY" : "MONTHLY");
                p.setPrice(BigDecimal.ONE);
                planRepo.save(p);
            }
        }
    }

    private record Session(String bearer, UUID userId) {}

    private Session guest() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr("10.1.2." + (int) (Math.random() * 250)); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode n = objectMapper.readTree(body);
        return new Session("Bearer " + n.get("accessToken").asText(), UUID.fromString(n.get("userId").asText()));
    }

    private ResultActions verifyPurchase(Session s, String token) throws Exception {
        return mvc.perform(post("/api/v1/billing/google/verify").header("Authorization", s.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"planCode\":\"PREMIUM_YEARLY\",\"purchaseToken\":\"" + token + "\"}"));
    }

    private static PlaySubscription active(String product, Instant expiry) {
        return new PlaySubscription("SUBSCRIPTION_STATE_ACTIVE", product, expiry, false, null, false);
    }

    private String plan(UUID userId) {
        return userRepo.findById(userId).orElseThrow().getPlan().name();
    }

    @Test
    void verifiedPurchaseGrantsPremiumForTheProductBoughtAndIsAcknowledged() throws Exception {
        Session alice = guest();
        Instant expiry = Instant.now().plusSeconds(30 * 86400L);
        when(play.getSubscription("tok-ok")).thenReturn(active("premium_monthly", expiry));

        verifyPurchase(alice, "tok-ok").andExpect(status().isOk());

        assertThat(plan(alice.userId())).isEqualTo("PREMIUM");
        var sub = subRepo.findByProviderAndExternalSubId("GOOGLE_PLAY", "tok-ok").orElseThrow();
        assertThat(sub.getCurrentPeriodEnd()).isEqualTo(expiry);
        assertThat(sub.getPlanId()).isEqualTo(planRepo.findByCode("PREMIUM_MONTHLY").orElseThrow().getId());
        verify(play).acknowledge("premium_monthly", "tok-ok");
    }

    @Test
    void madeUpOrInactiveTokenGrantsNothing() throws Exception {
        Session s = guest();
        when(play.getSubscription("tok-fake")).thenReturn(null);
        verifyPurchase(s, "tok-fake").andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code").value("PURCHASE_INVALID"));
        when(play.getSubscription("tok-expired")).thenReturn(new PlaySubscription(
                "SUBSCRIPTION_STATE_EXPIRED", "premium_monthly", Instant.now().minusSeconds(60), true, null, false));
        verifyPurchase(s, "tok-expired").andExpect(status().isPaymentRequired());
        assertThat(plan(s.userId())).isEqualTo("FREE");
        verify(play, never()).acknowledge(anyString(), anyString());
    }

    @Test
    void oneTokenCannotUpgradeASecondAccount() throws Exception {
        Session alice = guest();
        Session mallory = guest();
        when(play.getSubscription("tok-shared")).thenReturn(active("premium_yearly", Instant.now().plusSeconds(86400)));
        verifyPurchase(alice, "tok-shared").andExpect(status().isOk());
        verifyPurchase(mallory, "tok-shared").andExpect(status().isConflict());
        assertThat(plan(mallory.userId())).isEqualTo("FREE");
    }

    @Test
    void unconfiguredBillingRefuses() throws Exception {
        when(play.isConfigured()).thenReturn(false);
        verifyPurchase(guest(), "tok-any").andExpect(status().isServiceUnavailable());
    }

    @Test
    void notificationNeedsTheSecretTokenAndRereadsStateFromGoogle() throws Exception {
        Session s = guest();
        when(play.getSubscription("tok-rtdn")).thenReturn(active("premium_monthly", Instant.now().plusSeconds(86400)));
        verifyPurchase(s, "tok-rtdn").andExpect(status().isOk());

        String data = Base64.getEncoder().encodeToString(
                "{\"subscriptionNotification\":{\"notificationType\":13,\"purchaseToken\":\"tok-rtdn\"}}".getBytes(StandardCharsets.UTF_8));
        String push = "{\"message\":{\"data\":\"" + data + "\"}}";

        mvc.perform(post("/api/v1/billing/webhooks/google-play?token=wrong").contentType(MediaType.APPLICATION_JSON).content(push))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/billing/webhooks/google-play").contentType(MediaType.APPLICATION_JSON).content(push))
                .andExpect(status().isUnauthorized());
        assertThat(plan(s.userId())).isEqualTo("PREMIUM");

        when(play.getSubscription("tok-rtdn")).thenReturn(new PlaySubscription(
                "SUBSCRIPTION_STATE_EXPIRED", "premium_monthly", Instant.now().minusSeconds(5), true, null, false));
        mvc.perform(post("/api/v1/billing/webhooks/google-play?token=test-push-token").contentType(MediaType.APPLICATION_JSON).content(push))
                .andExpect(status().isOk());
        assertThat(plan(s.userId())).isEqualTo("FREE");
    }

    @Test
    void expiryJobDowngradesWhenThePaidPeriodEnds() throws Exception {
        Session s = guest();
        when(play.getSubscription("tok-lapse")).thenReturn(active("premium_monthly", Instant.now().plusSeconds(86400)));
        verifyPurchase(s, "tok-lapse").andExpect(status().isOk());
        var sub = subRepo.findByProviderAndExternalSubId("GOOGLE_PLAY", "tok-lapse").orElseThrow();
        sub.setCurrentPeriodEnd(Instant.now().minusSeconds(1));
        subRepo.save(sub);

        assertThat(billingService.expireLapsedSubscriptions()).isGreaterThanOrEqualTo(1);
        assertThat(plan(s.userId())).isEqualTo("FREE");
        assertThat(subRepo.findByProviderAndExternalSubId("GOOGLE_PLAY", "tok-lapse").orElseThrow().getStatus()).isEqualTo("EXPIRED");
    }
}
