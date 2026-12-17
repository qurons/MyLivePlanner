package uz.mylive.planner.profile.web;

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
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class ProfileGlobalSettingsApiTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private String guest(String acceptLanguage) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr("10.77.0.1"); return r; })
                        .header("Accept-Language", acceptLanguage)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(body).get("accessToken").asText();
    }

    @Test
    void newProfileFollowsTheClientLocaleNotUzbekistan() throws Exception {
        mvc.perform(get("/api/v1/me").header("Authorization", guest("de-DE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..timezone").value(org.hamcrest.Matchers.hasItem("Europe/Berlin")))
                .andExpect(jsonPath("$..baseCurrency").value(org.hamcrest.Matchers.hasItem("EUR")));
    }

    @Test
    void timezoneAndCurrencyAreValidated() throws Exception {
        String token = guest("en");
        mvc.perform(patch("/api/v1/me").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timezone\":\"America/Sao_Paulo\",\"baseCurrency\":\"brl\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/me").header("Authorization", token))
                .andExpect(jsonPath("$..timezone").value(org.hamcrest.Matchers.hasItem("America/Sao_Paulo")))
                .andExpect(jsonPath("$..baseCurrency").value(org.hamcrest.Matchers.hasItem("BRL")));
        mvc.perform(patch("/api/v1/me").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"timezone\":\"Mars/Olympus\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/v1/me").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"baseCurrency\":\"ABC\"}"))
                .andExpect(status().isBadRequest());
    }
}
