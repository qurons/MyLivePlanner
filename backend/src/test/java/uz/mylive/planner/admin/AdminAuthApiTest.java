package uz.mylive.planner.admin;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.admin.domain.AdminUser;
import uz.mylive.planner.admin.infrastructure.AdminRoleRepository;
import uz.mylive.planner.admin.infrastructure.AdminUserRepository;
import uz.mylive.planner.admin.security.Totp;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AdminAuthApiTest {

    private static final String PASSWORD = "admin-auth-test-password-1";

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper om;
    @Autowired private AdminUserRepository adminRepo;
    @Autowired private AdminRoleRepository roleRepo;
    @Autowired private PasswordEncoder encoder;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private String newAdmin() {
        AdminUser a = new AdminUser();
        String email = "auth-" + UUID.randomUUID() + "@test.local";
        a.setEmail(email);
        a.setFullName("Auth Test");
        a.setPasswordHash(encoder.encode(PASSWORD));
        a.setRoleId(roleRepo.findAll().getFirst().getId());
        adminRepo.save(a);
        return email;
    }

    private MvcResult login(String email, String password, String code) throws Exception {
        String body = om.writeValueAsString(code == null
                ? java.util.Map.of("email", email, "password", password)
                : java.util.Map.of("email", email, "password", password, "totpCode", code));
        return mvc.perform(post("/api/admin/v1/auth/login").header(AdminTestLogin.CSRF, "1")
                .with(r -> { r.setRemoteAddr("203.0.113." + (int) (Math.random() * 200)); return r; })
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }

    @Test
    void sessionIsAnHttpOnlyStrictCookieAndNotATokenInTheBody() throws Exception {
        MvcResult res = login(newAdmin(), PASSWORD, null);
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        String setCookie = res.getResponse().getHeader("Set-Cookie");
        assertThat(setCookie).contains("mlp_admin=").contains("HttpOnly").contains("SameSite=Strict").contains("Path=/api/admin");
        assertThat(res.getResponse().getContentAsString()).doesNotContain("accessToken");
    }

    @Test
    void withoutMfaOnlyEnrollmentIsAllowed() throws Exception {
        String email = newAdmin();
        Cookie pre = AdminTestLogin.passwordSession(mvc, email, PASSWORD);
        mvc.perform(get("/api/admin/v1/auth/me").cookie(pre))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaEnabled").value(false))
                .andExpect(jsonPath("$.mfaPassed").value(false));
        mvc.perform(get("/api/admin/v1/dashboard/metrics").cookie(pre)).andExpect(status().isForbidden());
    }

    @Test
    void enrolledAdminNeedsAValidSingleUseCode() throws Exception {
        String email = newAdmin();
        AdminTestLogin.Enrolled enrolled = AdminTestLogin.enroll(mvc, om, email, PASSWORD);
        mvc.perform(get("/api/admin/v1/dashboard/metrics").cookie(enrolled.session())).andExpect(status().isOk());

        // Password alone is no longer enough.
        MvcResult noCode = login(email, PASSWORD, null);
        assertThat(noCode.getResponse().getStatus()).isEqualTo(401);
        assertThat(noCode.getResponse().getContentAsString()).contains("MFA_REQUIRED");
        assertThat(login(email, PASSWORD, "000000").getResponse().getStatus()).isEqualTo(401);

        // A code from the next step (clock drift allowed) works once, then is refused as a replay.
        String code = Totp.code(enrolled.secret(), Totp.step(Instant.now()) + 1);
        assertThat(login(email, PASSWORD, code).getResponse().getStatus()).isEqualTo(200);
        assertThat(login(email, PASSWORD, code).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void stateChangesNeedTheCustomHeaderAndHeadersCannotCarryTheSession() throws Exception {
        AdminTestLogin.Enrolled enrolled = AdminTestLogin.enroll(mvc, om, newAdmin(), PASSWORD);
        // No X-Admin-Request header: a cross-site form post is refused.
        mvc.perform(post("/api/admin/v1/users/" + UUID.randomUUID() + "/premium").cookie(enrolled.session())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"days\":1,\"reason\":\"x\"}"))
                .andExpect(status().isForbidden());
        // The admin token in an Authorization header is ignored: only the cookie counts.
        mvc.perform(get("/api/admin/v1/dashboard/metrics").header("Authorization", "Bearer " + enrolled.session().getValue()))
                .andExpect(status().isUnauthorized());
        // The admin token does not work on the user API either (different key).
        mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + enrolled.session().getValue()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userTokensCannotReachTheAdminApi() throws Exception {
        String guest = om.readTree(mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr("10.66.0.1"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andReturn().getResponse().getContentAsString()).get("accessToken").asString();
        mvc.perform(get("/api/admin/v1/dashboard/metrics").cookie(new Cookie("mlp_admin", guest)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void totpMatchesTheRfc6238Vector() {
        // RFC 6238 appendix B, SHA-1, T = 59 s -> 94287082 (8 digits); the 6-digit form is 287082.
        String secret = Totp.base32Of("12345678901234567890".getBytes());
        assertThat(Totp.code(secret, 1)).isEqualTo("287082");
    }
}
