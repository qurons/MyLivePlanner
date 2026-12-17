package uz.mylive.planner.shared;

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
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A user cannot attach their data to another user's goals, accounts, categories or sync ids. */
@SpringBootTest
@ActiveProfiles("test")
class CrossUserReferenceApiTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper om;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private String guest(String ip) throws Exception {
        return "Bearer " + om.readTree(mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr(ip); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("accessToken").asString();
    }

    private String create(String token, String path, Object body) throws Exception {
        return om.readTree(mvc.perform(post(path).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(body)))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString()).get("id").asString();
    }

    private int code(String token, String path, Object body) throws Exception {
        return mvc.perform(post(path).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(body))).andReturn().getResponse().getStatus();
    }

    @Test
    void foreignGoalAccountAndCategoryIdsAreRefused() throws Exception {
        String alice = guest("10.44.0.1");
        String bob = guest("10.44.0.2");
        String aliceGoal = create(alice, "/api/v1/goals", Map.of("title", "Alice goal", "level", "YEARLY"));
        String aliceAccount = create(alice, "/api/v1/accounts", Map.of("name", "Alice cash"));
        String aliceCategory = create(alice, "/api/v1/categories", Map.of("type", "EXPENSE", "name", "Alice only"));
        String bobAccount = create(bob, "/api/v1/accounts", Map.of("name", "Bob cash"));

        assertThat(code(bob, "/api/v1/goals", Map.of("title", "x", "level", "YEARLY", "parentId", aliceGoal))).isEqualTo(400);
        assertThat(code(bob, "/api/v1/tasks", Map.of("title", "x", "goalId", aliceGoal))).isEqualTo(400);
        assertThat(code(bob, "/api/v1/habits", Map.of("title", "x", "goalId", aliceGoal))).isEqualTo(400);
        assertThat(code(bob, "/api/v1/transactions", Map.of("accountId", bobAccount, "type", "EXPENSE",
                "amount", 5, "categoryId", aliceCategory))).isEqualTo(400);
        assertThat(code(bob, "/api/v1/transactions", Map.of("accountId", bobAccount, "type", "TRANSFER",
                "amount", 5, "transferAccountId", aliceAccount))).isEqualTo(400);
        assertThat(code(bob, "/api/v1/transactions", Map.of("accountId", bobAccount, "type", "EXPENSE",
                "amount", 5, "goalId", aliceGoal))).isEqualTo(400);

        // The owner can still use their own ids.
        assertThat(code(alice, "/api/v1/tasks", Map.of("title", "mine", "goalId", aliceGoal))).isEqualTo(201);
    }

    @Test
    void aChangeIdUsedByAnotherAccountIsNotSilentlyAccepted() throws Exception {
        String alice = guest("10.44.0.3");
        String bob = guest("10.44.0.4");
        String changeId = UUID.randomUUID().toString();
        Map<String, Object> aliceChange = Map.of("changeId", changeId, "entity", "task", "op", "UPSERT",
                "data", Map.of("id", UUID.randomUUID().toString(), "title", "Alice"));
        Map<String, Object> bobChange = Map.of("changeId", changeId, "entity", "task", "op", "UPSERT",
                "data", Map.of("id", UUID.randomUUID().toString(), "title", "Bob"));
        mvc.perform(post("/api/v1/sync/push").header("Authorization", alice).contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(Map.of("changes", List.of(aliceChange))))).andExpect(status().isOk());
        String res = mvc.perform(post("/api/v1/sync/push").header("Authorization", bob).contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(Map.of("changes", List.of(bobChange))))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(res).contains("DUPLICATE_CHANGE_ID");
    }
}
