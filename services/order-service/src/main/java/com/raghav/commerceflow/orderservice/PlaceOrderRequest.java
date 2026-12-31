package com.raghav.commerceflow.orderservice;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Clients send only SKUs and quantities; prices always come from Product Service. */
public record PlaceOrderRequest(@NotEmpty @Size(max = 20) List<@NotNull @Valid Item> items) {

    public record Item(
            @NotBlank @Size(max = 64) @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]*") String sku,
            @NotNull @Min(1) @Max(1000) Integer quantity) {
    }
}
