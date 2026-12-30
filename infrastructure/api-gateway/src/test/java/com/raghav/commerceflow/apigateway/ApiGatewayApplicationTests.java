package com.raghav.commerceflow.apigateway;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

class ApiGatewayApplicationTests {

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();
    private static GatewayTestServer upstream;
    private static ConfigurableApplicationContext gateway;
    private static int port;

    @BeforeAll
    static void startInfrastructureAndGateway() throws IOException {
        upstream = new GatewayTestServer();
        String uri = upstream.uri();
        // Config Data is loaded early: start the fixture before creating the Boot context.
        try {
            gateway = SpringApplication.run(ApiGatewayApplication.class,
                    "--server.port=0", "--eureka.client.enabled=false",
                    "--CONFIG_SERVER_URL=" + uri,
                    "--spring.cloud.discovery.client.simple.instances.product-service[0].uri=" + uri,
                    "--spring.cloud.discovery.client.simple.instances.inventory-service[0].uri=" + uri,
                    "--spring.cloud.discovery.client.simple.instances.order-service[0].uri=" + uri);
                    "--spring.cloud.discovery.client.simple.instances.inventory-service[0].uri=" + uri);
            port = ((WebServerApplicationContext) gateway).getWebServer().getPort();
        } catch (RuntimeException exception) {
            upstream.close();
            throw exception;
        }
    }

    @AfterAll
    static void stopUpstream() {
        try {
            if (gateway != null) {
                gateway.close();
            }
        } finally {
            if (upstream != null) {
                upstream.close();
            }
        }
    }

    @Test
    void loadsConfigurationThroughConfigClient() {
        assertThat(gateway.getEnvironment().getProperty("commerceflow.test.remote-config")).isEqualTo("loaded");
    }

    @Test
    void routesCollectionRequestWithoutRewritingPathOrQuery() throws Exception {
        HttpResponse<String> response = send("GET", "/api/products?category=books", "");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("GET|/api/products?category=books|test-value|");
        assertThat(response.headers().firstValue("X-Upstream")).contains("product-fixture");
    }

    @Test
    void forwardsPostMethodHeadersBodyAndResponseStatus() throws Exception {
        HttpResponse<String> response = send("POST", "/api/products/42?source=gateway", "{\"name\":\"Book\"}");

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.body()).isEqualTo(
                "POST|/api/products/42?source=gateway|test-value|{\"name\":\"Book\"}");
    }

    @Test
    void routesInventoryRequestWithoutRewritingPath() throws Exception {
        HttpResponse<String> response = send("PUT", "/api/inventory/BOOK-001", "{\"quantity\":5}");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("PUT|/api/inventory/BOOK-001|{\"quantity\":5}");
        assertThat(response.headers().firstValue("X-Upstream")).contains("inventory-fixture");
    }

    @Test
    void routesOrderRequestsWithoutRewritingPath() throws Exception {
        HttpResponse<String> response = send("POST", "/api/orders", "{\"items\":[]}");

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.body()).isEqualTo("POST|/api/orders|{\"items\":[]}");
        assertThat(response.headers().firstValue("X-Upstream")).contains("order-fixture");
        assertThat(send("GET", "/api/orders/7", "").body()).startsWith("GET|/api/orders/7|");
    }

    @Test
    void preservesDownstreamErrors() throws Exception {
        HttpResponse<String> response = send("GET", "/api/products/missing", "");

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).isEqualTo("Product not found");
    }

    @Test
    void doesNotRouteUnknownPathsOrInfrastructure() throws Exception {
        assertThat(send("GET", "/unknown", "").statusCode()).isEqualTo(404);
        assertThat(send("GET", "/eureka/apps", "").statusCode()).isEqualTo(404);
        assertThat(send("GET", "/config-server/application/default", "").statusCode()).isEqualTo(404);
    }

    @Test
    void exposesHealth() throws Exception {
        HttpResponse<String> response = send("GET", "/actuator/health", "");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("X-Test-Header", "test-value")
                .method(method, HttpRequest.BodyPublishers.ofString(body)).build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }

}
