package com.raghav.commerceflow.orderservice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web-layer slice: checks HTTP status codes and JSON shapes with a mocked OrderService. */
@WebMvcTest(controllers = OrderController.class, properties = {
        "ORDER_CONFIG_IMPORT=optional:classpath:/absent-order-test.properties",
        "spring.cloud.config.enabled=false"
})
class OrderControllerTest {
    private static final OrderResponse ORDER = new OrderResponse(7, "PENDING", new BigDecimal("39.90"),
            Instant.parse("2026-12-28T10:15:30Z"),
            List.of(new OrderResponse.Line("BOOK-001", "Book", new BigDecimal("19.95"), 2, new BigDecimal("39.90"))));

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private OrderService service;

    @Test
    void placesOrderWithRelativeLocation() throws Exception {
        given(service.place(new PlaceOrderRequest(List.of(new PlaceOrderRequest.Item("BOOK-001", 2)))))
                .willReturn(ORDER);

        place("{\"items\":[{\"sku\":\"BOOK-001\",\"quantity\":2}]}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/orders/7"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(39.90))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(19.95));
    }

    @Test
    void rejectsInvalidRequestsWithoutCallingService() throws Exception {
        String tooManyItems = IntStream.rangeClosed(1, 21)
                .mapToObj(i -> "{\"sku\":\"SKU-" + i + "\",\"quantity\":1}")
                .collect(Collectors.joining(",", "{\"items\":[", "]}"));

        place("{}").andExpect(status().isBadRequest());
        place("{\"items\":[]}").andExpect(status().isBadRequest());
        place("{\"items\":[null]}").andExpect(status().isBadRequest());
        place("{\"items\":[{\"sku\":\"BOOK-001\",\"quantity\":0}]}").andExpect(status().isBadRequest());
        place("{\"items\":[{\"sku\":\"BOOK-001\",\"quantity\":1001}]}").andExpect(status().isBadRequest());
        place("{\"items\":[{\"sku\":\"BOOK-001\",\"quantity\":1.5}]}").andExpect(status().isBadRequest());
        place("{\"items\":[{\"sku\":\"bad sku\",\"quantity\":1}]}").andExpect(status().isBadRequest());
        place(tooManyItems).andExpect(status().isBadRequest());

        verify(service, never()).place(any());
    }

    @Test
    void duplicateSkuIsBadRequest() throws Exception {
        given(service.place(any())).willThrow(new DuplicateSkuException("BOOK-001"));

        place("{\"items\":[{\"sku\":\"BOOK-001\",\"quantity\":1},{\"sku\":\"BOOK-001\",\"quantity\":1}]}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void unknownSkusAreUnprocessableAndListed() throws Exception {
        given(service.place(any())).willThrow(new UnknownProductsException(List.of("GHOST-1")));

        place("{\"items\":[{\"sku\":\"GHOST-1\",\"quantity\":1}]}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.unknownSkus[0]").value("GHOST-1"));
    }

    @Test
    void productServiceOutageIsServiceUnavailable() throws Exception {
        given(service.place(any())).willThrow(new ProductServiceUnavailableException(new RuntimeException("boom")));

        place("{\"items\":[{\"sku\":\"BOOK-001\",\"quantity\":1}]}")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Product Service is unavailable; try again later."));
    }

    @Test
    void findsOrderOrReturnsNotFound() throws Exception {
        given(service.find(7)).willReturn(ORDER);
        given(service.find(8)).willThrow(new OrderNotFoundException(8));

        mvc.perform(get("/api/orders/7")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(7));
        mvc.perform(get("/api/orders/8")).andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/0")).andExpect(status().isBadRequest());
    }

    private ResultActions place(String json) throws Exception {
        return mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
