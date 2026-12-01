package com.pizzalicious.controller;

import com.pizzalicious.IntegrationTest;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.web.support.WebTestUtils;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends IntegrationTest {
    @Test
    void registerLogsYouInAsCustomer() throws Exception {
        String email = "new-" + UUID.randomUUID() + "@test.dev";
        MockHttpSession session = registerCustomer(email);

        getAs(session, "/api/auth/me")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void emailIsCaseInsensitiveAndUnique() throws Exception {
        String email = "dup-" + UUID.randomUUID() + "@test.dev";
        registerCustomer(email);

        mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email.toUpperCase(), "password", "another-password", "name", "X"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Email already registered"));
    }

    @Test
    void registerValidatesFields() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "not-an-email", "password", "short", "name", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void wrongPasswordIs401() throws Exception {
        String email = "pw-" + UUID.randomUUID() + "@test.dev";
        registerCustomer(email);

        mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Wrong email or password"));
    }

    @Test
    void anonymousUsersGet401() throws Exception {
        mvc.perform(get("/api/orders/mine")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void menuIsPublic() throws Exception {
        mvc.perform(get("/api/menu")).andExpect(status().isOk());
    }

    @Test
    void customersCannotUseTheKitchenApi() throws Exception {
        getAs(registerCustomer(), "/api/kitchen/orders").andExpect(status().isForbidden());
    }

    @Test
    void employeesCannotPlaceCustomerOrders() throws Exception {
        postAs(loginKitchen(), "/api/orders", null).andExpect(status().isForbidden());
    }

    @Test
    void postWithoutCsrfTokenIsRejected() throws Exception {
        MockHttpSession session = registerCustomer();
        mvc.perform(post("/api/orders").session(session)).andExpect(status().isForbidden());
    }

    @Test
    void csrfEndpointSetsTheCookie() throws Exception {
        mvc.perform(get("/api/auth/csrf").with(request -> {
                    WebTestUtils.setCsrfTokenRepository(request, CookieCsrfTokenRepository.withHttpOnlyFalse());
                    return request;
                }))
                .andExpect(status().isNoContent())
                .andExpect(cookie().exists("XSRF-TOKEN"));
    }

    @Test
    void logoutReturns204() throws Exception {
        postAs(registerCustomer(), "/api/auth/logout", null).andExpect(status().isNoContent());
    }
}
