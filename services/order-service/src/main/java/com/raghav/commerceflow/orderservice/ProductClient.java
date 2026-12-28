package com.raghav.commerceflow.orderservice;

import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** The only place that knows Product Service's HTTP contract. */
@Component
class ProductClient {
    private final RestClient restClient;

    ProductClient(RestClient productRestClient) {
        this.restClient = productRestClient;
    }

    /** Returns the products that exist; unknown SKUs are absent from the result. */
    List<ProductSnapshot> findBySkus(Collection<String> skus) {
        try {
            ProductSnapshot[] products = restClient.get()
                    .uri(uri -> uri.path("/api/products/by-sku").queryParam("skus", String.join(",", skus)).build())
                    .retrieve()
                    .body(ProductSnapshot[].class);
            return products == null ? List.of() : List.of(products);
        } catch (HttpClientErrorException exception) {
            // A 4xx means Order sent a request Product rejects: our bug, not an outage.
            throw new IllegalStateException("Product Service rejected the lookup request", exception);
        } catch (RestClientException | IllegalStateException exception) {
            // 5xx, connection refused, timeout, or (IllegalStateException) no instance in discovery.
            throw new ProductServiceUnavailableException(exception);
        }
    }
}
