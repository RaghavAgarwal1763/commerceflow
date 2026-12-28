package com.raghav.commerceflow.orderservice;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface OrderRepository extends JpaRepository<Order, Long> {
    /** Loads the order and its lines in one query instead of a lazy second query (N+1). */
    @EntityGraph(attributePaths = "lines")
    Optional<Order> findWithLinesById(long id);
}
