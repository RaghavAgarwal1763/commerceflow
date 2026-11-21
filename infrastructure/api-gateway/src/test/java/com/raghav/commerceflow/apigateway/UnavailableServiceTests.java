package com.raghav.commerceflow.apigateway;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

class UnavailableServiceTests {

    @Test
    void returnsServiceUnavailableWhenDiscoveryHasNoProductInstance() throws Exception {
        try (GatewayTestServer configServer = new GatewayTestServer();
                ConfigurableApplicationContext gateway = SpringApplication.run(ApiGatewayApplication.class,
                        "--server.port=0", "--eureka.client.enabled=false",
                        "--CONFIG_SERVER_URL=" + configServer.uri())) {
            int port = ((WebServerApplicationContext) gateway).getWebServer().getPort();
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/products"))
                    .timeout(Duration.ofSeconds(10)).GET().build();

            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString());

            assertThat(response.statusCode()).isEqualTo(503);
        }
    }
}
