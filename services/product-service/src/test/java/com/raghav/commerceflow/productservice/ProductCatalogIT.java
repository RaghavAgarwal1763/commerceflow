package com.raghav.commerceflow.productservice;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "PRODUCT_CONFIG_IMPORT=optional:classpath:/absent-product-it.properties",
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.datasource.url=${PRODUCT_IT_DB_URL}",
        "spring.datasource.username=${PRODUCT_IT_DB_USERNAME}",
        "spring.datasource.password=${PRODUCT_IT_DB_PASSWORD:}",
        "commerceflow.product.page-size=1"
})
class ProductCatalogIT {
    @LocalServerPort
    private int port;

    @Value("${commerceflow.product.page-size}")
    private int defaultSize;

    @Test
    void createsAndReadsProductWithRelativeLocation() {
        var client = client();
        var response = client.post().uri("/api/products").body(product()).retrieve().toEntity(ProductResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ProductResponse created = response.getBody();
        assertThat(created).isNotNull();
        assertThat(response.getHeaders().getLocation()).hasToString("/api/products/" + created.id());
        ProductResponse found = client.get().uri(response.getHeaders().getLocation().toString())
                .retrieve().body(ProductResponse.class);
        assertThat(found).isEqualTo(created);
    }

    @Test
    void concurrentRequestsWithSameSkuCreateExactlyOneProduct() {
        CreateProductRequest request = product();
        var first = CompletableFuture.supplyAsync(() -> createStatus(request));
        var second = CompletableFuture.supplyAsync(() -> createStatus(request));

        assertThat(new int[] {first.join(), second.join()}).containsExactlyInAnyOrder(201, 409);
    }

    @Test
    void paginatesInIdOrderWithConfiguredDefaultAndExplicitSize() {
        createStatus(product());
        createStatus(product());
        ProductPage first = client().get().uri("/api/products").retrieve().body(ProductPage.class);
        ProductPage second = client().get().uri("/api/products?page=1&size=1").retrieve().body(ProductPage.class);
        ProductPage both = client().get().uri("/api/products?size=2").retrieve().body(ProductPage.class);

        assertThat(first).isNotNull();
        assertThat(second).isNotNull();
        assertThat(both).isNotNull();
        assertThat(first.size()).isEqualTo(defaultSize);
        assertThat(second.page()).isEqualTo(1);
        assertThat(both.items()).containsExactly(first.items().getFirst(), second.items().getFirst());
        assertThat(first.items().getFirst().id()).isLessThan(second.items().getFirst().id());
    }

    @Test
    void findsOnlyExistingProductsBySku() {
        CreateProductRequest first = product();
        CreateProductRequest second = product();
        createStatus(first);
        createStatus(second);

        ProductResponse[] found = client().get()
                .uri("/api/products/by-sku?skus={a},{b},{missing}", first.sku(), second.sku(), "SKU-MISSING")
                .retrieve().body(ProductResponse[].class);

        assertThat(found).extracting(ProductResponse::sku)
                .containsExactlyInAnyOrder(first.sku(), second.sku());
    }

    @Test
    void rejectsInvalidRequestsAndReturnsNotFoundForMissingId() {
        assertThat(createStatus(new CreateProductRequest("bad sku", "", new BigDecimal("1.234")))).isEqualTo(400);
        assertThat(status("/api/products?size=101")).isEqualTo(400);
        assertThat(status("/api/products?page=-1")).isEqualTo(400);
        assertThat(status("/api/products/0")).isEqualTo(400);
        assertThat(status("/api/products/" + Long.MAX_VALUE)).isEqualTo(404);
    }

    private int createStatus(CreateProductRequest request) {
        return client().post().uri("/api/products").body(request)
                .exchange((ignored, response) -> response.getStatusCode().value());
    }

    private int status(String path) {
        return client().get().uri(path).exchange((ignored, response) -> response.getStatusCode().value());
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    private CreateProductRequest product() {
        return new CreateProductRequest("SKU-" + UUID.randomUUID(), "Book", new BigDecimal("19.95"));
    }
}
