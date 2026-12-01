package com.pizzalicious.controller;

import com.pizzalicious.IntegrationTest;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderFlowIntegrationTest extends IntegrationTest {
    @Test
    void fullOrderFromEmptyCartToReceipt() throws Exception {
        MockHttpSession customer = registerCustomer();
        long orderId = createOrder(customer);
        String order = "/api/orders/" + orderId;

        postAs(customer, order + "/pizzas", Map.of(
                "size", "LARGE", "crust", "THIN",
                "toppings", List.of(
                        Map.of("name", "pepperoni", "extra", true),
                        Map.of("name", "mozzarella", "extra", false),
                        Map.of("name", "marinara", "extra", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].price").value(23.25));

        postAs(customer, order + "/pizzas", Map.of("signature", "margherita", "size", "LARGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[1].name").value("Margherita"))
                .andExpect(jsonPath("$.items[1].price").value(18.75));

        postAs(customer, order + "/drinks", Map.of("size", "MEDIUM", "flavor", "COLA"))
                .andExpect(status().isOk());
        postAs(customer, order + "/garlic-knots", Map.of("quantity", 2))
                .andExpect(status().isOk());

        postAs(customer, order + "/promo", Map.of("code", "pizza10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(47.5))
                .andExpect(jsonPath("$.discount").value(4.75))
                .andExpect(jsonPath("$.total").value(42.75))
                .andExpect(jsonPath("$.promoCode").value("PIZZA10"));

        JsonNode placed = body(postAs(customer, order + "/checkout", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.items[*].name")
                        .value(contains("Custom Pizza", "Margherita", "Medium Cola", "Garlic Knots x2")))
                .andExpect(jsonPath("$.history[0].to").value("PLACED"))
                .andExpect(jsonPath("$.receiptNumber").exists()));
        assertThat(placed.get("placedAt").isNull()).isFalse();

        JsonNode receipt = body(getAs(customer, order + "/receipt")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.snapshot.total").value(42.75))
                .andExpect(jsonPath("$.snapshot.discounts[0].description").value("PIZZA10 (10% off)"))
                .andExpect(jsonPath("$.text").value(containsString("TOTAL"))));

        String fileName = receipt.get("fileName").asText();
        assertThat(fileName).matches("\\d{8}-\\d{6}(-\\d+)?\\.txt");
        assertThat(Files.readString(Path.of("target/test-receipts", fileName))).contains("$42.75");

        getAs(customer, order + "/receipt?format=txt")
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(header().string("Content-Disposition", containsString(fileName)));
    }

    @Test
    void emptyOrderCannotBeCheckedOut() throws Exception {
        MockHttpSession customer = registerCustomer();
        long orderId = createOrder(customer);

        postAs(customer, "/api/orders/" + orderId + "/checkout", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Your order is empty"));
    }

    @Test
    void drinkOnlyOrderIsAllowed() throws Exception {
        MockHttpSession customer = registerCustomer();
        long orderId = createOrder(customer);
        postAs(customer, "/api/orders/" + orderId + "/drinks", Map.of("size", "SMALL", "flavor", "LEMONADE"));

        postAs(customer, "/api/orders/" + orderId + "/checkout", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2.0));
    }

    @Test
    void customizedSignaturePizzaSurvivesReload() throws Exception {
        MockHttpSession customer = registerCustomer();
        long orderId = createOrder(customer);

        postAs(customer, "/api/orders/" + orderId + "/pizzas", Map.of(
                "signature", "margherita",
                "stuffedCrust", true,
                "toppings", List.of(
                        Map.of("name", "mozzarella", "extra", true),
                        Map.of("name", "basil", "extra", false))))
                .andExpect(status().isOk());

        getAs(customer, "/api/orders/" + orderId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].name").value("Margherita"))
                .andExpect(jsonPath("$.items[0].price").value(17.1))
                .andExpect(jsonPath("$.items[0].details").value(hasItem("Cheese: mozzarella (extra)")))
                .andExpect(jsonPath("$.items[0].details").value(not(hasItem(containsString("tomatoes")))));
    }

    @Test
    void itemsCanBeRemovedFromADraft() throws Exception {
        MockHttpSession customer = registerCustomer();
        long orderId = createOrder(customer);
        postAs(customer, "/api/orders/" + orderId + "/garlic-knots", null);
        JsonNode order = body(postAs(customer, "/api/orders/" + orderId + "/drinks",
                Map.of("size", "LARGE", "flavor", "ROOT_BEER")));
        long knotsId = order.get("items").get(0).get("id").asLong();

        deleteAs(customer, "/api/orders/" + orderId + "/items/" + knotsId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Large Root Beer"))
                .andExpect(jsonPath("$.total").value(3.0));
    }

    @Test
    void placedOrderCannotBeChanged() throws Exception {
        MockHttpSession customer = registerCustomer();
        long orderId = placeSimpleOrder(customer).get("id").asLong();

        postAs(customer, "/api/orders/" + orderId + "/drinks", Map.of("size", "SMALL", "flavor", "COLA"))
                .andExpect(status().isBadRequest());
        postAs(customer, "/api/orders/" + orderId + "/checkout", null)
                .andExpect(status().isConflict());
    }

    @Test
    void cancellingADraftDeletesIt() throws Exception {
        MockHttpSession customer = registerCustomer();
        long orderId = createOrder(customer);

        deleteAs(customer, "/api/orders/" + orderId).andExpect(status().isNoContent());
        getAs(customer, "/api/orders/" + orderId).andExpect(status().isNotFound());
    }

    @Test
    void cancellingAPlacedOrderKeepsItAsCancelled() throws Exception {
        MockHttpSession customer = registerCustomer();
        long orderId = placeSimpleOrder(customer).get("id").asLong();

        deleteAs(customer, "/api/orders/" + orderId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void customersCannotSeeEachOthersOrders() throws Exception {
        MockHttpSession alice = registerCustomer();
        MockHttpSession bob = registerCustomer();
        long aliceOrder = createOrder(alice);

        getAs(bob, "/api/orders/" + aliceOrder).andExpect(status().isNotFound());
        postAs(bob, "/api/orders/" + aliceOrder + "/garlic-knots", null).andExpect(status().isNotFound());
        getAs(bob, "/api/orders/mine")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void badPizzaRequestsAre400() throws Exception {
        MockHttpSession customer = registerCustomer();
        String pizzas = "/api/orders/" + createOrder(customer) + "/pizzas";

        postAs(customer, pizzas, Map.of("crust", "THIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Choose a pizza size"));
        postAs(customer, pizzas, Map.of("size", "LARGE", "crust", "THIN",
                "toppings", List.of(Map.of("name", "gold flakes", "extra", false))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Unknown topping: gold flakes"));
        postAs(customer, pizzas, Map.of("size", "HUGE", "crust", "THIN"))
                .andExpect(status().isBadRequest());
        postAs(customer, pizzas, Map.of("signature", "hawaiian"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void drinkNeedsSizeAndFlavor() throws Exception {
        MockHttpSession customer = registerCustomer();

        postAs(customer, "/api/orders/" + createOrder(customer) + "/drinks", Map.of("size", "SMALL"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.flavor").exists());
    }

    @Test
    void unknownPromoCodeIs400() throws Exception {
        MockHttpSession customer = registerCustomer();

        postAs(customer, "/api/orders/" + createOrder(customer) + "/promo", Map.of("code", "FREEPIZZA"))
                .andExpect(status().isBadRequest());
    }
}
