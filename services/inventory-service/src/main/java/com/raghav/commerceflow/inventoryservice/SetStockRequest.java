package com.raghav.commerceflow.inventoryservice;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

// Integer, not int: a missing "quantity" must be rejected, not silently treated as 0.
public record SetStockRequest(@NotNull @PositiveOrZero Integer quantity) {
}
