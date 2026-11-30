package com.pizzalicious.model;

import com.pizzalicious.model.Order.IllegalStatusTransitionException;
import com.pizzalicious.model.Order.OrderStatus;
import com.pizzalicious.model.OrderItem.GarlicKnots;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderStateTest {
    private static Order placedOrder() {
        Order order = new Order();
        order.addItem(new GarlicKnots());
        order.place(LocalDateTime.now());
        return order;
    }

    private static Order orderIn(OrderStatus status) {
        return Order.restore(status, LocalDateTime.now(), List.of(new GarlicKnots()), List.of());
    }

    @Test
    void happyPathFromPlacedToCompleted() {
        Order order = placedOrder();

        order.advance();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PREPARING);
        order.advance();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.BAKING);
        order.advance();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.READY);
        order.advance();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
    }

    @Test
    void draftCannotBeAdvancedByTheKitchen() {
        Order order = new Order();
        order.addItem(new GarlicKnots());

        assertThatThrownBy(order::advance).isInstanceOf(IllegalStatusTransitionException.class);
    }

    @Test
    void orderCannotBePlacedTwice() {
        Order order = placedOrder();

        assertThatThrownBy(() -> order.place(LocalDateTime.now()))
                .isInstanceOf(IllegalStatusTransitionException.class);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"DRAFT", "PLACED", "PREPARING"})
    void canCancelBeforeBaking(OrderStatus status) {
        Order order = orderIn(status);

        order.cancel();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"BAKING", "READY", "COMPLETED", "CANCELLED"})
    void cannotCancelOnceInTheOven(OrderStatus status) {
        Order order = orderIn(status);

        assertThatThrownBy(order::cancel).isInstanceOf(IllegalStatusTransitionException.class);
        assertThat(order.getStatus()).isEqualTo(status);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"COMPLETED", "CANCELLED"})
    void finalStatesGoNowhere(OrderStatus status) {
        Order order = orderIn(status);

        assertThat(status.toState().isFinal()).isTrue();
        assertThatThrownBy(order::advance).isInstanceOf(IllegalStatusTransitionException.class);
    }

    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    void everyStatusMapsToItsOwnState(OrderStatus status) {
        assertThat(status.toState().status()).isEqualTo(status);
    }
}
