package com.raghav.commerceflow.productservice;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ProductService {
    private final ProductRepository repository;

    ProductService(ProductRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        return ProductResponse.from(repository.save(new Product(request.sku(), request.name(), request.price())));
    }

    @Transactional(readOnly = true)
    public ProductResponse find(long id) {
        return repository.findById(id).map(ProductResponse::from)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    /** Returns the products that exist, sorted by SKU; unknown SKUs are simply absent. */
    @Transactional(readOnly = true)
    public List<ProductResponse> findBySkus(Collection<String> skus) {
        return repository.findBySkuIn(Set.copyOf(skus)).stream()
                .map(ProductResponse::from)
                .sorted(Comparator.comparing(ProductResponse::sku))
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductPage list(int page, int size) {
        return ProductPage.from(repository.findAll(PageRequest.of(page, size, Sort.by("id")))
                .map(ProductResponse::from));
    }
}
