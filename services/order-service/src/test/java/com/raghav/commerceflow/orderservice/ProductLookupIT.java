package com.raghav.commerceflow.orderservice;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end check of the real ProductClient wiring: the logical "product-service" host is
 * resolved by Spring Cloud LoadBalancer (simple discovery instead of Eureka) to a local
 * fake Product Service, and the configured read timeout is enforced. Needs PostgreSQL
 * because the full application context starts; runs with -Ppostgres-it.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "ORDER_CONFIG_IMPORT=optional:classpath:/absent-order-it.properties",
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.datasource.url=${ORDER_IT_DB_URL}",
        "spring.datasource.username=${ORDER_IT_DB_USERNAME}",
        "spring.datasource.password=${ORDER_IT_DB_PASSWORD:}",
        "commerceflow.product-service.read-timeout=500ms"
})
class ProductLookupIT {
    private static final HttpServer PRODUCT_SERVICE = startFakeProductService();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void discovery(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.product-service[0].uri",
                () -> "http://127.0.0.1:" + PRODUCT_SERVICE.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        PRODUCT_SERVICE.stop(0);
    }

    @Test
    void resolvesProductServiceThroughDiscoveryAndUsesItsPrice() {
        OrderResponse order = client().post().uri("/api/orders")
                .body(new PlaceOrderRequest(List.of(new PlaceOrderRequest.Item("BOOK-001", 2))))
                .retrieve().body(OrderResponse.class);

        assertThat(order).isNotNull();
        assertThat(order.totalAmount()).isEqualByComparingTo("39.90");
        assertThat(order.lines().getFirst().productName()).isEqualTo("Book from fake Product Service");
    }

    @Test
    void slowProductServiceTimesOutAsServiceUnavailable() {
        int status = client().post().uri("/api/orders")
                .body(new PlaceOrderRequest(List.of(new PlaceOrderRequest.Item("SLOW-1", 1))))
                .exchange((ignored, response) -> response.getStatusCode().value());

        assertThat(status).isEqualTo(503);
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    private static HttpServer startFakeProductService() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/products/by-sku", ProductLookupIT::bySku);
            server.setExecutor(Executors.newCachedThreadPool());
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void bySku(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (exchange.getRequestURI().getQuery().contains("SLOW-1")) {
                sleepPastReadTimeout();
            }
            byte[] body = """
                    [{"id":1,"sku":"BOOK-001","name":"Book from fake Product Service","price":19.95}]
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
    }

    private static void sleepPastReadTimeout() {
        try {
            Thread.sleep(2_000);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
