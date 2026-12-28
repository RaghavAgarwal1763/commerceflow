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

            assertThat(status(port, "/api/products")).isEqualTo(503);
        }
    }

    @Test
    void inventoryRouteDoesNotFallBackToProductInstances() throws Exception {
        // Only Product Service is discoverable: the inventory route must not reach it.
        try (GatewayTestServer upstream = new GatewayTestServer();
                ConfigurableApplicationContext gateway = SpringApplication.run(ApiGatewayApplication.class,
                        "--server.port=0", "--eureka.client.enabled=false",
                        "--CONFIG_SERVER_URL=" + upstream.uri(),
                        "--spring.cloud.discovery.client.simple.instances.product-service[0].uri=" + upstream.uri())) {
            int port = ((WebServerApplicationContext) gateway).getWebServer().getPort();

            assertThat(status(port, "/api/inventory/BOOK-001")).isEqualTo(503);
            assertThat(status(port, "/api/products")).isEqualTo(200);
        }
    }

    private static int status(int port, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10)).GET().build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
