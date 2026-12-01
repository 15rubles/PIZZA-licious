package com.pizzalicious.model;

import com.pizzalicious.model.Order.InvalidOrderException;
import com.pizzalicious.model.Order.OrderStatus;
import com.pizzalicious.model.Order.PercentOffPromo;
import com.pizzalicious.model.OrderItem.Drink;
import com.pizzalicious.model.OrderItem.DrinkFlavor;
import com.pizzalicious.model.OrderItem.DrinkSize;
import com.pizzalicious.model.OrderItem.GarlicKnots;
import com.pizzalicious.model.Pizza.SignaturePizzaFactory;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 12, 15, 23);

    @Test
    void emptyOrderCannotBePlaced() {
        Order order = new Order();

        assertThatThrownBy(() -> order.place(NOW))
                .isInstanceOf(InvalidOrderException.class)
                .hasMessageContaining("empty");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.DRAFT);
    }

    @Test
    void drinkOnlyOrderIsAllowed() {
        Order order = new Order();
        order.addItem(new Drink(DrinkSize.SMALL, DrinkFlavor.COLA));

        order.place(NOW);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PLACED);
        assertThat(order.getPlacedAt()).isEqualTo(NOW);
    }

    @Test
    void garlicKnotsOnlyOrderIsAllowed() {
        Order order = new Order();
        order.addItem(new GarlicKnots());

        order.place(NOW);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PLACED);
    }

    @Test
    void itemsKeepTheOrderTheyWereAddedIn() {
        Order order = new Order();
        order.addItem(new GarlicKnots());
        order.addItem(SignaturePizzaFactory.create("veggie"));
        order.addItem(new Drink(DrinkSize.MEDIUM, DrinkFlavor.ICED_TEA));

        assertThat(order.getItems()).extracting(OrderItem::getName)
                .containsExactly("Garlic Knots", "Veggie", "Medium Iced Tea");
    }

    @Test
    void totalIsTheSumOfAllItems() {
        Order order = new Order();
        order.addItem(SignaturePizzaFactory.create("margherita"));
        order.addItem(new Drink(DrinkSize.LARGE, DrinkFlavor.COLA));
        order.addItem(new GarlicKnots(2));

        assertThat(order.getSubtotal()).isEqualTo(Money.of("19.50"));
        assertThat(order.getTotal()).isEqualTo(Money.of("19.50"));
    }

    @Test
    void canRemoveItemWhileDraft() {
        Order order = new Order();
        order.addItem(new GarlicKnots());
        order.addItem(new Drink(DrinkSize.SMALL, DrinkFlavor.COLA));

        order.removeItem(0);

        assertThat(order.getItems()).extracting(OrderItem::getName).containsExactly("Small Cola");
    }

    @Test
    void placedOrderCannotBeChanged() {
        Order order = new Order();
        order.addItem(new GarlicKnots());
        order.place(NOW);

        assertThatThrownBy(() -> order.addItem(new GarlicKnots()))
                .isInstanceOf(InvalidOrderException.class);
        assertThatThrownBy(() -> order.removeItem(0))
                .isInstanceOf(InvalidOrderException.class);
    }

    @Test
    void promoCodeTakesPercentageOffSubtotal() {
        Order order = new Order();
        order.addItem(SignaturePizzaFactory.create("margherita"));
        order.addItem(new GarlicKnots());
        order.applyPricingRule(new PercentOffPromo("PIZZA10", 10));

        assertThat(order.getSubtotal()).isEqualTo(Money.of("15.00"));
        assertThat(order.getDiscount()).isEqualTo(Money.of("1.50"));
        assertThat(order.getTotal()).isEqualTo(Money.of("13.50"));
    }

    @Test
    void discountsNeverMakeTheTotalNegative() {
        Order order = new Order();
        order.addItem(new GarlicKnots());
        order.applyPricingRule(new PercentOffPromo("HALF", 50));
        order.applyPricingRule(new PercentOffPromo("FREE", 100));

        assertThat(order.getTotal()).isEqualTo(Money.ZERO);
    }

    @Test
    void restoredOrderKeepsItsStatus() {
        Order order = Order.restore(OrderStatus.BAKING, NOW,
                java.util.List.of(new GarlicKnots()), java.util.List.of());

        assertThat(order.getStatus()).isEqualTo(OrderStatus.BAKING);
        assertThat(order.isEditable()).isFalse();
    }
}
