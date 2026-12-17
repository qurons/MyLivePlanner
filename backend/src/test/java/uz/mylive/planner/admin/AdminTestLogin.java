package uz.mylive.planner.admin;

import jakarta.servlet.http.Cookie;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.admin.security.Totp;

import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Signs an admin in through the real flow: password, TOTP enrollment, session cookie. */
public final class AdminTestLogin {

    public static final String CSRF = "X-Admin-Request";

    private AdminTestLogin() {
    }

    /** Password-only session (before MFA), as the login endpoint issues it to an unenrolled admin. */
    public static Cookie passwordSession(MockMvc mvc, String email, String password) throws Exception {
        MvcResult res = mvc.perform(post("/api/admin/v1/auth/login").header(CSRF, "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return res.getResponse().getCookie("mlp_admin");
    }

    /** Enrolls TOTP for an unenrolled admin and returns the MFA-verified session cookie and the secret. */
    public static Enrolled enroll(MockMvc mvc, ObjectMapper om, String email, String password) throws Exception {
        Cookie pre = passwordSession(mvc, email, password);
        String setup = mvc.perform(post("/api/admin/v1/auth/mfa/setup").cookie(pre).header(CSRF, "1"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String secret = om.readTree(setup).get("secret").asString();
        String code = Totp.code(secret, Totp.step(Instant.now()));
        MvcResult enabled = mvc.perform(post("/api/admin/v1/auth/mfa/enable").cookie(pre).header(CSRF, "1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return new Enrolled(enabled.getResponse().getCookie("mlp_admin"), secret);
    }

    public record Enrolled(Cookie session, String secret) {}
}
