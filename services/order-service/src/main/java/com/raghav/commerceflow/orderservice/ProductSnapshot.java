package com.raghav.commerceflow.orderservice;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Order Service's own view of a product, as returned by Product Service.
 * Tolerant reader: fields Order does not need (such as Product's database id) are ignored,
 * so Product Service can add fields without breaking this client.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record ProductSnapshot(String sku, String name, BigDecimal price) {
}
