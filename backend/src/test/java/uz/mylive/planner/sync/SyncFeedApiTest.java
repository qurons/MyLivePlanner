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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class SyncFeedApiTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private String guest() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr("10.88.0.1"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(body).get("accessToken").asText();
    }

    private JsonNode pull(String token, long cursor) throws Exception {
        return objectMapper.readTree(mvc.perform(get("/api/v1/sync/pull?cursor=" + cursor + "&limit=500")
                .header("Authorization", token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void restWritesReachTheChangeFeedWithFullState() throws Exception {
        String token = guest();
        String goalId = objectMapper.readTree(mvc.perform(post("/api/v1/goals").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Run a marathon\",\"level\":\"YEARLY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
        String taskId = objectMapper.readTree(mvc.perform(post("/api/v1/tasks").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Buy shoes\",\"goalId\":\"" + goalId + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();

        JsonNode feed = pull(token, 0);
        JsonNode goal = null;
        JsonNode task = null;
        for (JsonNode c : feed.get("changes")) {
            if (c.get("entityId").asText().equals(goalId)) goal = c;
            if (c.get("entityId").asText().equals(taskId)) task = c;
        }
        assertThat(goal).isNotNull();
        assertThat(goal.get("entity").asText()).isEqualTo("goal");
        assertThat(goal.get("payload").get("title").asText()).isEqualTo("Run a marathon");
        assertThat(task.get("payload").get("goalId").asText()).isEqualTo(goalId);
        assertThat(task.get("payload").get("status").asText()).isEqualTo("TODO");

        long cursor = feed.get("nextCursor").asLong();
        mvc.perform(delete("/api/v1/tasks/" + taskId).header("Authorization", token)).andExpect(status().is2xxSuccessful());
        JsonNode after = pull(token, cursor);
        boolean deleted = false;
        for (JsonNode c : after.get("changes")) {
            if (c.get("entityId").asText().equals(taskId) && c.get("op").asText().equals("DELETE")) deleted = true;
        }
        assertThat(deleted).isTrue();
    }

    @Test
    void pushRejectsUnknownEntitiesOpsAndIdsWithoutStoringThem() throws Exception {
        String token = guest();
        String body = """
                {"deviceId":"%s","changes":[
                  {"changeId":"%s","entity":"admin_users","op":"UPSERT","data":{"id":"%s"}},
                  {"changeId":"%s","entity":"task","op":"DROP","data":{"id":"%s"}},
                  {"changeId":"%s","entity":"task","op":"UPSERT","data":{"id":"not-a-uuid"}},
                  {"changeId":"%s","entity":"task","op":"UPSERT","data":{"id":"%s","title":"ok"}}
                ]}""".formatted(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        mvc.perform(post("/api/v1/sync/push").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted.length()").value(1))
                .andExpect(jsonPath("$.rejected[0].reason").value("UNKNOWN_ENTITY"))
                .andExpect(jsonPath("$.rejected[1].reason").value("UNKNOWN_OP"))
                .andExpect(jsonPath("$.rejected[2].reason").value("MISSING_ENTITY_ID"));
        assertThat(pull(token, 0).get("changes")).hasSize(1);
    }
}
