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
import uz.mylive.planner.finance.infrastructure.TransactionRepository;
import uz.mylive.planner.planning.domain.PlanPeriod;
import uz.mylive.planner.planning.infrastructure.PlanPeriodRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** AUD-010 weekly review sync, AUD-008 exact amounts and month boundaries in the user's zone. */
@SpringBootTest
@ActiveProfiles("test")
class WeeklyReviewAndMoneySyncApiTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PlanPeriodRepository periodRepo;
    @Autowired private TransactionRepository txRepo;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private String guest() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr("10.78.0.1"); return r; })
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

    private List<JsonNode> pulled(String token, String entity) throws Exception {
        JsonNode feed = objectMapper.readTree(mvc.perform(get("/api/v1/sync/pull?cursor=0&limit=500").header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        List<JsonNode> out = new ArrayList<>();
        for (JsonNode c : feed.get("changes")) if (entity.equals(c.get("entity").asText())) out.add(c);
        return out;
    }

    private static Map<String, Object> review(UUID id, String weekStart, String lesson) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("id", id.toString());
        d.put("weekStart", weekStart);
        d.put("lesson", lesson);
        d.put("influenceStep", "Har kuni 20 daqiqa oʻqish");
        d.put("physical", true);
        d.put("mental", false);
        d.put("social", true);
        d.put("spiritual", false);
        return d;
    }

    @Test
    void weeklyReviewIsStoredAndPublishedForOtherDevices() throws Exception {
        String token = guest();
        UUID id = UUID.randomUUID();
        JsonNode res = push(token, List.of(item("weekly_review", "UPSERT", review(id, "2026-12-14", "Dam olish ham reja"))));
        assertThat(res.get("accepted")).hasSize(1);

        PlanPeriod stored = periodRepo.findById(id).orElseThrow();
        assertThat(stored.getPeriodType()).isEqualTo(PlanPeriod.PeriodType.WEEK);
        assertThat(stored.getPeriodStart()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(stored.getReview()).containsEntry("lesson", "Dam olish ham reja").containsEntry("physical", true);

        List<JsonNode> feed = pulled(token, "weekly_review");
        JsonNode last = feed.get(feed.size() - 1);
        assertThat(last.get("entityId").asText()).isEqualTo(id.toString());
        assertThat(last.get("payload").get("weekStart").asText()).isEqualTo("2026-12-14");
        assertThat(last.get("payload").get("lesson").asText()).isEqualTo("Dam olish ham reja");
        assertThat(last.get("payload").get("social").asBoolean()).isTrue();
    }

    @Test
    void aSecondDevicesIdForTheSameWeekLandsOnTheExistingRow() throws Exception {
        String token = guest();
        UUID first = UUID.randomUUID();
        push(token, List.of(item("weekly_review", "UPSERT", review(first, "2026-12-07", "Birinchi"))));
        UUID second = UUID.randomUUID();
        JsonNode res = push(token, List.of(item("weekly_review", "UPSERT", review(second, "2026-12-07", "Ikkinchi"))));
        assertThat(res.get("accepted")).hasSize(1);

        assertThat(periodRepo.findById(second)).isEmpty();
        assertThat(periodRepo.findById(first).orElseThrow().getReview()).containsEntry("lesson", "Ikkinchi");
        List<JsonNode> feed = pulled(token, "weekly_review");
        assertThat(feed.get(feed.size() - 1).get("entityId").asText()).isEqualTo(first.toString());
    }

    @Test
    void weekStartMustBeAMonday() throws Exception {
        String token = guest();
        JsonNode res = push(token, List.of(item("weekly_review", "UPSERT", review(UUID.randomUUID(), "2026-12-16", "x"))));
        assertThat(res.get("rejected")).hasSize(1);
        assertThat(res.get("rejected").get(0).get("reason").asText()).isEqualTo("INVALID_FIELD");
    }

    @Test
    void reviewSavedThroughTheRestApiAlsoReachesDevices() throws Exception {
        String token = guest();
        mvc.perform(put("/api/v1/plans/WEEK/2026-11-30").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"review\":{\"lesson\":\"Veb orqali\",\"mental\":true}}"))
                .andExpect(status().isOk());
        List<JsonNode> feed = pulled(token, "weekly_review");
        JsonNode payload = feed.get(feed.size() - 1).get("payload");
        assertThat(payload.get("weekStart").asText()).isEqualTo("2026-11-30");
        assertThat(payload.get("lesson").asText()).isEqualTo("Veb orqali");
        assertThat(payload.get("mental").asBoolean()).isTrue();
        assertThat(payload.get("physical").asBoolean()).isFalse();
    }

    @Test
    void amountsSentAsDecimalTextAreKeptExactly() throws Exception {
        String token = guest();
        UUID accountId = UUID.randomUUID();
        UUID txId = UUID.randomUUID();
        JsonNode res = push(token, List.of(
                item("account", "UPSERT", Map.of("id", accountId.toString(), "name", "Naqd", "currency", "UZS")),
                item("transaction", "UPSERT", Map.of("id", txId.toString(), "accountId", accountId.toString(),
                        "type", "EXPENSE", "amount", "1234567.89", "currency", "UZS", "occurredAt", 1_764_583_200_000L))));
        assertThat(res.get("accepted")).hasSize(2);
        assertThat(txRepo.findById(txId).orElseThrow().getAmount()).isEqualByComparingTo("1234567.89");
    }

    @Test
    void monthlySummaryUsesTheUsersOwnMonthNotUtc() throws Exception {
        String token = guest();
        mvc.perform(patch("/api/v1/me").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"timezone\":\"Asia/Tashkent\",\"baseCurrency\":\"UZS\"}"))
                .andExpect(status().isOk());
        UUID accountId = UUID.randomUUID();
        // 1 Dec 2026 02:00 in Tashkent is still 30 Nov in UTC: it belongs to December for this user.
        long earlyDecember = LocalDate.of(2026, 12, 1).atTime(2, 0).atZone(ZoneId.of("Asia/Tashkent")).toInstant().toEpochMilli();
        // 30 Nov 23:30 in Tashkent is 30 Nov in UTC too: November.
        long lateNovember = LocalDate.of(2026, 11, 30).atTime(23, 30).atZone(ZoneId.of("Asia/Tashkent")).toInstant().toEpochMilli();
        push(token, List.of(
                item("account", "UPSERT", Map.of("id", accountId.toString(), "name", "Naqd", "currency", "UZS")),
                item("transaction", "UPSERT", Map.of("id", UUID.randomUUID().toString(), "accountId", accountId.toString(),
                        "type", "EXPENSE", "amount", "1000", "currency", "UZS", "occurredAt", earlyDecember)),
                item("transaction", "UPSERT", Map.of("id", UUID.randomUUID().toString(), "accountId", accountId.toString(),
                        "type", "EXPENSE", "amount", "500", "currency", "UZS", "occurredAt", lateNovember))));
        assertThat(Instant.ofEpochMilli(earlyDecember).toString()).startsWith("2026-11-30");

        JsonNode december = objectMapper.readTree(mvc.perform(get("/api/v1/finance/summary?period=MONTH&date=2026-12-15")
                        .header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(december.get("totalExpense").decimalValue()).isEqualByComparingTo("1000");
    }
}
