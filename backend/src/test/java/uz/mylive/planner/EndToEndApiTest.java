package uz.mylive.planner;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.identity.infrastructure.OtpService;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class EndToEndApiTest {

    @Autowired
    private WebApplicationContext wac;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OtpService otpService;

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(wac)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    void fullMvpFlowAuthPlanningFinanceAiAndSync() throws Exception {
        String phone = "+998901234567";
        String otpCode = otpService.requestOtp(phone);

        MvcResult authRes = mockMvc.perform(post("/api/v1/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phone":"%s","code":"%s","platform":"ANDROID","deviceName":"Pixel 8"}
                                """.formatted(phone, otpCode)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();

        JsonNode authJson = objectMapper.readTree(authRes.getResponse().getContentAsString());
        String accessToken = authJson.get("accessToken").asString();
        String refreshToken = authJson.get("refreshToken").asString();

        // 1. Default 8 life areas initialized automatically
        mockMvc.perform(get("/api/v1/me/life-areas")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8));

        // 2. Create parent goal & task -> complete task -> parent progress updates to 100%
        MvcResult goalRes = mockMvc.perform(post("/api/v1/goals")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"level":"YEARLY","title":"IELTS 7.5 olish","metricType":"PERCENT","startValue":0,"targetValue":100}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String goalId = objectMapper.readTree(goalRes.getResponse().getContentAsString()).get("id").asString();

        MvcResult taskRes = mockMvc.perform(post("/api/v1/tasks")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goalId":"%s","title":"Listening mock test","durationMin":45,"quadrant":"Q2","bigRock":true}
                                """.formatted(goalId)))
                .andExpect(status().isCreated())
                .andReturn();
        String taskId = objectMapper.readTree(taskRes.getResponse().getContentAsString()).get("id").asString();

        mockMvc.perform(post("/api/v1/tasks/" + taskId + "/complete")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"energyImpact":1,"engagement":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        mockMvc.perform(get("/api/v1/goals/" + goalId + "/tree")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.goal.progress").value(100.0));

        // 3. Finance account + transaction
        MvcResult accRes = mockMvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"CASH","name":"Hamyon","currency":"UZS","openingBalance":500000}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String accId = objectMapper.readTree(accRes.getResponse().getContentAsString()).get("id").asString();

        mockMvc.perform(post("/api/v1/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":"%s","type":"EXPENSE","amount":45000,"currency":"UZS","note":"Tushlik"}
                                """.formatted(accId)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/finance/summary?period=MONTH")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalExpense").value(45000.0))
                .andExpect(jsonPath("$.totalBalance").value(455000.0));

        // 4. AI Natural Language Parse -> PENDING suggestion -> Accept creates transaction
        MvcResult parseRes = mockMvc.perform(post("/api/v1/ai/parse")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"taksi 25 ming"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.type").value("TRANSACTION"))
                .andReturn();
        String suggestionId = objectMapper.readTree(parseRes.getResponse().getContentAsString()).get("id").asString();

        mockMvc.perform(post("/api/v1/ai/suggestions/" + suggestionId + "/accept")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // 5. Offline Sync Push (idempotent) + Pull
        UUID changeId = UUID.randomUUID();
        UUID entityId = UUID.randomUUID();
        String pushPayload = """
                {
                  "deviceId":"%s",
                  "changes":[{
                    "changeId":"%s",
                    "entity":"task",
                    "op":"UPSERT",
                    "clientUpdatedAt":"2026-11-23T08:15:02Z",
                    "data":{"id":"%s","title":"Offline vazifa"}
                  }]
                }
                """.formatted(UUID.randomUUID(), changeId, entityId);

        mockMvc.perform(post("/api/v1/sync/push")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pushPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted[0]").value(changeId.toString()));

        // Goals and tasks created through REST above are in the feed too; find the pushed change's position.
        JsonNode firstPull = objectMapper.readTree(mockMvc.perform(get("/api/v1/sync/pull?cursor=0&limit=500")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changes[?(@.entityId == '%s')]".formatted(entityId)).value(org.hamcrest.Matchers.hasSize(1)))
                .andReturn().getResponse().getContentAsString());
        long pushedSeq = 0;
        for (JsonNode c : firstPull.get("changes")) {
            if (c.get("entityId").asString().equals(entityId.toString())) {
                pushedSeq = c.get("serverSeq").asLong();
            }
        }

        // 5b. Sync idempotency & DELETE_WINS conflict resolution
        mockMvc.perform(post("/api/v1/sync/push")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pushPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted[0]").value(changeId.toString()));

        UUID deleteChangeId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/sync/push")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "deviceId":"%s",
                                  "changes":[{
                                    "changeId":"%s",
                                    "entity":"task",
                                    "op":"DELETE",
                                    "clientUpdatedAt":"2026-11-23T08:16:00Z",
                                    "data":{"id":"%s"}
                                  }]
                                }
                                """.formatted(UUID.randomUUID(), deleteChangeId, entityId)))
                .andExpect(status().isOk());

        UUID staleEditChangeId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/sync/push")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "deviceId":"%s",
                                  "changes":[{
                                    "changeId":"%s",
                                    "entity":"task",
                                    "op":"UPSERT",
                                    "clientUpdatedAt":"2026-11-23T08:15:30Z",
                                    "data":{"id":"%s","title":"Stale offline edit"}
                                  }]
                                }
                                """.formatted(UUID.randomUUID(), staleEditChangeId, entityId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted[0]").value(staleEditChangeId.toString()));

        // After the pushed change the feed carries only tombstones: the delete, then the tombstone
        // re-published when the stale edit lost (DELETE_WINS, ADR-0001). The edit never resurrects the task.
        mockMvc.perform(get("/api/v1/sync/pull?cursor=" + pushedSeq + "&limit=50")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changes.length()").value(2))
                .andExpect(jsonPath("$.changes[*].op").value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("DELETE"))));

        // 6. Refresh token rotation & replay detection
        MvcResult refreshRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isOk())
                .andReturn();
        String rotatedRefresh = objectMapper.readTree(refreshRes.getResponse().getContentAsString())
                .get("refreshToken").asString();
        assertThat(rotatedRefresh).isNotEqualTo(refreshToken);

        // Replaying old refresh token revokes the family
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"%s"}
                                """.formatted(refreshToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_REUSE_DETECTED"));

        // 7. Milestones, Debts partial pay, and Book-method AI endpoints
        MvcResult msRes = mockMvc.perform(post("/api/v1/goals/" + goalId + "/milestones")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"6.5 band test","dueDate":"2027-02-01"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String msId = objectMapper.readTree(msRes.getResponse().getContentAsString()).get("id").asString();
        mockMvc.perform(post("/api/v1/milestones/" + msId + "/complete")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doneAt").isNotEmpty());

        MvcResult debtRes = mockMvc.perform(post("/api/v1/debts")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"counterparty":"Jasur","direction":"LENT","amount":200000,"currency":"UZS"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String debtId = objectMapper.readTree(debtRes.getResponse().getContentAsString()).get("id").asString();
        mockMvc.perform(post("/api/v1/debts/" + debtId + "/pay")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":50000}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIAL"));

        mockMvc.perform(post("/api/v1/ai/habits/design")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goal":"Ingliz tili oʻrganish","time":"07:30","place":"ish stoli"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("HABIT"));

        // 8. Admin login, dashboard metrics, grant premium & audit log verification
        MvcResult adminAuth = mockMvc.perform(post("/api/admin/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.local","password":"test-admin-password-123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminAuth.getResponse().getContentAsString()).get("accessToken").asString();

        mockMvc.perform(get("/api/admin/v1/dashboard/metrics")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeUsers").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        String userId = authJson.get("userId").asString();
        mockMvc.perform(post("/api/admin/v1/users/" + userId + "/premium")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"days":30,"reason":"Beta test bonus"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("PREMIUM"));

        mockMvc.perform(get("/api/admin/v1/audit-logs")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}
