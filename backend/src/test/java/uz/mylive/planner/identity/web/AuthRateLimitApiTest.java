package uz.mylive.planner.identity.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AuthRateLimitApiTest {

    @Autowired private WebApplicationContext wac;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private static RequestPostProcessor from(String ip) {
        return r -> { r.setRemoteAddr(ip); return r; };
    }

    @Test
    void guestAccountsAreLimitedPerIp() throws Exception {
        for (int i = 0; i < AuthController.GUESTS_PER_IP_PER_HOUR; i++) {
            mvc.perform(post("/api/v1/auth/guest").with(from("203.0.113.7"))
                    .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk());
        }
        mvc.perform(post("/api/v1/auth/guest").with(from("203.0.113.7"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
        mvc.perform(post("/api/v1/auth/guest").with(from("203.0.113.8"))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk());
    }

    @Test
    void otpRequestsAreLimitedPerIpAcrossPhones() throws Exception {
        for (int i = 0; i < AuthController.OTP_REQUESTS_PER_IP_PER_HOUR; i++) {
            mvc.perform(post("/api/v1/auth/otp/request").with(from("198.51.100.4"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"phone\":\"+4930123456" + String.format("%02d", i) + "\"}")).andExpect(status().isAccepted());
        }
        mvc.perform(post("/api/v1/auth/otp/request").with(from("198.51.100.4"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"phone\":\"+493012345699\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void adminLoginIsLimited() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/admin/v1/auth/login").with(from("192.0.2.9")).header("X-Admin-Request", "1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"probe@test.local\",\"password\":\"wrong-password-xx\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/admin/v1/auth/login").with(from("192.0.2.9")).header("X-Admin-Request", "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"probe@test.local\",\"password\":\"wrong-password-xx\"}"))
                .andExpect(status().isTooManyRequests());
    }
}
