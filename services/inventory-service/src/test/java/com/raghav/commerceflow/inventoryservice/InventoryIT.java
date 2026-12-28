package com.raghav.commerceflow.inventoryservice;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs only with -Ppostgres-it against a real, disposable PostgreSQL database:
 * it exercises Flyway, the native upsert and the database constraints.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "INVENTORY_CONFIG_IMPORT=optional:classpath:/absent-inventory-it.properties",
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.datasource.url=${INVENTORY_IT_DB_URL}",
        "spring.datasource.username=${INVENTORY_IT_DB_USERNAME}",
        "spring.datasource.password=${INVENTORY_IT_DB_PASSWORD:}"
})
class InventoryIT {
    @LocalServerPort
    private int port;

    @Test
    void createsThenOverwritesStock() {
        String sku = sku();

        assertThat(put(sku, 10)).isEqualTo(200);
        assertThat(get(sku)).isEqualTo(new StockResponse(sku, 10));

        assertThat(put(sku, 3)).isEqualTo(200);
        assertThat(get(sku)).isEqualTo(new StockResponse(sku, 3));
    }

    @Test
    void repeatingTheSamePutIsIdempotent() {
        String sku = sku();

        assertThat(put(sku, 5)).isEqualTo(200);
        assertThat(put(sku, 5)).isEqualTo(200);
        assertThat(get(sku).quantity()).isEqualTo(5);
    }

    @Test
    void concurrentFirstWritesForSameSkuBothSucceed() {
        String sku = sku();
        var first = CompletableFuture.supplyAsync(() -> put(sku, 4));
        var second = CompletableFuture.supplyAsync(() -> put(sku, 9));

        assertThat(new int[] {first.join(), second.join()}).containsExactly(200, 200);
        // Last write wins; either value is valid, but exactly one row must exist.
        assertThat(get(sku).quantity()).isIn(4, 9);
    }

    @Test
    void unknownSkuReturnsNotFound() {
        int status = client().get().uri("/api/inventory/{sku}", sku())
                .exchange((ignored, response) -> response.getStatusCode().value());

        assertThat(status).isEqualTo(404);
    }

    private int put(String sku, int quantity) {
        return client().put().uri("/api/inventory/{sku}", sku).body(new SetStockRequest(quantity))
                .exchange((ignored, response) -> response.getStatusCode().value());
    }

    private StockResponse get(String sku) {
        return client().get().uri("/api/inventory/{sku}", sku).retrieve().body(StockResponse.class);
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    private String sku() {
        return "SKU-" + UUID.randomUUID();
    }
}
