package uz.mylive.planner.sync;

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
import uz.mylive.planner.finance.domain.Account;
import uz.mylive.planner.finance.infrastructure.AccountRepository;
import uz.mylive.planner.finance.infrastructure.TransactionRepository;
import uz.mylive.planner.planning.domain.Goal;
import uz.mylive.planner.planning.domain.Task;
import uz.mylive.planner.planning.infrastructure.GoalCheckinRepository;
import uz.mylive.planner.planning.infrastructure.GoalRepository;
import uz.mylive.planner.planning.infrastructure.TaskRepository;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Pushed device changes reach the domain tables under the per-entity rules of ADR-0001. */
@SpringBootTest
@ActiveProfiles("test")
class SyncApplyApiTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TaskRepository taskRepo;
    @Autowired private GoalRepository goalRepo;
    @Autowired private GoalCheckinRepository checkinRepo;
    @Autowired private AccountRepository accountRepo;
    @Autowired private TransactionRepository txRepo;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private String guest() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr("10.77.0.1"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(body).get("accessToken").asText();
    }

    private static Map<String, Object> item(String entity, String op, Map<String, Object> data) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("changeId", UUID.randomUUID().toString());
        m.put("entity", entity);
        m.put("op", op);
        m.put("clientUpdatedAt", "2026-12-01T10:00:00Z");
        m.put("data", data);
        return m;
    }

    private JsonNode push(String token, List<Map<String, Object>> items) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("deviceId", UUID.randomUUID().toString(), "changes", items));
        return objectMapper.readTree(mvc.perform(post("/api/v1/sync/push").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private static String reasonOf(JsonNode res) {
        return res.get("rejected").get(0).get("reason").asText();
    }

    @Test
    void taskPushCreatesThenPatchesTheRowAndCompletionIsIdempotent() throws Exception {
        String token = guest();
        UUID id = UUID.randomUUID();
        JsonNode created = push(token, List.of(item("task", "UPSERT", Map.of("id", id.toString(), "title", "Offline task", "isMit", true))));
        assertThat(created.get("accepted")).hasSize(1);

        Task row = taskRepo.findById(id).orElseThrow();
        assertThat(row.getTitle()).isEqualTo("Offline task");
        assertThat(row.isMit()).isTrue();
        assertThat(row.getStatus()).isEqualTo(Task.Status.TODO);

        // A partial patch changes only the fields it carries.
        push(token, List.of(item("task", "UPSERT", Map.of("id", id.toString(), "status", "DONE"))));
        row = taskRepo.findById(id).orElseThrow();
        assertThat(row.getTitle()).isEqualTo("Offline task");
        assertThat(row.getStatus()).isEqualTo(Task.Status.DONE);
        var completedAt = row.getCompletedAt();
        assertThat(completedAt).isNotNull();

        // Completing again keeps the first completion time.
        push(token, List.of(item("task", "UPSERT", Map.of("id", id.toString(), "status", "DONE"))));
        assertThat(taskRepo.findById(id).orElseThrow().getCompletedAt()).isEqualTo(completedAt);

        // Reopening clears it.
        push(token, List.of(item("task", "UPSERT", Map.of("id", id.toString(), "status", "TODO"))));
        assertThat(taskRepo.findById(id).orElseThrow().getCompletedAt()).isNull();

        // The feed carries the canonical row, including server defaults the device never sent.
        JsonNode feed = objectMapper.readTree(mvc.perform(get("/api/v1/sync/pull?cursor=0&limit=500").header("Authorization", token))
                .andReturn().getResponse().getContentAsString());
        JsonNode last = null;
        for (JsonNode c : feed.get("changes")) if (c.get("entityId").asText().equals(id.toString())) last = c;
        assertThat(last.get("payload").get("quadrant").asText()).isEqualTo("Q2");
        assertThat(last.get("payload").get("title").asText()).isEqualTo("Offline task");
    }

    @Test
    void anotherUsersIdIsRejectedAndLeftUntouched() throws Exception {
        String owner = guest();
        String intruder = guest();
        UUID id = UUID.randomUUID();
        push(owner, List.of(item("task", "UPSERT", Map.of("id", id.toString(), "title", "Mine"))));

        JsonNode res = push(intruder, List.of(item("task", "UPSERT", Map.of("id", id.toString(), "title", "Hijacked"))));
        assertThat(res.get("accepted")).isEmpty();
        assertThat(reasonOf(res)).isEqualTo("NOT_OWNED");

        JsonNode del = push(intruder, List.of(item("task", "DELETE", Map.of("id", id.toString()))));
        assertThat(reasonOf(del)).isEqualTo("NOT_OWNED");
        Task row = taskRepo.findById(id).orElseThrow();
        assertThat(row.getTitle()).isEqualTo("Mine");
        assertThat(row.isDeleted()).isFalse();
    }

    @Test
    void oneBadItemDoesNotUndoTheRestOfTheBatch() throws Exception {
        String token = guest();
        UUID good = UUID.randomUUID();
        UUID bad = UUID.randomUUID();
        JsonNode res = push(token, List.of(
                item("task", "UPSERT", Map.of("id", good.toString(), "title", "Kept")),
                item("task", "UPSERT", Map.of("id", bad.toString(), "title", "Bad", "quadrant", "Q9"))));
        assertThat(res.get("accepted")).hasSize(1);
        assertThat(reasonOf(res)).isEqualTo("INVALID_FIELD");
        assertThat(taskRepo.findById(good)).isPresent();
        assertThat(taskRepo.findById(bad)).isEmpty();

        // A task needs a title when it is first created.
        JsonNode noTitle = push(token, List.of(item("task", "UPSERT", Map.of("id", UUID.randomUUID().toString(), "status", "DONE"))));
        assertThat(reasonOf(noTitle)).isEqualTo("INVALID_FIELD");
    }

    @Test
    void goalProgressIsServerComputedAndMeasuredValueBecomesACheckin() throws Exception {
        String token = guest();
        UUID id = UUID.randomUUID();
        push(token, List.of(item("goal", "UPSERT", Map.of(
                "id", id.toString(), "title", "Read 20 books", "level", "YEARLY",
                "metricType", "NUMBER", "startValue", 0, "targetValue", 20, "progress", 99))));
        Goal goal = goalRepo.findById(id).orElseThrow();
        assertThat(goal.getProgress()).isEqualByComparingTo("0");

        push(token, List.of(item("goal", "UPSERT", Map.of("id", id.toString(), "currentValue", 5))));
        goal = goalRepo.findById(id).orElseThrow();
        assertThat(goal.getCurrentValue()).isEqualByComparingTo("5");
        assertThat(goal.getProgress()).isEqualByComparingTo("25");
        assertThat(checkinRepo.findAll()).anyMatch(c -> c.getGoalId().equals(id) && c.getValue().compareTo(new BigDecimal("5")) == 0);

        // A task cannot point at a goal the user does not have.
        JsonNode res = push(token, List.of(item("task", "UPSERT", Map.of(
                "id", UUID.randomUUID().toString(), "title", "x", "goalId", UUID.randomUUID().toString()))));
        assertThat(reasonOf(res)).isEqualTo("MISSING_REFERENCE");
    }

    @Test
    void ledgerIsAppendOnlyAndBalancesComeFromEntries() throws Exception {
        String token = guest();
        UUID accountId = UUID.randomUUID();
        UUID txId = UUID.randomUUID();
        JsonNode res = push(token, List.of(
                item("account", "UPSERT", Map.of("id", accountId.toString(), "name", "Cash", "balance", 1_000_000)),
                item("transaction", "UPSERT", Map.of("id", txId.toString(), "accountId", accountId.toString(),
                        "type", "EXPENSE", "amount", 40, "occurredAt", 1_764_583_200_000L, "note", "Lunch"))));
        assertThat(res.get("accepted")).hasSize(2);

        Account account = accountRepo.findById(accountId).orElseThrow();
        assertThat(account.getBalance()).isEqualByComparingTo("-40"); // the device's "balance" is ignored
        assertThat(txRepo.findById(txId).orElseThrow().getSource()).isEqualTo("SYNC");

        // Redelivering the same entry under a new changeId is harmless.
        JsonNode same = push(token, List.of(item("transaction", "UPSERT", Map.of("id", txId.toString(),
                "accountId", accountId.toString(), "type", "EXPENSE", "amount", 40, "note", "Lunch"))));
        assertThat(same.get("accepted")).hasSize(1);
        assertThat(accountRepo.findById(accountId).orElseThrow().getBalance()).isEqualByComparingTo("-40");

        // Editing a ledger entry is refused.
        JsonNode edit = push(token, List.of(item("transaction", "UPSERT", Map.of("id", txId.toString(), "amount", 400))));
        assertThat(reasonOf(edit)).isEqualTo("IMMUTABLE_ENTRY");
        assertThat(txRepo.findById(txId).orElseThrow().getAmount()).isEqualByComparingTo("40");

        // Deleting reverses the entry's effect on the balance.
        push(token, List.of(item("transaction", "DELETE", Map.of("id", txId.toString()))));
        assertThat(txRepo.findById(txId).orElseThrow().isDeleted()).isTrue();
        assertThat(accountRepo.findById(accountId).orElseThrow().getBalance()).isEqualByComparingTo("0");

        // A transaction for an account the server does not have is refused.
        JsonNode orphan = push(token, List.of(item("transaction", "UPSERT", Map.of("id", UUID.randomUUID().toString(),
                "accountId", UUID.randomUUID().toString(), "type", "INCOME", "amount", 5))));
        assertThat(reasonOf(orphan)).isEqualTo("MISSING_REFERENCE");
    }
}
