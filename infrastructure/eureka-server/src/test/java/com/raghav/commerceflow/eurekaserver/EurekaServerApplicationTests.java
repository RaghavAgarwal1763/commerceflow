package com.raghav.commerceflow.eurekaserver;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EurekaServerApplicationTests {

    @LocalServerPort
    private int port;

    @Test
    void servesDashboard() {
        String page = client().get().uri("/").accept(MediaType.TEXT_HTML)
                .retrieve().body(String.class);

        assertThat(page).contains("Eureka");
    }

    @Test
    void exposesHealthWithoutExternalInfrastructure() {
        Map<String, Object> health = client().get().uri("/actuator/health")
                .retrieve().body(new ParameterizedTypeReference<>() { });

        assertThat(health).containsEntry("status", "UP");
    }

    @Test
    void registersLooksUpRenewsAndDeregistersAnInstance() {
        RestClient client = client();
        String application = "TEST-PRODUCT-SERVICE";
        String instanceId = "test-product-service:8081";
        String instancePath = "/eureka/apps/" + application + "/" + instanceId;
        Map<String, Object> instance = Map.of(
                "instanceId", instanceId,
                "app", application,
                "hostName", "localhost",
                "ipAddr", "127.0.0.1",
                "status", "UP",
                "port", Map.of("$", 8081, "@enabled", "true"),
                "vipAddress", "test-product-service",
                "dataCenterInfo", Map.of(
                        "@class", "com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo",
                        "name", "MyOwn"));

        assertThat(client.post().uri("/eureka/apps/" + application)
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("instance", instance))
                .retrieve().toBodilessEntity().getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        try {
            Map<String, Object> response = client.get().uri(instancePath)
                    .accept(MediaType.APPLICATION_JSON).retrieve()
                    .body(new ParameterizedTypeReference<>() { });
            Map<?, ?> registered = (Map<?, ?>) response.get("instance");

            assertThat(registered.get("instanceId")).isEqualTo(instanceId);
            assertThat(registered.get("app")).isEqualTo(application);
            assertThat(registered.get("status")).isEqualTo("UP");
            assertThat(client.put().uri(instancePath).retrieve().toBodilessEntity().getStatusCode())
                    .isEqualTo(HttpStatus.OK);
        } finally {
            assertThat(client.delete().uri(instancePath).retrieve().toBodilessEntity().getStatusCode())
                    .isEqualTo(HttpStatus.OK);
        }

        assertThatThrownBy(() -> client.get().uri(instancePath).retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.NotFound.class);
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }
}
