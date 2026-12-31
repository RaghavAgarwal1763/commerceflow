package com.raghav.commerceflow.orderservice;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Plain unit test: no Spring context, no database, no network. */
class OrderServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-28T10:15:30.123456789Z");

    private final OrderRepository repository = mock(OrderRepository.class);
    private final ProductClient products = mock(ProductClient.class);
    private final OrderService service =
            new OrderService(repository, products, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void saveAssignsId() {
        willAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.id = 42L;
            return order;
        }).given(repository).save(any());
    }

    @Test
    void pricesLinesFromProductServiceAndComputesTotal() {
        given(products.findBySkus(Set.of("BOOK-001", "PEN-07"))).willReturn(List.of(
                new ProductSnapshot("PEN-07", "Pen", new BigDecimal("1.50")),
                new ProductSnapshot("BOOK-001", "Book", new BigDecimal("19.95"))));

        OrderResponse order = service.place(request(item("BOOK-001", 2), item("PEN-07", 3)));

        assertThat(order.id()).isEqualTo(42);
        assertThat(order.status()).isEqualTo("PENDING");
        assertThat(order.totalAmount()).isEqualByComparingTo("44.40");
        assertThat(order.lines()).extracting(OrderResponse.Line::sku).containsExactly("BOOK-001", "PEN-07");
        assertThat(order.lines().getFirst().productName()).isEqualTo("Book");
        assertThat(order.lines().getFirst().lineTotal()).isEqualByComparingTo("39.90");
        // Database precision is microseconds; the response must not carry nanoseconds.
        assertThat(order.createdAt()).isEqualTo(Instant.parse("2026-12-28T10:15:30.123456Z"));
    }

    @Test
    void rejectsDuplicateSkuBeforeCallingProductService() {
        assertThatThrownBy(() -> service.place(request(item("BOOK-001", 1), item("BOOK-001", 2))))
                .isInstanceOf(DuplicateSkuException.class);

        verifyNoInteractions(products, repository);
    }

    @Test
    void rejectsUnknownSkusAndSavesNothing() {
        given(products.findBySkus(any())).willReturn(List.of(
                new ProductSnapshot("BOOK-001", "Book", new BigDecimal("19.95"))));

        assertThatThrownBy(() -> service.place(request(item("BOOK-001", 1), item("GHOST-1", 1), item("GHOST-2", 1))))
                .isInstanceOfSatisfying(UnknownProductsException.class,
                        exception -> assertThat(exception.skus()).containsExactly("GHOST-1", "GHOST-2"));

        verify(repository, never()).save(any());
    }

    @Test
    void savesNothingWhenProductServiceIsUnavailable() {
        given(products.findBySkus(any())).willThrow(new ProductServiceUnavailableException(new RuntimeException()));

        assertThatThrownBy(() -> service.place(request(item("BOOK-001", 1))))
                .isInstanceOf(ProductServiceUnavailableException.class);

        verify(repository, never()).save(any());
    }

    private static PlaceOrderRequest request(PlaceOrderRequest.Item... items) {
        return new PlaceOrderRequest(List.of(items));
    }

    private static PlaceOrderRequest.Item item(String sku, int quantity) {
        return new PlaceOrderRequest.Item(sku, quantity);
    }
}
