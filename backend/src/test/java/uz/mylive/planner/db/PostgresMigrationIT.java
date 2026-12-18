package uz.mylive.planner.db;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs every Flyway migration on the same PostgreSQL + pgvector image as production, then lets
 * Hibernate validate the entity mappings against the migrated schema and exercises the
 * PostgreSQL-only paths (jsonb, sequences) that the H2 tests cannot cover.
 * Skipped where Docker is unavailable; CI runners have Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.modulith.events.jdbc.schema-initialization.enabled=false"
})
class PostgresMigrationIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg18").asCompatibleSubstituteFor("postgres"));

    @Autowired private JdbcTemplate jdbc;
    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper om;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    @Test
    void allMigrationsApplyAndTheSchemaMatchesTheEntities() {
        Integer failed = jdbc.queryForObject("select count(*) from flyway_schema_history where success = false", Integer.class);
        Integer applied = jdbc.queryForObject("select count(*) from flyway_schema_history where success = true", Integer.class);
        assertThat(failed).isZero();
        assertThat(applied).isGreaterThanOrEqualTo(9);
        // ddl-auto=validate already failed the context if an entity did not match its table.
        assertThat(jdbc.queryForList("select extname from pg_extension", String.class)).contains("vector", "pgcrypto");
    }

    @Test
    void syncAndPlanningWorkOnRealPostgres() throws Exception {
        String token = "Bearer " + om.readTree(mvc.perform(post("/api/v1/auth/guest")
                        .with(r -> { r.setRemoteAddr("10.55.0.1"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("accessToken").asString();

        UUID taskId = UUID.randomUUID();
        String push = om.writeValueAsString(Map.of("deviceId", UUID.randomUUID().toString(), "changes", List.of(Map.of(
                "changeId", UUID.randomUUID().toString(), "entity", "task", "op", "UPSERT",
                "clientUpdatedAt", "2026-12-01T10:00:00Z",
                "data", Map.of("id", taskId.toString(), "title", "Postgres task", "isMit", true)))));
        JsonNode res = om.readTree(mvc.perform(post("/api/v1/sync/push").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(push))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(res.get("accepted")).hasSize(1);
        assertThat(jdbc.queryForObject("select title from tasks where id = ?", String.class, taskId)).isEqualTo("Postgres task");

        JsonNode feed = om.readTree(mvc.perform(get("/api/v1/sync/pull?cursor=0&limit=100").header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(feed.get("changes").toString()).contains(taskId.toString());
    }

    @Test
    void goalFiltersAndTheGoalTreeRunAsSqlOnPostgres() throws Exception {
        String token = "Bearer " + om.readTree(mvc.perform(post("/api/v1/auth/guest")
                        .with(r -> { r.setRemoteAddr("10.55.0.2"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("accessToken").asString();
        String parent = om.readTree(mvc.perform(post("/api/v1/goals").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Year\",\"level\":\"YEARLY\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asString();
        String child = om.readTree(mvc.perform(post("/api/v1/goals").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Quarter\",\"level\":\"QUARTERLY\",\"parentId\":\"" + parent + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asString();
        mvc.perform(post("/api/v1/tasks").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Do it\",\"goalId\":\"" + child + "\"}")).andExpect(status().isCreated());

        JsonNode yearly = om.readTree(mvc.perform(get("/api/v1/goals?level=YEARLY").header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(yearly).hasSize(1);
        JsonNode all = om.readTree(mvc.perform(get("/api/v1/goals").header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(all).hasSize(2);

        JsonNode tree = om.readTree(mvc.perform(get("/api/v1/goals/" + parent + "/tree").header("Authorization", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(tree.get("children").get(0).get("tasks").get(0).get("title").asString()).isEqualTo("Do it");
    }
}
