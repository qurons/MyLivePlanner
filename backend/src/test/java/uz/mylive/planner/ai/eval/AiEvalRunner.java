package uz.mylive.planner.ai.eval;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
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
import uz.mylive.planner.ai.infrastructure.AiUsageRepository;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the golden cases against the real model and writes build/reports/ai-eval/report.md.
 * Costs real tokens, so it only runs with `./gradlew aiEval` and a real ANTHROPIC_API_KEY.
 * Fails when fewer than {@link #PASS_RATE} of the cases pass: a prompt or model change that
 * makes answers worse is caught before it ships.
 */
@Tag("ai-eval")
@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "ANTHROPIC_API_KEY", matches = "sk-ant-.+")
class AiEvalRunner {

    static final double PASS_RATE = 0.9;
    private static final Map<String, String> FEATURE = Map.of(
            "/api/v1/ai/parse", "NL_PARSE",
            "/api/v1/ai/goals/decompose", "GOAL_DECOMPOSE",
            "/api/v1/ai/chat", "COACH_CHAT");

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper om;
    @Autowired private AiUsageRepository usage;

    @Test
    void goldenCasesPass() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        JsonNode cases = om.readTree(getClass().getResourceAsStream("/ai-eval/cases.json"));
        StringBuilder report = new StringBuilder("# AI eval\n\n| case | result | notes |\n|---|---|---|\n");
        int passed = 0;
        for (JsonNode c : cases) {
            String access = om.readTree(mvc.perform(post("/api/v1/auth/guest")
                            .with(r -> { r.setRemoteAddr("10.99." + (int) (Math.random() * 250) + ".1"); return r; })
                            .contentType(MediaType.APPLICATION_JSON).content("{\"locale\":\"en\"}"))
                    .andReturn().getResponse().getContentAsString()).get("accessToken").asString();
            UUID userId = UUID.fromString(om.readTree(new String(
                    Base64.getUrlDecoder().decode(access.split("\\.")[1]), StandardCharsets.UTF_8)).get("sub").asString());
            String endpoint = c.get("endpoint").asString();
            var res = mvc.perform(post(endpoint).header("Authorization", "Bearer " + access)
                    .contentType(MediaType.APPLICATION_JSON).content(c.get("body").toString())).andReturn().getResponse();
            List<String> failures;
            if (res.getStatus() >= 300) {
                failures = List.of("HTTP " + res.getStatus());
            } else {
                String outcome = usage.findTopByUserIdAndFeatureOrderByCreatedAtDesc(userId, FEATURE.get(endpoint))
                        .map(u -> u.getOutcome()).orElse("NONE");
                failures = AiEvalChecks.check(c.get("expect"), om.readTree(res.getContentAsString()), outcome,
                        LocalDate.now(ZoneId.of("Asia/Tashkent")));
            }
            if (failures.isEmpty()) passed++;
            report.append("| ").append(c.get("id").asString()).append(" | ")
                    .append(failures.isEmpty() ? "pass" : "FAIL").append(" | ")
                    .append(String.join("; ", failures).replace("|", "/")).append(" |\n");
        }
        double rate = (double) passed / cases.size();
        report.append("\nPassed ").append(passed).append(" of ").append(cases.size()).append('\n');
        Path out = Path.of("build/reports/ai-eval/report.md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, report.toString());
        assertThat(rate).as("AI eval pass rate, see " + out.toAbsolutePath()).isGreaterThanOrEqualTo(PASS_RATE);
    }
}
