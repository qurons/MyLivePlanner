package uz.mylive.planner.admin;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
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

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static uz.mylive.planner.admin.AdminTestLogin.CSRF;

@SpringBootTest
@ActiveProfiles("test")
class AdminAiCostApiTest {

    private static final String PASSWORD = "ai-cost-test-password-1234";
    private static final String URL = "/api/admin/v1/ai/costs/users";
    private static final String CLIENT_IP = "198.51.100.77"; // TEST-NET-2, used only by this class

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
        String email = role.toLowerCase() + "-cost-" + UUID.randomUUID() + "@example.test";
        a.setEmail(email);
        a.setFullName(role);
        a.setPasswordHash(passwordEncoder.encode(PASSWORD));
        a.setRoleId(roleRepo.findByCode(role).orElseThrow().getId());
        a.setActive(true);
        adminRepo.save(a);
        return enroll(email);
    }

    /**
     * Same flow as {@link AdminTestLogin#enroll}, but from this test's own client address so its
     * sign-ins do not use up the per-IP login budget that other admin tests share (127.0.0.1).
     */
    private Cookie enroll(String email) throws Exception {
        RequestPostProcessor fromTestIp = r -> {
            r.setRemoteAddr(CLIENT_IP);
            return r;
        };
        Cookie pre = mvc.perform(post("/api/admin/v1/auth/login").with(fromTestIp).header(CSRF, "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie("mlp_admin");
        String setup = mvc.perform(post("/api/admin/v1/auth/mfa/setup").with(fromTestIp).cookie(pre).header(CSRF, "1"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String code = Totp.code(om.readTree(setup).get("secret").asString(), Totp.step(Instant.now()));
        return mvc.perform(post("/api/admin/v1/auth/mfa/enable").with(fromTestIp).cookie(pre).header(CSRF, "1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie("mlp_admin");
    }

    private UUID newUser(String email) {
        UUID id = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO users (id, email, auth_provider, status, plan, created_at, updated_at, version) "
                + "VALUES (?, ?, 'PHONE_OTP', 'ACTIVE', 'FREE', ?, ?, 0)", id, email, now, now);
        return id;
    }

    private void usage(UUID userId, int in, int out, String cost, String outcome, Instant at) {
        jdbc.update("INSERT INTO ai_usage (id, user_id, feature, provider, model, tokens_in, tokens_out, cost_usd, "
                        + "latency_ms, outcome, created_at) VALUES (?, ?, 'CHAT', 'test', 'test-model', ?, ?, ?, 10, ?, ?)",
                UUID.randomUUID(), userId, in, out, new BigDecimal(cost), outcome, Timestamp.from(at));
    }

    private Map<String, JsonNode> byUser(JsonNode arr) {
        Map<String, JsonNode> m = new HashMap<>();
        arr.forEach(n -> m.put(n.get("userId").asString(), n));
        return m;
    }

    @Test
    void aggregatesPerUserSortedByCostWithinTheWindow() throws Exception {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        UUID heavy = newUser("heavy-" + UUID.randomUUID() + "@example.test");
        UUID light = newUser("light-" + UUID.randomUUID() + "@example.test");
        UUID old = newUser(null);

        Instant heavyLast = now.minus(Duration.ofHours(1));
        usage(heavy, 1000, 2000, "900.500000", "SUCCESS", now.minus(Duration.ofDays(2)));
        usage(heavy, 500, 100, "100.250000", "ERROR", heavyLast);
        usage(heavy, 10, 0, "0.000001", "RATE_LIMITED", now.minus(Duration.ofDays(5)));
        // Outside a 7-day window but inside 30 days.
        usage(heavy, 1, 1, "5000.000000", "SUCCESS", now.minus(Duration.ofDays(10)));

        usage(light, 10, 20, "500.000000", "SUCCESS", now.minus(Duration.ofDays(1)));

        // Only older than 7 days.
        usage(old, 7, 7, "800.000000", "SUCCESS", now.minus(Duration.ofDays(20)));

        Cookie analyst = session("ANALYST");
        JsonNode week = om.readTree(mvc.perform(get(URL).param("days", "7").param("limit", "200").cookie(analyst))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(week.isArray()).isTrue();
        Map<String, JsonNode> rows = byUser(week);

        JsonNode h = rows.get(heavy.toString());
        assertThat(h).isNotNull();
        assertThat(h.get("email").asString()).startsWith("heavy-");
        assertThat(h.get("requests").asLong()).isEqualTo(3);
        assertThat(h.get("tokensIn").asLong()).isEqualTo(1510);
        assertThat(h.get("tokensOut").asLong()).isEqualTo(2100);
        assertThat(h.get("costUsd").decimalValue()).isEqualByComparingTo("1000.750001");
        assertThat(h.get("failed").asLong()).isEqualTo(2);
        assertThat(Instant.parse(h.get("lastUsedAt").asString())).isEqualTo(heavyLast);

        JsonNode l = rows.get(light.toString());
        assertThat(l.get("requests").asLong()).isEqualTo(1);
        assertThat(l.get("failed").asLong()).isZero();
        assertThat(rows).doesNotContainKey(old.toString());

        // Sorted by cost descending across the whole response.
        List<BigDecimal> costs = new ArrayList<>();
        week.forEach(n -> costs.add(n.get("costUsd").decimalValue()));
        for (int i = 1; i < costs.size(); i++) {
            assertThat(costs.get(i - 1)).isGreaterThanOrEqualTo(costs.get(i));
        }
        List<String> order = new ArrayList<>();
        week.forEach(n -> order.add(n.get("userId").asString()));
        assertThat(order.indexOf(heavy.toString())).isLessThan(order.indexOf(light.toString()));

        // Default window (30 days) includes the older rows; a user without an email comes back as null.
        Map<String, JsonNode> month = byUser(om.readTree(mvc.perform(get(URL).param("limit", "200").cookie(analyst))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()));
        assertThat(month.get(heavy.toString()).get("requests").asLong()).isEqualTo(4);
        assertThat(month.get(heavy.toString()).get("costUsd").decimalValue()).isEqualByComparingTo("6000.750001");
        JsonNode o = month.get(old.toString());
        assertThat(o).isNotNull();
        assertThat(o.get("email") == null || o.get("email").isNull()).isTrue();

        // Limit caps the number of rows.
        JsonNode one = om.readTree(mvc.perform(get(URL).param("limit", "1").cookie(analyst))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(one.size()).isEqualTo(1);
    }

    @Test
    void rejectsOutOfRangeParameters() throws Exception {
        Cookie admin = session("SUPER_ADMIN");
        mvc.perform(get(URL).param("days", "0").cookie(admin)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("days", "366").cookie(admin)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("limit", "0").cookie(admin)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("limit", "201").cookie(admin)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("days", "abc").cookie(admin)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("days", "365").param("limit", "200").cookie(admin)).andExpect(status().isOk());
    }

    @Test
    void requiresAiReadPermission() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        Cookie support = session("SUPPORT");
        mvc.perform(get(URL).cookie(support)).andExpect(status().isForbidden());
        Cookie billing = session("BILLING");
        mvc.perform(get(URL).cookie(billing)).andExpect(status().isForbidden());
        Cookie content = session("CONTENT");
        mvc.perform(get(URL).cookie(content)).andExpect(status().isOk());
    }
}
