package com.raghav.commerceflow.productservice;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface ProductRepository extends JpaRepository<Product, Long> {
    // One "WHERE sku IN (...)" query, served by the uk_products_sku unique index.
    List<Product> findBySkuIn(Collection<String> skus);
}
