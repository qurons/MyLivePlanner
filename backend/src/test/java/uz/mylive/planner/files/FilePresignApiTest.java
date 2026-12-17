package uz.mylive.planner.files;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.storage.minio-endpoint=https://files.example.test",
        "app.storage.minio-bucket=media",
        "app.storage.minio-access-key=test-access",
        "app.storage.minio-secret-key=test-secret"
})
class FilePresignApiTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper om;
    private MockMvc mvc;
    private String token;

    @BeforeEach
    void setup() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        token = "Bearer " + om.readTree(mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr("10.66.0.1"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("accessToken").asString();
    }

    private org.springframework.test.web.servlet.ResultActions presign(Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/v1/files/presign").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(body)));
    }

    @Test
    void returnsASignedPutUrlUnderTheCallersPrefix() throws Exception {
        JsonNode res = om.readTree(presign(Map.of("purpose", "avatar", "contentType", "image/png", "sizeBytes", 2048))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String userId = res.get("objectKey").asString().split("/")[0];
        assertThat(res.get("objectKey").asString()).startsWith(userId + "/avatar/").endsWith(".png");
        assertThat(res.get("uploadUrl").asString())
                .startsWith("https://files.example.test/media/" + userId + "/avatar/")
                .contains("X-Amz-Signature=", "X-Amz-SignedHeaders=content-length%3Bcontent-type%3Bhost", "X-Amz-Expires=600");
        assertThat(res.get("method").asString()).isEqualTo("PUT");
        assertThat(res.get("requiredHeaders").get("Content-Length").asString()).isEqualTo("2048");
    }

    @Test
    void refusesUnknownPurposeTypeAndOversizedFiles() throws Exception {
        presign(Map.of("purpose", "../other", "contentType", "image/png", "sizeBytes", 10)).andExpect(status().isBadRequest());
        presign(Map.of("purpose", "avatar", "contentType", "text/html", "sizeBytes", 10)).andExpect(status().isBadRequest());
        presign(Map.of("purpose", "avatar", "contentType", "image/png", "sizeBytes", 50L * 1024 * 1024)).andExpect(status().isBadRequest());
        presign(Map.of("purpose", "avatar", "contentType", "image/png", "sizeBytes", 0)).andExpect(status().isBadRequest());
    }
}
