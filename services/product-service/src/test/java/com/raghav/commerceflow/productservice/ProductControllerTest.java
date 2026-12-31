package com.raghav.commerceflow.productservice;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web-layer slice with a mocked service: runs in the default build without PostgreSQL. */
@WebMvcTest(controllers = ProductController.class, properties = {
        "PRODUCT_CONFIG_IMPORT=optional:classpath:/absent-product-test.properties",
        "spring.cloud.config.enabled=false"
})
class ProductControllerTest {
    private static final ProductResponse BOOK =
            new ProductResponse(1, "BOOK-001", "Book", new BigDecimal("19.95"));

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ProductService service;

    @Test
    void findsProductsBySkusInOneRequest() throws Exception {
        given(service.findBySkus(List.of("BOOK-001", "MISSING"))).willReturn(List.of(BOOK));

        mvc.perform(get("/api/products/by-sku").param("skus", "BOOK-001,MISSING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].sku").value("BOOK-001"))
                .andExpect(jsonPath("$[0].price").value(19.95));
    }

    @Test
    void bySkuIsNotMistakenForProductId() throws Exception {
        given(service.findBySkus(any())).willReturn(List.of());

        mvc.perform(get("/api/products/by-sku").param("skus", "X")).andExpect(status().isOk());
        verify(service, never()).find(anyLong());
    }

    @Test
    void rejectsMissingEmptyOrTooManySkus() throws Exception {
        String fiftyOne = String.join(",", IntStream.rangeClosed(0, 50).mapToObj(i -> "SKU-" + i).toList());

        mvc.perform(get("/api/products/by-sku")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/products/by-sku").param("skus", "")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/products/by-sku").param("skus", fiftyOne)).andExpect(status().isBadRequest());
        verify(service, never()).findBySkus(any());
    }

    @Test
    void createsProductWithRelativeLocation() throws Exception {
        given(service.create(any())).willReturn(BOOK);

        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"BOOK-001\",\"name\":\"Book\",\"price\":19.95}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/products/1"));
    }

    @Test
    void rejectsInvalidCreateRequest() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"bad sku\",\"name\":\"\",\"price\":1.234}"))
                .andExpect(status().isBadRequest());
        verify(service, never()).create(any());
    }

    @Test
    void returnsProblemDetailForMissingProduct() throws Exception {
        given(service.find(99)).willThrow(new ProductNotFoundException(99));

        mvc.perform(get("/api/products/99"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Product 99 was not found."));
    }

    @Test
    void rejectsOutOfRangePaging() throws Exception {
        mvc.perform(get("/api/products").param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/products").param("page", "-1")).andExpect(status().isBadRequest());
    }
}
