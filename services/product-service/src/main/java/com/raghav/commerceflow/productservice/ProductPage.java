package com.raghav.commerceflow.productservice;

import java.util.List;

import org.springframework.data.domain.Page;

public record ProductPage(List<ProductResponse> items, int page, int size, long totalElements, int totalPages) {
    static ProductPage from(Page<ProductResponse> result) {
        return new ProductPage(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }
}
