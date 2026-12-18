package uz.mylive.planner.billing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.ai.domain.AiUsage;
import uz.mylive.planner.ai.infrastructure.AiUsageRepository;
import uz.mylive.planner.analytics.infrastructure.DailyActiveUserRepository;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Free launch: one entitlement source, nothing for sale, AI quotas from the server, activity counted. */
@SpringBootTest
@ActiveProfiles("test")
class FreeLaunchApiTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AiUsageRepository usageRepo;
    @Autowired private DailyActiveUserRepository activeRepo;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private String guestToken() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/guest").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(body).get("accessToken").asText();
    }

    private UUID userId(String bearer) {
        String payload = bearer.substring(7).split("\\.")[1];
        JsonNode claims = objectMapper.readTree(new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8));
        return UUID.fromString(claims.get("sub").asText());
    }

    private void use(UUID userId, String feature, int times) {
        for (int i = 0; i < times; i++) {
            AiUsage u = new AiUsage();
            u.setUserId(userId);
            u.setFeature(feature);
            u.setProvider("TEST");
            u.setModel("test");
            u.setCostUsd(BigDecimal.ZERO);
            u.setOutcome("OK");
            usageRepo.save(u);
        }
    }

    @Test
    void entitlementsAreGenerousAndNothingIsSold() throws Exception {
        String token = guestToken();
        mvc.perform(get("/api/v1/billing/entitlements").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("FREE"))
                .andExpect(jsonPath("$.freeLaunch").value(true))
                .andExpect(jsonPath("$.paymentsEnabled").value(false))
                .andExpect(jsonPath("$.maxGoals").value(-1))
                .andExpect(jsonPath("$.maxHabits").value(-1))
                .andExpect(jsonPath("$.ai.CHAT.limit").value(20))
                .andExpect(jsonPath("$.ai.CHAT.window").value("DAY"))
                .andExpect(jsonPath("$.ai.GOAL_DECOMPOSE.window").value("MONTH"));

        String plans = mvc.perform(get("/api/v1/billing/plans").header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(objectMapper.readTree(plans).findValuesAsString("code")).containsExactly("FREE");

        mvc.perform(post("/api/v1/billing/google/verify").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"purchaseToken\":\"t\"}"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void aiQuotaComesFromEntitlementsAndCountsEveryChatFeature() throws Exception {
        String token = guestToken();
        UUID user = userId(token);
        // Wizard calls share the chat quota with plain chat.
        use(user, "COACH_CHAT", 15);
        use(user, "ODYSSEY_PLANS", 5);

        mvc.perform(get("/api/v1/ai/usage").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.freeLaunch").value(true))
                .andExpect(jsonPath("$.paymentsEnabled").value(false))
                .andExpect(jsonPath("$.chatUsedToday").value(20))
                .andExpect(jsonPath("$.chatLimitDaily").value(20))
                .andExpect(jsonPath("$.quotas[?(@.quota=='CHAT')].resetAt").exists());

        mvc.perform(post("/api/v1/ai/chat").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"Salom\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("AI_LIMIT_REACHED"));
    }

    @Test
    void monthlyQuotaResetsAtStartOfNextMonth() throws Exception {
        String token = guestToken();
        use(userId(token), "GOAL_DECOMPOSE", 10);
        String body = mvc.perform(post("/api/v1/ai/goals/decompose").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"goalStatement\":\"Kitob yozish\",\"targetYear\":2030}"))
                .andExpect(status().isTooManyRequests()).andReturn().getResponse().getContentAsString();
        assertThat(body).contains("oylik");
        String resetAt = objectMapper.readTree(body).findValue("resetAt").asText();
        LocalDate reset = java.time.OffsetDateTime.parse(resetAt).toLocalDate();
        assertThat(reset.getDayOfMonth()).isEqualTo(1);
        assertThat(reset).isAfter(LocalDate.now(ZoneOffset.UTC).minusDays(1));
    }

    @Test
    void periodReviewIsNotBehindAPaywall() throws Exception {
        String token = guestToken();
        mvc.perform(post("/api/v1/ai/reviews/WEEK").header("Authorization", token))
                .andExpect(status().is(org.hamcrest.Matchers.not(402)));
    }

    @Test
    void successfulCallsMarkTheUserActiveForTheDay() throws Exception {
        String token = guestToken();
        mvc.perform(get("/api/v1/billing/entitlements").header("Authorization", token)).andExpect(status().isOk());
        assertThat(activeRepo.countDistinctUsers(LocalDate.now(ZoneOffset.UTC), LocalDate.now(ZoneOffset.UTC))).isPositive();
        assertThat(activeRepo.findByUsersSince(java.util.List.of(userId(token)), LocalDate.now(ZoneOffset.UTC).minusDays(1))).hasSize(1);
    }
}
