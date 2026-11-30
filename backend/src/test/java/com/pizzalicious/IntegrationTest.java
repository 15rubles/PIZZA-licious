package com.pizzalicious;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.receipts-dir=target/test-receipts",
        "app.employee.email=" + IntegrationTest.KITCHEN_EMAIL,
        "app.employee.password=" + IntegrationTest.KITCHEN_PASSWORD,
        "app.employee.name=Kitchen"
})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {
    protected static final String KITCHEN_EMAIL = "kitchen@test.dev";
    protected static final String KITCHEN_PASSWORD = "kitchen-test-password";
    protected static final String CUSTOMER_PASSWORD = "customer-password";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper objectMapper;

    protected MockHttpSession registerCustomer() throws Exception {
        return registerCustomer("customer-" + UUID.randomUUID() + "@test.dev");
    }

    protected MockHttpSession registerCustomer(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", CUSTOMER_PASSWORD, "name", "Test Customer"))))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    protected MockHttpSession loginKitchen() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", KITCHEN_EMAIL, "password", KITCHEN_PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    protected ResultActions getAs(MockHttpSession session, String url) throws Exception {
        return mvc.perform(get(url).session(session));
    }

    protected ResultActions postAs(MockHttpSession session, String url, Object body) throws Exception {
        var request = post(url).session(session).with(csrf());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        return mvc.perform(request);
    }

    protected ResultActions patchAs(MockHttpSession session, String url, Object body) throws Exception {
        return mvc.perform(patch(url).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    protected ResultActions deleteAs(MockHttpSession session, String url) throws Exception {
        return mvc.perform(delete(url).session(session).with(csrf()));
    }

    protected long createOrder(MockHttpSession customer) throws Exception {
        return body(postAs(customer, "/api/orders", null).andExpect(status().isCreated())).get("id").asLong();
    }

    protected JsonNode placeSimpleOrder(MockHttpSession customer) throws Exception {
        long orderId = createOrder(customer);
        postAs(customer, "/api/orders/" + orderId + "/garlic-knots", null).andExpect(status().isOk());
        return body(postAs(customer, "/api/orders/" + orderId + "/checkout", null).andExpect(status().isOk()));
    }

    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    protected JsonNode body(ResultActions actions) throws Exception {
        return objectMapper.readTree(actions.andReturn().getResponse().getContentAsString());
    }
}
