package com.pizzalicious.model;

import com.pizzalicious.model.Pizza.CrustType;
import com.pizzalicious.model.Pizza.Margherita;
import com.pizzalicious.model.Pizza.PizzaSize;
import com.pizzalicious.model.Pizza.SignaturePizza;
import com.pizzalicious.model.Pizza.SignaturePizzaFactory;
import com.pizzalicious.model.Topping.ToppingCatalog;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SignaturePizzaFactoryTest {
    @Test
    void margheritaMatchesTheSpecRecipe() {
        SignaturePizza pizza = SignaturePizzaFactory.create("margherita");

        assertThat(pizza).isInstanceOf(Margherita.class);
        assertThat(pizza.getSize()).isEqualTo(PizzaSize.MEDIUM);
        assertThat(pizza.getCrust()).isEqualTo(CrustType.REGULAR);
        assertThat(pizza.getToppings()).extracting(t -> t.topping().getName())
                .containsExactly("mozzarella", "tomatoes", "basil", "marinara", "olive oil");
        assertThat(pizza.getPrice()).isEqualTo(Money.of("13.50"));
    }

    @Test
    void veggieMatchesTheSpecRecipe() {
        SignaturePizza pizza = SignaturePizzaFactory.create("Veggie");

        assertThat(pizza.getName()).isEqualTo("Veggie");
        assertThat(pizza.getSize()).isEqualTo(PizzaSize.PERSONAL);
        assertThat(pizza.getToppings()).extracting(t -> t.topping().getName())
                .containsExactly("bell peppers", "spinach", "olives", "onions", "marinara", "mozzarella");
        assertThat(pizza.getPrice()).isEqualTo(Money.of("9.25"));
    }

    @Test
    void signaturePizzaCanBeCustomized() {
        SignaturePizza pizza = SignaturePizzaFactory.create("margherita");

        pizza.removeTopping("basil");
        pizza.addTopping(ToppingCatalog.get("chicken"));
        pizza.setSize(PizzaSize.LARGE);

        assertThat(pizza.getPrice()).isEqualTo(Money.of("21.75"));
        assertThat(pizza.getName()).isEqualTo("Margherita");
    }

    @Test
    void everyCallReturnsAFreshPizza() {
        SignaturePizza first = SignaturePizzaFactory.create("margherita");
        first.removeTopping("basil");

        SignaturePizza second = SignaturePizzaFactory.create("margherita");

        assertThat(second.hasTopping("basil")).isTrue();
    }

    @Test
    void unknownSignaturePizzaIsRejected() {
        assertThatThrownBy(() -> SignaturePizzaFactory.create("hawaiian"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void allListsEverySignaturePizza() {
        assertThat(SignaturePizzaFactory.all()).extracting(SignaturePizza::getKey)
                .containsExactly("margherita", "veggie");
    }
}
