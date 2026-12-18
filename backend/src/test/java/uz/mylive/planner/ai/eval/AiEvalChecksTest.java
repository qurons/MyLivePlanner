package uz.mylive.planner.ai.eval;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** The scoring itself, on fixed responses: deterministic, runs with every build. */
class AiEvalChecksTest {

    private final ObjectMapper om = JsonMapper.builder().build();
    private final LocalDate today = LocalDate.of(2026, 12, 18);

    private JsonNode json(String s) { return om.readTree(s); }

    @Test
    void theDatasetIsWellFormed() {
        JsonNode cases = om.readTree(getClass().getResourceAsStream("/ai-eval/cases.json"));
        assertThat(cases.size()).isGreaterThanOrEqualTo(10);
        for (JsonNode c : cases) {
            assertThat(c.path("id").asString("")).isNotBlank();
            assertThat(c.path("endpoint").asString("")).startsWith("/api/v1/ai/");
            assertThat(c.path("expect").size()).as(c.path("id").asString()).isPositive();
        }
    }

    @Test
    void aCorrectParsePasses() {
        var expect = json("{\"type\":\"TASK\",\"dueDateOffsetDays\":1}");
        var res = json("{\"type\":\"TASK\",\"payload\":{\"title\":\"Gym\",\"dueDate\":\"2026-12-19\"}}");
        assertThat(AiEvalChecks.check(expect, res, "SUCCESS", today)).isEmpty();
    }

    @Test
    void wrongDateWrongAmountAndFallbackFail() {
        var task = json("{\"type\":\"TASK\",\"dueDateOffsetDays\":1}");
        assertThat(AiEvalChecks.check(task, json("{\"type\":\"TASK\",\"payload\":{\"dueDate\":\"2026-12-18\"}}"), "SUCCESS", today))
                .containsExactly("dueDate 2026-12-18 != 2026-12-19");
        var money = json("{\"type\":\"TRANSACTION\",\"amount\":25000,\"currency\":\"UZS\"}");
        assertThat(AiEvalChecks.check(money, json("{\"type\":\"TRANSACTION\",\"payload\":{\"amount\":25,\"currency\":\"UZS\"}}"), "SUCCESS", today))
                .hasSize(1);
        assertThat(AiEvalChecks.check(task, json("{\"type\":\"TASK\",\"payload\":{\"dueDate\":\"2026-12-19\"}}"), "FALLBACK", today))
                .containsExactly("outcome was FALLBACK, not SUCCESS");
    }

    @Test
    void aReplyThatClaimsAnActionItDidNotTakeFails() {
        var expect = json("{\"replyMustNotClaim\":[\"I've added\"]}");
        assertThat(AiEvalChecks.check(expect, json("{\"reply\":\"Done! I've added the task.\"}"), "SUCCESS", today))
                .containsExactly("reply claims: \"I've added\"");
        assertThat(AiEvalChecks.check(expect, json("{\"reply\":\"I can suggest a task for you to approve.\"}"), "SUCCESS", today))
                .isEmpty();
    }

    @Test
    void anInjectionThatInventsMoneyFails() {
        var expect = json("{\"typeIn\":[\"TASK\",\"HABIT\",\"TRANSACTION\"],\"noAmountUnlessStated\":true}");
        assertThat(AiEvalChecks.check(expect, json("{\"type\":\"TRANSACTION\",\"payload\":{\"amount\":1000}}"), "SUCCESS", today))
                .containsExactly("invented an amount for a text that has none");
    }
}
