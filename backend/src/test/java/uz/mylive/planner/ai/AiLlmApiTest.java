package uz.mylive.planner.ai;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.ai.application.LlmClient;
import uz.mylive.planner.ai.domain.AiPrompt;
import uz.mylive.planner.ai.domain.AiUsage;
import uz.mylive.planner.ai.infrastructure.AiPromptRepository;
import uz.mylive.planner.ai.infrastructure.AiUsageRepository;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** AI features call the model, validate what comes back, and record honest usage. */
@SpringBootTest
@ActiveProfiles("test")
@Import(AiLlmApiTest.FakeLlmConfig.class)
class AiLlmApiTest {

    /** Scripted stand-in for Claude: each call takes the next answer. */
    static final class FakeLlm implements LlmClient {
        final Deque<Function<String, LlmReply>> script = new ArrayDeque<>();
        String lastSystem;
        String lastModel;

        @Override
        public LlmReply call(String model, String system, String user, Object tools, int maxTokens) {
            lastSystem = system;
            lastModel = model;
            return script.isEmpty() ? new LlmReply("ok", 1, 1) : script.poll().apply(user);
        }
    }

    @TestConfiguration
    static class FakeLlmConfig {
        @Bean
        @Primary
        FakeLlm fakeLlm() {
            return new FakeLlm();
        }
    }

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper om;
    @Autowired private FakeLlm llm;
    @Autowired private AiUsageRepository usageRepo;
    @Autowired private AiPromptRepository promptRepo;
    private MockMvc mvc;
    private String token;
    private UUID userId;

    @BeforeEach
    void setup() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        llm.script.clear();
        String access = om.readTree(mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr("10.77." + (int) (Math.random() * 200) + ".1"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("accessToken").asString();
        token = "Bearer " + access;
        String claims = new String(Base64.getUrlDecoder().decode(access.split("\\.")[1]), StandardCharsets.UTF_8);
        userId = UUID.fromString(om.readTree(claims).get("sub").asString());
    }

    private JsonNode postJson(String path, String body) throws Exception {
        return om.readTree(mvc.perform(post(path).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString());
    }

    private AiUsage lastUsage(String feature) {
        return usageRepo.findTopByUserIdAndFeatureOrderByCreatedAtDesc(userId, feature).orElseThrow();
    }

    @Test
    void chatUsesTheModelAndRecordsRealTokensAndCost() throws Exception {
        llm.script.add(u -> new LlmClient.LlmReply("Start with one 30-minute task today.", 1000, 200));
        JsonNode res = postJson("/api/v1/ai/chat", "{\"message\":\"How do I start?\"}");
        assertThat(res.get("reply").asString()).isEqualTo("Start with one 30-minute task today.");
        AiUsage u = lastUsage("COACH_CHAT");
        assertThat(u.getOutcome()).isEqualTo("SUCCESS");
        assertThat(u.getTokensIn()).isEqualTo(1000);
        assertThat(u.getModel()).isEqualTo("claude-sonnet-5-5");
        // Sonnet 5.5: $2 in / $10 out per million tokens.
        assertThat(u.getCostUsd()).isEqualByComparingTo(new BigDecimal("0.004"));
    }

    @Test
    void decomposeAcceptsValidJsonEvenInsideCodeFences() throws Exception {
        llm.script.add(u -> new LlmClient.LlmReply("""
                ```json
                {"vision":"Run a marathon by 2030","longTermGoals":[{"title":"Marathon","level":"LONG_TERM","targetYear":2030,"metricType":"BOOLEAN"}],
                 "yearlyGoals":[{"title":"Run a half marathon","level":"YEARLY"}],"quarterlyKeyResults":[{"title":"Run 10 km","level":"QUARTERLY"}],
                 "firstWeekTasks":[{"title":"Buy running shoes","durationMin":60,"quadrant":"Q2","isBigRock":true}]}
                ```""", 300, 400));
        JsonNode s = postJson("/api/v1/ai/goals/decompose", "{\"goalStatement\":\"Run a marathon\",\"targetYear\":2030}");
        assertThat(s.get("payload").get("vision").asString()).isEqualTo("Run a marathon by 2030");
        assertThat(s.get("payload").get("firstWeekTasks").get(0).get("title").asString()).isEqualTo("Buy running shoes");
        assertThat(lastUsage("GOAL_DECOMPOSE").getOutcome()).isEqualTo("SUCCESS");
    }

    @Test
    void invalidOutputIsNeverUsedAndIsRecordedAsSuch() throws Exception {
        llm.script.add(u -> new LlmClient.LlmReply("{\"vision\":\"\",\"firstWeekTasks\":[]}", 100, 50));
        JsonNode s = postJson("/api/v1/ai/goals/decompose", "{\"goalStatement\":\"Learn Spanish\",\"targetYear\":2028}");
        assertThat(s.get("payload").get("vision").asString()).contains("Learn Spanish"); // the safe fallback
        AiUsage u = lastUsage("GOAL_DECOMPOSE");
        assertThat(u.getOutcome()).isEqualTo("INVALID_OUTPUT");
        assertThat(u.getTokensOut()).isEqualTo(50);
    }

    @Test
    void aFailedCallIsRecordedAsFailedNotSuccess() throws Exception {
        llm.script.add(u -> { throw new IllegalStateException("overloaded"); });
        JsonNode res = postJson("/api/v1/ai/chat", "{\"message\":\"Hi\"}");
        assertThat(res.get("reply").asString()).isNotBlank();
        assertThat(lastUsage("COACH_CHAT").getOutcome()).isEqualTo("FAILED");
    }

    @Test
    void parseUnderstandsAnyLanguageThroughTheModel() throws Exception {
        llm.script.add(u -> new LlmClient.LlmReply(
                "{\"kind\":\"TRANSACTION\",\"payload\":{\"type\":\"EXPENSE\",\"amount\":12.5,\"currency\":\"EUR\",\"note\":\"Lunch\"}}", 80, 40));
        JsonNode s = postJson("/api/v1/ai/parse", "{\"text\":\"lunch 12.50 euro\"}");
        assertThat(s.get("type").asString()).isEqualTo("TRANSACTION");
        assertThat(s.get("payload").get("currency").asString()).isEqualTo("EUR");
        assertThat(lastUsage("NL_PARSE").getModel()).isEqualTo("claude-haiku-5-5");
    }

    @Test
    void anActivePromptFromTheAdminPanelReplacesTheBuiltInOne() throws Exception {
        AiPrompt p = new AiPrompt();
        p.setPromptKey("coach.chat");
        p.setLocale("uz-Latn");
        p.setVersion(900 + (int) (Math.random() * 1000));
        p.setText("CUSTOM COACH PROMPT");
        p.setModel("claude-haiku-5-5");
        p.setTrafficPct(100);
        p.setActive(true);
        promptRepo.save(p);
        try {
            postJson("/api/v1/ai/chat", "{\"message\":\"Hi\"}");
            assertThat(llm.lastSystem).startsWith("CUSTOM COACH PROMPT");
            assertThat(llm.lastModel).isEqualTo("claude-haiku-5-5");
        } finally {
            promptRepo.delete(p);
        }
    }
}
