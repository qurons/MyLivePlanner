package uz.mylive.planner.sync;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.planning.domain.Habit;
import uz.mylive.planner.planning.infrastructure.HabitRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The wire contract the mobile SyncEngine relies on: clientUpdatedAt is ISO-8601 UTC as the app sends
 * it (AUD-003), and a habit check-in pushed through sync reaches the habit log and comes back in the
 * feed with streaks and lastDoneDate (AUD-006).
 */
@SpringBootTest
@ActiveProfiles("test")
class SyncContractTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private HabitRepository habitRepo;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private String guest() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr("10.77.0.2"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(body).get("accessToken").asText();
    }

    private static Map<String, Object> item(String entity, String clientUpdatedAt, Map<String, Object> data) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("changeId", UUID.randomUUID().toString());
        m.put("entity", entity);
        m.put("op", "UPSERT");
        m.put("clientUpdatedAt", clientUpdatedAt);
        m.put("data", data);
        return m;
    }

    private ResultActions pushRaw(String token, List<Map<String, Object>> items) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("deviceId", UUID.randomUUID().toString(), "changes", items));
        return mvc.perform(post("/api/v1/sync/push").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private JsonNode push(String token, List<Map<String, Object>> items) throws Exception {
        return objectMapper.readTree(pushRaw(token, items).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private JsonNode lastHabitInFeed(String token, UUID id) throws Exception {
        JsonNode feed = objectMapper.readTree(mvc.perform(get("/api/v1/sync/pull?cursor=0&limit=500").header("Authorization", token))
                .andReturn().getResponse().getContentAsString());
        JsonNode last = null;
        for (JsonNode c : feed.get("changes")) if (c.get("entityId").asText().equals(id.toString())) last = c;
        return last.get("payload");
    }

    @Test
    void isoUtcTimestampsAsTheAppSendsThemAreAccepted() throws Exception {
        String token = guest();
        // What SyncEngine.epochMillisToIsoUtc produces: millisecond precision, and whole seconds.
        for (String ts : List.of("2026-12-18T08:47:33.123Z", "2026-12-18T08:47:33Z")) {
            JsonNode res = push(token, List.of(item("task", ts, Map.of("id", UUID.randomUUID().toString(), "title", "T"))));
            assertThat(res.get("accepted")).hasSize(1);
        }
    }

    @Test
    void legacyEpochMillisStringIsStillAcceptedButNotTrustedAsATime() throws Exception {
        // App versions before AUD-003 sent "1797583653123"; Jackson reads digits as epoch seconds
        // (year 58933). The change is still applied, but the time is dropped instead of being trusted.
        String token = guest();
        JsonNode res = push(token, List.of(item("task", "1797583653123", Map.of("id", UUID.randomUUID().toString(), "title", "T"))));
        assertThat(res.get("accepted")).hasSize(1);
        java.time.Instant parsed = objectMapper.readValue("\"1797583653123\"", java.time.Instant.class);
        assertThat(parsed.getEpochSecond()).isEqualTo(1_797_583_653_123L);
        java.time.Instant now = java.time.Instant.parse("2026-12-18T09:00:00Z");
        assertThat(uz.mylive.planner.sync.application.SyncService.plausibleClientTime(parsed, now)).isNull();
        assertThat(uz.mylive.planner.sync.application.SyncService.plausibleClientTime(null, now)).isNull();
        java.time.Instant iso = java.time.Instant.parse("2026-12-18T08:47:33.123Z");
        assertThat(uz.mylive.planner.sync.application.SyncService.plausibleClientTime(iso, now)).isEqualTo(iso);
    }

    @Test
    void habitCheckinsGoThroughSync() throws Exception {
        String token = guest();
        UUID id = UUID.randomUUID();
        String ts = "2026-12-18T08:00:00Z";
        assertThat(push(token, List.of(item("habit", ts, Map.of("id", id.toString(), "title", "Read")))).get("accepted")).hasSize(1);

        // Two days in a row: streak 2, last done day 2026-12-18.
        push(token, List.of(
                item("habit", ts, Map.of("id", id.toString(), "checkinDate", "2026-12-17", "checkinDone", true)),
                item("habit", ts, Map.of("id", id.toString(), "checkinDate", "2026-12-18", "checkinDone", true))));
        Habit h = habitRepo.findById(id).orElseThrow();
        assertThat(h.getTitle()).isEqualTo("Read"); // a check-in does not touch the other fields
        JsonNode payload = lastHabitInFeed(token, id);
        assertThat(payload.get("lastDoneDate").asText()).isEqualTo("2026-12-18");
        assertThat(payload.get("streakBest").asInt()).isEqualTo(2);

        // Taking today's mark back, then setting it again, reuses the same day's row.
        push(token, List.of(item("habit", ts, Map.of("id", id.toString(), "checkinDate", "2026-12-18", "checkinDone", false))));
        assertThat(lastHabitInFeed(token, id).get("lastDoneDate").asText()).isEqualTo("2026-12-17");
        JsonNode again = push(token, List.of(item("habit", ts, Map.of("id", id.toString(), "checkinDate", "2026-12-18", "checkinDone", true))));
        assertThat(again.get("accepted")).hasSize(1);
        assertThat(lastHabitInFeed(token, id).get("lastDoneDate").asText()).isEqualTo("2026-12-18");

        // A bad date is refused for that change only.
        JsonNode bad = push(token, List.of(item("habit", ts, Map.of("id", id.toString(), "checkinDate", "yesterday"))));
        assertThat(bad.get("rejected").get(0).get("reason").asText()).isEqualTo("INVALID_FIELD");
    }
}
