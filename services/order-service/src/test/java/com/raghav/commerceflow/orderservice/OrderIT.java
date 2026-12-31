package com.raghav.commerceflow.orderservice;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

/**
 * Runs only with -Ppostgres-it against a real, disposable PostgreSQL database. It exercises
 * Flyway, the entity mapping (ddl-auto=validate) and the cascade/EntityGraph queries.
 * Product Service is mocked: this test is about Order's own persistence.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "ORDER_CONFIG_IMPORT=optional:classpath:/absent-order-it.properties",
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.datasource.url=${ORDER_IT_DB_URL}",
        "spring.datasource.username=${ORDER_IT_DB_USERNAME}",
        "spring.datasource.password=${ORDER_IT_DB_PASSWORD:}"
})
class OrderIT {
    @LocalServerPort
    private int port;

    @MockitoBean
    private ProductClient products;

    @Test
    void placedOrderIsStoredWithLinesAndReadBackUnchanged() {
        given(products.findBySkus(any())).willReturn(List.of(
                new ProductSnapshot("BOOK-001", "Book", new BigDecimal("19.95")),
                new ProductSnapshot("PEN-07", "Pen", new BigDecimal("1.50"))));
        PlaceOrderRequest request = new PlaceOrderRequest(List.of(
                new PlaceOrderRequest.Item("BOOK-001", 2), new PlaceOrderRequest.Item("PEN-07", 3)));

        var response = client().post().uri("/api/orders").body(request).retrieve().toEntity(OrderResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        OrderResponse created = response.getBody();
        assertThat(created).isNotNull();
        assertThat(created.totalAmount()).isEqualByComparingTo("44.40");

        OrderResponse found = client().get().uri(response.getHeaders().getLocation().toString())
                .retrieve().body(OrderResponse.class);
        assertThat(found).isEqualTo(created);
    }

    @Test
    void unknownProductIsUnprocessable() {
        given(products.findBySkus(any())).willReturn(List.of());

        assertThat(placeStatus("GHOST-1")).isEqualTo(422);
    }

    @Test
    void productServiceOutageIsServiceUnavailable() {
        given(products.findBySkus(any())).willThrow(new ProductServiceUnavailableException(new RuntimeException()));

        assertThat(placeStatus("BOOK-001")).isEqualTo(503);
    }

    @Test
    void missingOrderIsNotFound() {
        int status = client().get().uri("/api/orders/{id}", Long.MAX_VALUE)
                .exchange((ignored, response) -> response.getStatusCode().value());

        assertThat(status).isEqualTo(404);
    }

    private int placeStatus(String sku) {
        return client().post().uri("/api/orders")
                .body(new PlaceOrderRequest(List.of(new PlaceOrderRequest.Item(sku, 1))))
                .exchange((ignored, response) -> response.getStatusCode().value());
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }
}
