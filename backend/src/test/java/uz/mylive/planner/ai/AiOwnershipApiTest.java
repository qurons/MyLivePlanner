package uz.mylive.planner.ai;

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
import uz.mylive.planner.ai.infrastructure.AiMessageRepository;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Another user's AI conversation or message must be unreachable (IDOR). */
@SpringBootTest
@ActiveProfiles("test")
class AiOwnershipApiTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AiMessageRepository messageRepo;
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

    private JsonNode chat(String token, String conversationId) throws Exception {
        String conv = conversationId == null ? "null" : "\"" + conversationId + "\"";
        String body = mvc.perform(post("/api/v1/ai/chat").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conversationId\":" + conv + ",\"message\":\"Salom\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    @Test
    void otherUsersConversationAndMessagesAreNotReachable() throws Exception {
        String alice = guestToken();
        String mallory = guestToken();
        JsonNode aliceChat = chat(alice, null);
        String conversationId = aliceChat.get("conversationId").asText();
        String messageId = aliceChat.get("messageId").asText();
        int before = messageRepo.findAllByConversationIdOrderByCreatedAtAsc(UUID.fromString(conversationId)).size();

        mvc.perform(post("/api/v1/ai/chat").header("Authorization", mallory)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conversationId\":\"" + conversationId + "\",\"message\":\"inject\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/ai/messages/" + messageId + "/feedback").header("Authorization", mallory)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":-1}"))
                .andExpect(status().isNotFound());
        assertThat(messageRepo.findById(UUID.fromString(messageId)).orElseThrow().getFeedback()).isNull();
        assertThat(messageRepo.findAllByConversationIdOrderByCreatedAtAsc(UUID.fromString(conversationId))).hasSize(before);

        // The owner can still continue the conversation and rate the reply.
        chat(alice, conversationId);
        mvc.perform(post("/api/v1/ai/messages/" + messageId + "/feedback").header("Authorization", alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":1}"))
                .andExpect(status().isOk());
    }
}
