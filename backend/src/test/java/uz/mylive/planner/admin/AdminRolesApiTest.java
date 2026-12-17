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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.admin.domain.AdminUser;
import uz.mylive.planner.admin.infrastructure.AdminRoleRepository;
import uz.mylive.planner.admin.infrastructure.AdminUserRepository;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static uz.mylive.planner.admin.AdminTestLogin.CSRF;

@SpringBootTest
@ActiveProfiles("test")
class AdminRolesApiTest {

    private static final String PASSWORD = "role-test-password-1234";

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper om;
    @Autowired private AdminUserRepository adminRepo;
    @Autowired private AdminRoleRepository roleRepo;
    @Autowired private PasswordEncoder passwordEncoder;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private String newAdmin(String role) {
        AdminUser a = new AdminUser();
        String email = role.toLowerCase() + "-" + UUID.randomUUID() + "@example.test";
        a.setEmail(email);
        a.setFullName(role);
        a.setPasswordHash(passwordEncoder.encode(PASSWORD));
        a.setRoleId(roleRepo.findByCode(role).orElseThrow().getId());
        a.setActive(true);
        adminRepo.save(a);
        return email;
    }

    private Cookie session(String role) throws Exception {
        return AdminTestLogin.enroll(mvc, om, newAdmin(role), PASSWORD).session();
    }

    @Test
    void eachRoleReachesOnlyItsOwnArea() throws Exception {
        Cookie support = session("SUPPORT");
        mvc.perform(get("/api/admin/v1/users").cookie(support)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/v1/tickets").cookie(support)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/v1/subscriptions").cookie(support)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/v1/ai/prompts").cookie(support)).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/v1/users/" + UUID.randomUUID() + "/premium").cookie(support).header(CSRF, "1")
                .contentType(MediaType.APPLICATION_JSON).content("{\"days\":30,\"reason\":\"x\"}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/v1/admins").cookie(support)).andExpect(status().isForbidden());

        Cookie analyst = session("ANALYST");
        mvc.perform(get("/api/admin/v1/audit-logs").cookie(analyst)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/v1/feature-flags").cookie(analyst)).andExpect(status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/admin/v1/feature-flags")
                .cookie(analyst).header(CSRF, "1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"key\":\"x\",\"enabled\":true,\"rolloutPct\":100}")).andExpect(status().isForbidden());

        JsonNode me = om.readTree(mvc.perform(get("/api/admin/v1/auth/me").cookie(analyst))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(me.get("role").asString()).isEqualTo("ANALYST");
        assertThat(me.get("permissions").toString()).contains("AUDIT_READ").doesNotContain("FLAGS_WRITE");
    }

    @Test
    void superAdminManagesAdminsAndChangesApplyImmediately() throws Exception {
        Cookie boss = session("SUPER_ADMIN");
        JsonNode created = om.readTree(mvc.perform(post("/api/admin/v1/admins").cookie(boss).header(CSRF, "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"New.Support@Example.test\",\"role\":\"support\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        assertThat(created.get("email").asString()).isEqualTo("new.support@example.test");
        assertThat(created.get("role").asString()).isEqualTo("SUPPORT");
        String id = created.get("id").asString();

        Cookie newcomer = AdminTestLogin.enroll(mvc, om, "new.support@example.test", PASSWORD).session();
        mvc.perform(get("/api/admin/v1/tickets").cookie(newcomer)).andExpect(status().isOk());

        // Role change applies to the existing session at once.
        mvc.perform(patch("/api/admin/v1/admins/" + id).cookie(boss).header(CSRF, "1")
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"BILLING\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/admin/v1/tickets").cookie(newcomer)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/v1/subscriptions").cookie(newcomer)).andExpect(status().isOk());

        // Deactivation ends the session at once.
        mvc.perform(patch("/api/admin/v1/admins/" + id).cookie(boss).header(CSRF, "1")
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}")).andExpect(status().isOk());
        mvc.perform(get("/api/admin/v1/subscriptions").cookie(newcomer)).andExpect(status().isForbidden());

        // Duplicate email, weak password, unknown role and self-change are refused.
        mvc.perform(post("/api/admin/v1/admins").cookie(boss).header(CSRF, "1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"new.support@example.test\",\"role\":\"SUPPORT\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/admin/v1/admins").cookie(boss).header(CSRF, "1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"weak@example.test\",\"role\":\"SUPPORT\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/v1/admins").cookie(boss).header(CSRF, "1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"r@example.test\",\"role\":\"GOD\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isBadRequest());
        String bossId = om.readTree(mvc.perform(get("/api/admin/v1/auth/me").cookie(boss)).andReturn().getResponse()
                .getContentAsString()).get("id").asString();
        mvc.perform(patch("/api/admin/v1/admins/" + bossId).cookie(boss).header(CSRF, "1")
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}")).andExpect(status().isForbidden());

        // MFA reset makes the admin enroll again.
        JsonNode reset = om.readTree(mvc.perform(post("/api/admin/v1/admins/" + id + "/mfa/reset").cookie(boss).header(CSRF, "1"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(reset.get("mfaEnabled").asBoolean()).isFalse();
    }
}
