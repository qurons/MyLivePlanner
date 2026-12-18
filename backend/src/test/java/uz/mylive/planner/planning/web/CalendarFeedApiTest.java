package uz.mylive.planner.planning.web;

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

import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class CalendarFeedApiTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper om;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private String guest(String ip) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr(ip); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{\"locale\":\"en\"}"))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + om.readTree(body).get("accessToken").asString();
    }

    private String path(String url) { return url.substring(url.indexOf("/api/")); }

    @Test
    void feedShowsOnlyTheOwnersDatedTasksAndCanBeRevoked() throws Exception {
        String alice = guest("198.51.100.21");
        String bob = guest("198.51.100.22");
        LocalDate day = LocalDate.now(ZoneId.of("Asia/Tashkent")).plusDays(2);
        mvc.perform(post("/api/v1/tasks").header("Authorization", alice).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Gym; legs, heavy\",\"notes\":\"secret note\",\"dueDate\":\"" + day
                        + "\",\"startTime\":\"07:30\",\"durationMin\":60}")).andExpect(status().isCreated());
        mvc.perform(post("/api/v1/tasks").header("Authorization", alice).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Call bank\",\"dueDate\":\"" + day + "\"}")).andExpect(status().isCreated());
        mvc.perform(post("/api/v1/tasks").header("Authorization", bob).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Bob private\",\"dueDate\":\"" + day + "\"}")).andExpect(status().isCreated());

        String url = om.readTree(mvc.perform(post("/api/v1/calendar-feed").header("Authorization", alice))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("url").asString();

        var res = mvc.perform(get(path(url))).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(res.getContentType()).startsWith("text/calendar");
        String ics = res.getContentAsString();
        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\n").contains("SUMMARY:Gym\\; legs\\, heavy")
                .contains("SUMMARY:Call bank").contains("DTSTART;VALUE=DATE:" + day.toString().replace("-", ""))
                .doesNotContain("Bob private").doesNotContain("secret note");

        // A new link replaces the old one; deleting turns the feed off.
        String url2 = om.readTree(mvc.perform(post("/api/v1/calendar-feed").header("Authorization", alice))
                .andReturn().getResponse().getContentAsString()).get("url").asString();
        mvc.perform(get(path(url))).andExpect(status().isNotFound());
        mvc.perform(get(path(url2))).andExpect(status().isOk());
        mvc.perform(delete("/api/v1/calendar-feed").header("Authorization", alice)).andExpect(status().isNoContent());
        mvc.perform(get(path(url2))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/calendar-feed/not-a-real-token-at-all-xyz.ics")).andExpect(status().isNotFound());
    }

    @Test
    void creatingALinkNeedsSignIn() throws Exception {
        mvc.perform(post("/api/v1/calendar-feed")).andExpect(status().isUnauthorized());
    }
}
