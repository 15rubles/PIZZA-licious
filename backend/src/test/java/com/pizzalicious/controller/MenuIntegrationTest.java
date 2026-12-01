package com.pizzalicious.controller;

import com.pizzalicious.IntegrationTest;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MenuIntegrationTest extends IntegrationTest {
    @Test
    void menuHasPricesFromTheDomain() throws Exception {
        mvc.perform(get("/api/menu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sizes.length()").value(3))
                .andExpect(jsonPath("$.sizes[2].code").value("LARGE"))
                .andExpect(jsonPath("$.sizes[2].crustPrice").value(16.5))
                .andExpect(jsonPath("$.crusts.length()").value(4))
                .andExpect(jsonPath("$.toppings.MEAT.length()").value(6))
                .andExpect(jsonPath("$.toppings.MEAT[0].name").value("pepperoni"))
                .andExpect(jsonPath("$.toppings.MEAT[0].price.LARGE").value(3.0))
                .andExpect(jsonPath("$.toppings.MEAT[0].priceWithExtra.LARGE").value(4.5))
                .andExpect(jsonPath("$.toppings.REGULAR[0].premium").value(false))
                .andExpect(jsonPath("$.drinkSizes[1].price").value(2.5))
                .andExpect(jsonPath("$.garlicKnotsPrice").value(1.5))
                .andExpect(jsonPath("$.signaturePizzas[0].key").value("margherita"))
                .andExpect(jsonPath("$.signaturePizzas[0].price").value(13.5));
    }
}
