package com.raghav.commerceflow.productservice;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
class ProductController {
    private final ProductService service;

    ProductController(ProductService service) {
        this.service = service;
    }

    @PostMapping
    ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        ProductResponse product = service.create(request);
        return ResponseEntity.created(URI.create("/api/products/" + product.id())).body(product);
    }

    @GetMapping("/{id}")
    ProductResponse find(@PathVariable @Min(1) long id) {
        return service.find(id);
    }

    /** Batch lookup for other services: one call instead of one call per SKU. */
    @GetMapping("/by-sku")
    List<ProductResponse> findBySkus(
            @RequestParam @NotEmpty @Size(max = 50) List<@NotBlank @Size(max = 64) String> skus) {
        return service.findBySkus(skus);
    }

    @GetMapping
    ProductPage list(@RequestParam(defaultValue = "0") @Min(0) @Max(1_000_000) int page,
                     @RequestParam(defaultValue = "${commerceflow.product.page-size:20}") @Min(1) @Max(100) int size) {
        return service.list(page, size);
    }
}
