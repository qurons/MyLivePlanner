package uz.mylive.planner.notification;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.notification.application.NotificationDispatcher;
import uz.mylive.planner.notification.application.PushSender;
import uz.mylive.planner.notification.domain.NotificationJob;
import uz.mylive.planner.notification.infrastructure.NotificationJobRepository;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Import(NotificationDispatchTest.FakePushConfig.class)
class NotificationDispatchTest {

    record Sent(String token, String title, String body) {}

    static final class FakePush implements PushSender {
        final List<Sent> sent = new ArrayList<>();
        final Set<String> dead = new HashSet<>();
        @Override public boolean isConfigured() { return true; }
        @Override public Result send(String token, String title, String body, Map<String, String> data) {
            if (dead.contains(token)) return Result.UNREGISTERED;
            sent.add(new Sent(token, title, body));
            return Result.SENT;
        }
    }

    @TestConfiguration
    static class FakePushConfig {
        @Bean @Primary FakePush fakePush() { return new FakePush(); }
    }

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper om;
    @Autowired private FakePush push;
    @Autowired private NotificationDispatcher dispatcher;
    @Autowired private NotificationJobRepository jobs;
    private MockMvc mvc;
    private String token;
    private UUID userId;

    @BeforeEach
    void setup() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        push.sent.clear();
        push.dead.clear();
        jobs.deleteAll();
        String access = om.readTree(mvc.perform(post("/api/v1/auth/guest").with(r -> { r.setRemoteAddr("10.88." + (int) (Math.random() * 200) + ".1"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("accessToken").asString();
        token = "Bearer " + access;
        String claims = new String(Base64.getUrlDecoder().decode(access.split("\\.")[1]), StandardCharsets.UTF_8);
        userId = UUID.fromString(om.readTree(claims).get("sub").asString());
    }

    private void registerDevice(String fcmToken) throws Exception {
        mvc.perform(post("/api/v1/devices").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"platform\":\"ANDROID\",\"deviceName\":\"Pixel\",\"fcmToken\":\"" + fcmToken + "\",\"appVersion\":\"1.0\"}"))
                .andExpect(status().isCreated());
    }

    private NotificationJob job(String type, Instant sendAt) {
        NotificationJob j = new NotificationJob();
        j.setUserId(userId);
        j.setType(type);
        j.setPayload(Map.of("spent", "920000", "limitAmount", "1100000"));
        j.setSendAt(sendAt);
        return jobs.save(j);
    }

    private String statusOf(NotificationJob j) {
        return jobs.findById(j.getId()).orElseThrow().getStatus();
    }

    @Test
    void dueJobsAreSentInTheUserLanguageAndDeadTokensAreForgotten() throws Exception {
        mvc.perform(patch("/api/v1/me").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"locale\":\"ru\"}")).andExpect(status().isOk());
        registerDevice("live-token");
        registerDevice("dead-token");
        push.dead.add("dead-token");
        Instant now = Instant.now();
        NotificationJob due = job("BUDGET_THRESHOLD_80", now.minusSeconds(5));
        NotificationJob later = job("BUDGET_THRESHOLD_80", now.plus(Duration.ofHours(1)));

        dispatcher.run(); // the scheduler's own entry point

        assertThat(push.sent).containsExactly(new Sent("live-token", "Израсходовано 80% бюджета", "Потрачено 920 000 / 1 100 000 в этом месяце."));
        assertThat(statusOf(due)).isEqualTo("SENT");
        assertThat(statusOf(later)).isEqualTo("PENDING");

        // A sent job is never sent again.
        push.sent.clear();
        dispatcher.run();
        assertThat(push.sent).isEmpty();

        // The dead token was dropped: the next push only goes to the live device.
        push.sent.clear();
        job("BUDGET_THRESHOLD_100", now);
        dispatcher.dispatchDue(now.plusSeconds(1));
        assertThat(push.sent).extracting(Sent::token).containsExactly("live-token");
    }

    @Test
    void aTokenRegisteredByAnotherAccountStopsReachingTheFirstOne() throws Exception {
        registerDevice("shared-phone");
        registerDevice("shared-phone"); // a second launch does not add a second row
        String firstUserToken = token;
        UUID firstUser = userId;
        setup(); // another account signs in on the same phone
        registerDevice("shared-phone");

        Instant now = Instant.now();
        NotificationJob forFirst = job("BUDGET_THRESHOLD_80", now);
        forFirst.setUserId(firstUser);
        jobs.save(forFirst);
        dispatcher.dispatchDue(now);

        assertThat(push.sent).isEmpty();
        assertThat(statusOf(forFirst)).isEqualTo("SKIPPED");
        assertThat(firstUserToken).isNotEqualTo(token);
    }

    @Test
    void jobsWithoutDevicesStaleOrUnknownAreSkipped() {
        Instant now = Instant.now();
        NotificationJob noDevice = job("BUDGET_THRESHOLD_80", now);
        NotificationJob stale = job("BUDGET_THRESHOLD_80", now.minus(Duration.ofHours(30)));
        NotificationJob unknown = job("SOMETHING_NEW", now);

        dispatcher.dispatchDue(now);

        assertThat(push.sent).isEmpty();
        assertThat(List.of(statusOf(noDevice), statusOf(stale), statusOf(unknown))).containsOnly("SKIPPED");
    }
}
