package com.pizzalicious.model;

import com.pizzalicious.model.OrderItem.ItemType;
import com.pizzalicious.model.Pizza.CrustType;
import com.pizzalicious.model.Pizza.PizzaSize;
import com.pizzalicious.model.Pizza.PizzaTopping;
import com.pizzalicious.model.Topping.ToppingCatalog;
import com.pizzalicious.model.Topping.ToppingCategory;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PizzaTest {
    @Test
    void builderRequiresSize() {
        assertThatThrownBy(() -> Pizza.builder().crust(CrustType.THIN).build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("size");
    }

    @Test
    void builderRequiresCrust() {
        assertThatThrownBy(() -> Pizza.builder().size(PizzaSize.LARGE).build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("crust");
    }

    @Test
    void sameToppingTwiceIsRejected() {
        Pizza pizza = Pizza.builder().size(PizzaSize.MEDIUM).crust(CrustType.REGULAR).topping("ham").build();

        assertThatThrownBy(() -> pizza.addTopping(ToppingCatalog.get("ham")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("extra");
    }

    @Test
    void unknownToppingIsRejected() {
        assertThatThrownBy(() -> Pizza.builder().topping("gold flakes"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void canRemoveAndMarkToppingsExtra() {
        Pizza pizza = Pizza.builder().size(PizzaSize.MEDIUM).crust(CrustType.REGULAR)
                .topping("ham").topping("feta").build();

        pizza.removeTopping("ham");
        pizza.setExtra("feta", true);

        assertThat(pizza.hasTopping("ham")).isFalse();
        assertThat(pizza.getToppings()).singleElement()
                .satisfies(t -> assertThat(t.extra()).isTrue());
    }

    @Test
    void replaceToppingsSwapsTheWholeList() {
        Pizza pizza = Pizza.builder().size(PizzaSize.MEDIUM).crust(CrustType.REGULAR)
                .topping("ham").build();

        pizza.replaceToppings(java.util.List.of(
                new PizzaTopping(ToppingCatalog.get("bacon"), true),
                new PizzaTopping(ToppingCatalog.get("pesto"), false)));

        assertThat(pizza.getToppings()).extracting(PizzaTopping::label)
                .containsExactly("bacon (extra)", "pesto");
    }

    @Test
    void replaceToppingsIsAllOrNothing() {
        Pizza pizza = Pizza.builder().size(PizzaSize.MEDIUM).crust(CrustType.REGULAR)
                .topping("ham").build();
        var bacon = new PizzaTopping(ToppingCatalog.get("bacon"), false);

        assertThatThrownBy(() -> pizza.replaceToppings(java.util.List.of(bacon, bacon)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(pizza.getToppings()).extracting(PizzaTopping::label).containsExactly("ham");
    }

    @Test
    void toppingsAreGroupedByCategory() {
        Pizza pizza = Pizza.builder().size(PizzaSize.MEDIUM).crust(CrustType.REGULAR)
                .topping("ham").topping("onions").topping("bacon").topping("pesto").build();

        assertThat(pizza.getToppings(ToppingCategory.MEAT)).extracting(t -> t.topping().getName())
                .containsExactly("ham", "bacon");
        assertThat(pizza.getToppings(ToppingCategory.SAUCE)).hasSize(1);
    }

    @Test
    void detailsListEverythingForTheCheckoutScreen() {
        Pizza pizza = Pizza.builder().size(PizzaSize.LARGE).crust(CrustType.THIN)
                .extra("pepperoni").topping("mozzarella").topping("onions").topping("bbq")
                .stuffedCrust(true).build();

        assertThat(pizza.getType()).isEqualTo(ItemType.PIZZA);
        assertThat(pizza.getDetails()).containsExactly(
                "Large 16\", Thin crust, stuffed crust",
                "Meats: pepperoni (extra)",
                "Cheese: mozzarella",
                "Toppings: onions",
                "Sauces: bbq");
    }
}
