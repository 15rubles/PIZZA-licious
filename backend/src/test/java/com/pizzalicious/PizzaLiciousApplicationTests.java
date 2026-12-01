package com.pizzalicious;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

class PizzaLiciousApplicationTests extends IntegrationTest {
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void contextLoadsAndToppingsAreSeeded() {
        Integer toppings = jdbc.queryForObject("SELECT count(*) FROM toppings", Integer.class);
        assertThat(toppings).isEqualTo(28);
    }

    @Test
    void kitchenAccountIsCreatedOnStartup() {
        String role = jdbc.queryForObject("SELECT role FROM users WHERE email = ?", String.class, KITCHEN_EMAIL);
        assertThat(role).isEqualTo("EMPLOYEE");
    }
}
