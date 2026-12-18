package uz.mylive.planner.shared;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Metrics are readable without a token on the internal management port and nowhere else. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
@ActiveProfiles("test")
class ManagementPortTest {

    @Value("${local.server.port}") int port;
    @Value("${local.management.port}") int managementPort;

    private HttpResponse<String> get(int p, String path) throws Exception {
        return HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + p + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void prometheusIsOpenOnTheManagementPortOnly() throws Exception {
        HttpResponse<String> internal = get(managementPort, "/actuator/prometheus");
        assertThat(internal.statusCode()).isEqualTo(200);
        assertThat(internal.body()).contains("jvm_memory_used_bytes");

        assertThat(get(port, "/actuator/prometheus").statusCode()).isIn(401, 404);
        // The open matcher covers only actuator paths, even on the management port.
        assertThat(get(managementPort, "/api/v1/me").statusCode()).isIn(401, 404);
    }
}
