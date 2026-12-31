package com.raghav.commerceflow.orderservice;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OrderService {
    private final OrderRepository repository;
    private final ProductClient products;
    private final Clock clock;

    OrderService(OrderRepository repository, ProductClient products, Clock clock) {
        this.repository = repository;
        this.products = products;
        this.clock = clock;
    }

    /**
     * Deliberately NOT @Transactional. The Product Service call can take up to the read
     * timeout; inside a transaction it would hold a pooled database connection the whole
     * time. The only write, repository.save, runs in its own short transaction.
     */
    public OrderResponse place(PlaceOrderRequest request) {
        Set<String> skus = new LinkedHashSet<>();
        for (PlaceOrderRequest.Item item : request.items()) {
            if (!skus.add(item.sku())) {
                throw new DuplicateSkuException(item.sku());
            }
        }

        Map<String, ProductSnapshot> found = products.findBySkus(skus).stream()
                .collect(Collectors.toMap(ProductSnapshot::sku, Function.identity(), (first, ignored) -> first));
        List<String> unknown = skus.stream().filter(sku -> !found.containsKey(sku)).toList();
        if (!unknown.isEmpty()) {
            throw new UnknownProductsException(unknown);
        }

        List<Order.PricedLine> lines = request.items().stream().map(item -> {
            ProductSnapshot product = found.get(item.sku());
            return new Order.PricedLine(product.sku(), product.name(), product.price(), item.quantity());
        }).toList();

        // PostgreSQL stores microseconds; truncating keeps the response equal to what a later GET returns.
        Order order = Order.place(lines, clock.instant().truncatedTo(ChronoUnit.MICROS));
        return OrderResponse.from(repository.save(order));
    }

    @Transactional(readOnly = true)
    public OrderResponse find(long id) {
        return repository.findWithLinesById(id).map(OrderResponse::from)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }
}
