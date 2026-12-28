package com.raghav.commerceflow.inventoryservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web-layer slice: only MVC infrastructure, the controller and the advice are started.
 * The service is a mock, so these tests need no database, Config Server or Eureka.
 */
@WebMvcTest(controllers = InventoryController.class, properties = {
        "INVENTORY_CONFIG_IMPORT=optional:classpath:/absent-inventory-test.properties",
        "spring.cloud.config.enabled=false"
})
class InventoryControllerTest {
    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private InventoryService service;

    @Test
    void setsStockAndReturnsCurrentValue() throws Exception {
        given(service.setStock("BOOK-001", 25)).willReturn(new StockResponse("BOOK-001", 25));

        putStock("BOOK-001", "{\"quantity\":25}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("BOOK-001"))
                .andExpect(jsonPath("$.quantity").value(25));
    }

    @Test
    void acceptsZeroAndSkuWithDotsUnderscoresAndHyphens() throws Exception {
        given(service.setStock("book.v2_a-1", 0)).willReturn(new StockResponse("book.v2_a-1", 0));

        putStock("book.v2_a-1", "{\"quantity\":0}").andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("book.v2_a-1"));
    }

    @Test
    void rejectsInvalidQuantityWithoutCallingService() throws Exception {
        putStock("BOOK-001", "{\"quantity\":-1}").andExpect(status().isBadRequest());
        putStock("BOOK-001", "{}").andExpect(status().isBadRequest());
        putStock("BOOK-001", "{\"quantity\":1.5}").andExpect(status().isBadRequest());
        putStock("BOOK-001", "not-json").andExpect(status().isBadRequest());

        verify(service, never()).setStock(anyString(), anyInt());
    }

    @Test
    void rejectsInvalidSkuWithoutCallingService() throws Exception {
        putStock("-starts-with-hyphen", "{\"quantity\":1}").andExpect(status().isBadRequest());
        putStock("A".repeat(65), "{\"quantity\":1}").andExpect(status().isBadRequest());
        mvc.perform(get("/api/inventory/{sku}", "bad sku")).andExpect(status().isBadRequest());

        verify(service, never()).setStock(anyString(), anyInt());
        verify(service, never()).find(anyString());
    }

    @Test
    void returnsStockForKnownSku() throws Exception {
        given(service.find("BOOK-001")).willReturn(new StockResponse("BOOK-001", 7));

        mvc.perform(get("/api/inventory/{sku}", "BOOK-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(7));
    }

    @Test
    void returnsProblemDetailForUnknownSku() throws Exception {
        given(service.find("MISSING")).willThrow(new StockNotFoundException("MISSING"));

        mvc.perform(get("/api/inventory/{sku}", "MISSING"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("No stock record exists for SKU MISSING."));
    }

    private ResultActions putStock(String sku, String json) throws Exception {
        return mvc.perform(put("/api/inventory/{sku}", sku).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
