package com.pizzalicious.model;

import com.pizzalicious.model.Pizza.CrustType;
import com.pizzalicious.model.Pizza.PizzaSize;
import com.pizzalicious.model.Topping.ToppingCatalog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class PizzaPricingTest {
    private static Pizza plain(PizzaSize size) {
        return Pizza.builder().size(size).crust(CrustType.REGULAR).build();
    }

    @ParameterizedTest
    @CsvSource({"PERSONAL, 8.50", "MEDIUM, 12.00", "LARGE, 16.50"})
    void crustPriceDependsOnSize(PizzaSize size, String expected) {
        assertThat(plain(size).getPrice()).isEqualTo(Money.of(expected));
    }

    @ParameterizedTest
    @EnumSource(CrustType.class)
    void allCrustTypesCostTheSame(CrustType crust) {
        Pizza pizza = Pizza.builder().size(PizzaSize.MEDIUM).crust(crust).build();
        assertThat(pizza.getPrice()).isEqualTo(Money.of("12.00"));
    }

    @ParameterizedTest
    @CsvSource({"PERSONAL, 1.00, 0.50", "MEDIUM, 2.00, 1.00", "LARGE, 3.00, 1.50"})
    void meatAndExtraMeat(PizzaSize size, String meat, String extraMeat) {
        var pepperoni = ToppingCatalog.get("pepperoni");
        assertThat(pepperoni.priceFor(size, false)).isEqualTo(Money.of(meat));
        assertThat(pepperoni.priceFor(size, true)).isEqualTo(Money.of(meat).add(Money.of(extraMeat)));
    }

    @ParameterizedTest
    @CsvSource({"PERSONAL, 0.75, 0.30", "MEDIUM, 1.50, 0.60", "LARGE, 2.25, 0.90"})
    void cheeseAndExtraCheese(PizzaSize size, String cheese, String extraCheese) {
        var feta = ToppingCatalog.get("feta");
        assertThat(feta.priceFor(size, false)).isEqualTo(Money.of(cheese));
        assertThat(feta.priceFor(size, true)).isEqualTo(Money.of(cheese).add(Money.of(extraCheese)));
    }

    @ParameterizedTest
    @CsvSource({"mushrooms", "pineapple", "marinara", "olive oil", "red pepper", "parmesan packet"})
    void regularToppingsSaucesAndSidesAreIncludedEvenAsExtra(String name) {
        var topping = ToppingCatalog.get(name);
        for (PizzaSize size : PizzaSize.values()) {
            assertThat(topping.priceFor(size, false)).isEqualTo(Money.ZERO);
            assertThat(topping.priceFor(size, true)).isEqualTo(Money.ZERO);
        }
    }

    @ParameterizedTest
    @CsvSource({"PERSONAL, 10.50", "MEDIUM, 15.00", "LARGE, 20.50"})
    void stuffedCrustAddsSizeBasedPrice(PizzaSize size, String expected) {
        Pizza pizza = Pizza.builder().size(size).crust(CrustType.THIN).stuffedCrust(true).build();
        assertThat(pizza.getPrice()).isEqualTo(Money.of(expected));
    }

    @Test
    void fullyLoadedLargePizza() {
        Pizza pizza = Pizza.builder()
                .size(PizzaSize.LARGE)
                .crust(CrustType.THICK)
                .extra("pepperoni")
                .topping("bacon")
                .extra("mozzarella")
                .topping("mushrooms")
                .topping("marinara")
                .stuffedCrust(true)
                .build();

        assertThat(pizza.getPrice()).isEqualTo(Money.of("31.15"));
    }

    @Test
    void priceFollowsSizeChange() {
        Pizza pizza = Pizza.builder().size(PizzaSize.PERSONAL).crust(CrustType.THIN).topping("ham").build();
        assertThat(pizza.getPrice()).isEqualTo(Money.of("9.50"));

        pizza.setSize(PizzaSize.LARGE);

        assertThat(pizza.getPrice()).isEqualTo(Money.of("19.50"));
    }
}
