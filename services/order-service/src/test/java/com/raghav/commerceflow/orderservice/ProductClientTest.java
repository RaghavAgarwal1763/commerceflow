package com.raghav.commerceflow.orderservice;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Verifies the HTTP contract with Product Service. MockRestServiceServer replaces the
 * network, so neither Product Service nor Eureka is needed.
 */
class ProductClientTest {
    private static final String LOOKUP_URL = "http://product-service/api/products/by-sku?skus=BOOK-001,PEN-07";

    private MockRestServiceServer server;
    private ProductClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ProductClient(builder.baseUrl("http://product-service").build());
    }

    @Test
    void readsProductsAndIgnoresFieldsOrderDoesNotUse() {
        server.expect(requestTo(LOOKUP_URL)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"id":1,"sku":"BOOK-001","name":"Book","price":19.95,"addedLater":true}]
                        """, MediaType.APPLICATION_JSON));

        List<ProductSnapshot> products = client.findBySkus(List.of("BOOK-001", "PEN-07"));

        assertThat(products).containsExactly(new ProductSnapshot("BOOK-001", "Book", new BigDecimal("19.95")));
        server.verify();
    }

    @Test
    void serverErrorMeansProductServiceIsUnavailable() {
        server.expect(requestTo(LOOKUP_URL)).andRespond(withServerError());

        assertThatThrownBy(() -> client.findBySkus(List.of("BOOK-001", "PEN-07")))
                .isInstanceOf(ProductServiceUnavailableException.class);
    }

    @Test
    void timeoutMeansProductServiceIsUnavailable() {
        server.expect(requestTo(LOOKUP_URL)).andRespond(withException(new SocketTimeoutException("read timed out")));

        assertThatThrownBy(() -> client.findBySkus(List.of("BOOK-001", "PEN-07")))
                .isInstanceOf(ProductServiceUnavailableException.class);
    }

    @Test
    void clientErrorIsTreatedAsOurBugNotAnOutage() {
        server.expect(requestTo(LOOKUP_URL)).andRespond(withBadRequest());

        assertThatThrownBy(() -> client.findBySkus(List.of("BOOK-001", "PEN-07")))
                .isInstanceOf(IllegalStateException.class)
                .isNotInstanceOf(ProductServiceUnavailableException.class);
    }
}
