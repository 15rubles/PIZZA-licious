package com.pizzalicious.controller;

import com.pizzalicious.IntegrationTest;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class KitchenIntegrationTest extends IntegrationTest {
    @Test
    void placedOrdersShowUpInTheQueueButDraftsDoNot() throws Exception {
        MockHttpSession customer = registerCustomer();
        long placedId = placeSimpleOrder(customer).get("id").asLong();
        long draftId = createOrder(customer);
        MockHttpSession kitchen = loginKitchen();

        List<Long> queueIds = ids(body(getAs(kitchen, "/api/kitchen/orders").andExpect(status().isOk())));

        assertThat(queueIds).contains(placedId).doesNotContain(draftId);
        getAs(kitchen, "/api/kitchen/orders/" + draftId).andExpect(status().isNotFound());
    }

    @Test
    void queueCanBeFilteredByStatus() throws Exception {
        long orderId = placeSimpleOrder(registerCustomer()).get("id").asLong();
        MockHttpSession kitchen = loginKitchen();

        assertThat(ids(body(getAs(kitchen, "/api/kitchen/orders?status=PLACED")))).contains(orderId);
        assertThat(ids(body(getAs(kitchen, "/api/kitchen/orders?status=READY")))).doesNotContain(orderId);
    }

    @Test
    void kitchenMovesOrderThroughEveryStatusAndHistoryIsRecorded() throws Exception {
        MockHttpSession customer = registerCustomer();
        long orderId = placeSimpleOrder(customer).get("id").asLong();
        MockHttpSession kitchen = loginKitchen();

        for (String expected : List.of("PREPARING", "BAKING", "READY", "COMPLETED")) {
            advance(kitchen, orderId).andExpect(jsonPath("$.status").value(expected));
        }

        getAs(customer, "/api/orders/" + orderId)
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.history.length()").value(5))
                .andExpect(jsonPath("$.history[1].from").value("PLACED"))
                .andExpect(jsonPath("$.history[1].to").value("PREPARING"))
                .andExpect(jsonPath("$.history[1].changedBy").value("Kitchen"));
    }

    @Test
    void staleVersionIsRejectedWith409() throws Exception {
        long orderId = placeSimpleOrder(registerCustomer()).get("id").asLong();
        MockHttpSession kitchen = loginKitchen();
        long seenVersion = currentVersion(kitchen, orderId);

        patchAs(kitchen, "/api/kitchen/orders/" + orderId + "/status",
                Map.of("action", "ADVANCE", "version", seenVersion))
                .andExpect(status().isOk());

        patchAs(kitchen, "/api/kitchen/orders/" + orderId + "/status",
                Map.of("action", "ADVANCE", "version", seenVersion))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Order changed by someone else"));
    }

    @Test
    void cannotCancelOnceBakingStarted() throws Exception {
        long orderId = placeSimpleOrder(registerCustomer()).get("id").asLong();
        MockHttpSession kitchen = loginKitchen();
        advance(kitchen, orderId);
        advance(kitchen, orderId);

        patchAs(kitchen, "/api/kitchen/orders/" + orderId + "/status",
                Map.of("action", "CANCEL", "version", currentVersion(kitchen, orderId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Illegal status change"));
    }

    @Test
    void cancelledOrderCannotBeAdvanced() throws Exception {
        MockHttpSession customer = registerCustomer();
        long orderId = placeSimpleOrder(customer).get("id").asLong();
        deleteAs(customer, "/api/orders/" + orderId).andExpect(status().isOk());
        MockHttpSession kitchen = loginKitchen();

        patchAs(kitchen, "/api/kitchen/orders/" + orderId + "/status",
                Map.of("action", "ADVANCE", "version", currentVersion(kitchen, orderId)))
                .andExpect(status().isConflict());
    }

    @Test
    void statusChangeNeedsActionAndVersion() throws Exception {
        long orderId = placeSimpleOrder(registerCustomer()).get("id").asLong();

        patchAs(loginKitchen(), "/api/kitchen/orders/" + orderId + "/status", Map.of("action", "ADVANCE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.version").exists());
    }

    private org.springframework.test.web.servlet.ResultActions advance(MockHttpSession kitchen, long orderId)
            throws Exception {
        return patchAs(kitchen, "/api/kitchen/orders/" + orderId + "/status",
                Map.of("action", "ADVANCE", "version", currentVersion(kitchen, orderId)))
                .andExpect(status().isOk());
    }

    private long currentVersion(MockHttpSession kitchen, long orderId) throws Exception {
        return body(getAs(kitchen, "/api/kitchen/orders/" + orderId).andExpect(status().isOk()))
                .get("version").asLong();
    }

    private static List<Long> ids(JsonNode orders) {
        List<Long> ids = new ArrayList<>();
        orders.forEach(o -> ids.add(o.get("id").asLong()));
        return ids;
    }
}
