package com.pizzalicious.model;

import com.pizzalicious.model.OrderItem.Drink;
import com.pizzalicious.model.OrderItem.DrinkFlavor;
import com.pizzalicious.model.OrderItem.DrinkSize;
import com.pizzalicious.model.OrderItem.GarlicKnots;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SidesPricingTest {
    @ParameterizedTest
    @CsvSource({"SMALL, 2.00", "MEDIUM, 2.50", "LARGE, 3.00"})
    void drinkPriceDependsOnSize(DrinkSize size, String expected) {
        Drink drink = new Drink(size, DrinkFlavor.LEMONADE);
        assertThat(drink.getPrice()).isEqualTo(Money.of(expected));
    }

    @Test
    void drinkName() {
        assertThat(new Drink(DrinkSize.LARGE, DrinkFlavor.ROOT_BEER).getName()).isEqualTo("Large Root Beer");
    }

    @Test
    void garlicKnotsCost150Each() {
        assertThat(new GarlicKnots().getPrice()).isEqualTo(Money.of("1.50"));
        assertThat(new GarlicKnots(3).getPrice()).isEqualTo(Money.of("4.50"));
    }

    @Test
    void garlicKnotsNeedAtLeastOne() {
        assertThatThrownBy(() -> new GarlicKnots(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
