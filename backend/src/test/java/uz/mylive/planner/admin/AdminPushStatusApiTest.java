package uz.mylive.planner.admin;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.admin.domain.AdminUser;
import uz.mylive.planner.admin.infrastructure.AdminRoleRepository;
import uz.mylive.planner.admin.infrastructure.AdminUserRepository;
import uz.mylive.planner.admin.security.Totp;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static uz.mylive.planner.admin.AdminTestLogin.CSRF;

@SpringBootTest
@ActiveProfiles("test")
class AdminPushStatusApiTest {

    private static final String PASSWORD = "push-test-password-1234";
    private static final String URL = "/api/admin/v1/push/users";

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper om;
    @Autowired private AdminUserRepository adminRepo;
    @Autowired private AdminRoleRepository roleRepo;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbc;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private Cookie session(String role) throws Exception {
        AdminUser a = new AdminUser();
        String email = role.toLowerCase() + "-" + UUID.randomUUID() + "@example.test";
        a.setEmail(email);
        a.setFullName(role);
        a.setPasswordHash(passwordEncoder.encode(PASSWORD));
        a.setRoleId(roleRepo.findByCode(role).orElseThrow().getId());
        a.setActive(true);
        adminRepo.save(a);
        return enroll(email);
    }

    /**
     * Same flow as {@link AdminTestLogin#enroll}, but from a unique client address so these sign-ins
     * do not use up the per-IP admin login rate limit shared with the other admin tests in the context.
     */
    private Cookie enroll(String email) throws Exception {
        String ip = "10.77." + (int) (Math.random() * 250) + "." + (int) (Math.random() * 250);
        RequestPostProcessor from = r -> { r.setRemoteAddr(ip); return r; };
        Cookie pre = mvc.perform(post("/api/admin/v1/auth/login").with(from).header(CSRF, "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie("mlp_admin");
        String setup = mvc.perform(post("/api/admin/v1/auth/mfa/setup").with(from).cookie(pre).header(CSRF, "1"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String secret = om.readTree(setup).get("secret").asString();
        String code = Totp.code(secret, Totp.step(Instant.now()));
        return mvc.perform(post("/api/admin/v1/auth/mfa/enable").with(from).cookie(pre).header(CSRF, "1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie("mlp_admin");
    }

    private UUID user(String email) {
        UUID id = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO users (id, email, auth_provider, status, plan, created_at, updated_at, version) "
                + "VALUES (?, ?, 'GOOGLE', 'ACTIVE', 'FREE', ?, ?, 0)", id, email, now, now);
        return id;
    }

    private void device(UUID userId, String platform, String token, Instant lastSeen, boolean deleted) {
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO user_devices (id, user_id, platform, fcm_token, last_seen_at, created_at, updated_at, "
                        + "deleted_at, version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)",
                UUID.randomUUID(), userId, platform, token, Timestamp.from(lastSeen), now, now,
                deleted ? now : null);
    }

    private void job(UUID userId, String status, Instant sendAt) {
        jdbc.update("INSERT INTO notification_jobs (id, user_id, type, payload, send_at, status, created_at) "
                        + "VALUES (?, ?, 'TASK_REMINDER', '{}', ?, ?, ?)",
                UUID.randomUUID(), userId, Timestamp.from(sendAt), status, Timestamp.from(Instant.now()));
    }

    private JsonNode find(JsonNode arr, UUID id) {
        for (JsonNode n : arr) if (n.get("userId").asString().equals(id.toString())) return n;
        return null;
    }

    @Test
    void reportsPerUserPushStatusWithoutTokens() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();
        String secretToken = "fcm-secret-token-" + tag;

        UUID alice = user("alice-" + tag + "@push.test");
        device(alice, "ANDROID", secretToken, now.minus(Duration.ofHours(2)), false);
        device(alice, "IOS", null, now.minus(Duration.ofHours(1)), false);
        device(alice, "WEB", "deleted-token-" + tag, now, true); // deleted: ignored
        job(alice, "SENT", now.minus(Duration.ofDays(1)));
        job(alice, "SENT", now.minus(Duration.ofDays(2)));
        job(alice, "FAILED", now.minus(Duration.ofMinutes(10)));
        job(alice, "SENT", now.minus(Duration.ofDays(10))); // outside 7 days
        job(alice, "PENDING", now.plus(Duration.ofDays(1))); // future: not the last push

        UUID bob = user("bob-" + tag + "@push.test");
        job(bob, "SENT", now.minus(Duration.ofMinutes(1)));

        UUID carol = user("carol-" + tag + "@push.test");
        device(carol, "IOS", "carol-token-" + tag, now, false);

        UUID nobody = user("nobody-" + tag + "@push.test"); // no devices, no jobs

        Cookie support = session("SUPPORT");
        String body = mvc.perform(get(URL).param("q", tag).cookie(support))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain(secretToken).doesNotContain("carol-token").doesNotContain("fcm");
        JsonNode arr = om.readTree(body);
        assertThat(arr.size()).isEqualTo(3);
        // Ordered by lastPushAt desc, nulls last.
        assertThat(arr.get(0).get("userId").asString()).isEqualTo(bob.toString());
        assertThat(arr.get(1).get("userId").asString()).isEqualTo(alice.toString());
        assertThat(arr.get(2).get("userId").asString()).isEqualTo(carol.toString());
        assertThat(find(arr, nobody)).isNull();

        JsonNode a = find(arr, alice);
        assertThat(a.get("email").asString()).isEqualTo("alice-" + tag + "@push.test");
        assertThat(a.get("devices").asInt()).isEqualTo(2);
        assertThat(a.get("devicesWithToken").asInt()).isEqualTo(1);
        assertThat(a.get("platforms").toString()).isEqualTo("[\"ANDROID\",\"IOS\"]");
        assertThat(Instant.parse(a.get("lastSeenAt").asString()))
                .isCloseTo(now.minus(Duration.ofHours(1)), org.assertj.core.api.Assertions.within(1, java.time.temporal.ChronoUnit.SECONDS));
        assertThat(a.get("lastPushStatus").asString()).isEqualTo("FAILED");
        assertThat(a.get("sentLast7d").asInt()).isEqualTo(2);
        assertThat(a.get("failedLast7d").asInt()).isEqualTo(1);

        JsonNode b = find(arr, bob);
        assertThat(b.get("devices").asInt()).isZero();
        assertThat(b.get("platforms").size()).isZero();
        assertThat(b.get("lastSeenAt").isNull()).isTrue();
        assertThat(b.get("lastPushStatus").asString()).isEqualTo("SENT");
        assertThat(b.get("sentLast7d").asInt()).isEqualTo(1);

        JsonNode c = find(arr, carol);
        assertThat(c.get("lastPushStatus").isNull()).isTrue();
        assertThat(c.get("lastPushAt").isNull()).isTrue();
        assertThat(c.get("devicesWithToken").asInt()).isEqualTo(1);

        // q narrows by email substring; limit caps the result.
        JsonNode onlyBob = om.readTree(mvc.perform(get(URL).param("q", "BOB-" + tag).cookie(support))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(onlyBob.size()).isEqualTo(1);
        assertThat(onlyBob.get(0).get("userId").asString()).isEqualTo(bob.toString());
        JsonNode one = om.readTree(mvc.perform(get(URL).param("q", tag).param("limit", "1").cookie(support))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(one.size()).isEqualTo(1);
    }

    @Test
    void validatesLimit() throws Exception {
        Cookie support = session("SUPPORT");
        mvc.perform(get(URL).param("limit", "0").cookie(support)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("limit", "201").cookie(support)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("limit", "abc").cookie(support)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("limit", "200").cookie(support)).andExpect(status().isOk());
        mvc.perform(get(URL).cookie(support)).andExpect(status().isOk());
    }

    @Test
    void requiresUsersReadPermission() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(get(URL).cookie(session("CONTENT"))).andExpect(status().isForbidden());
        mvc.perform(get(URL).cookie(session("BILLING"))).andExpect(status().isOk());
    }
}
