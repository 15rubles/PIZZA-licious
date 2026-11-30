package com.pizzalicious.model;

import com.pizzalicious.model.OrderItem.ItemType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class Order {
    private final List<OrderItem> items = new ArrayList<>();
    private final List<PricingRule> pricingRules = new ArrayList<>();
    private OrderState state = OrderStates.DRAFT;
    private LocalDateTime placedAt;

    public Order() {
    }

    public static Order restore(OrderStatus status, LocalDateTime placedAt,
                                List<? extends OrderItem> items, List<? extends PricingRule> pricingRules) {
        Order order = new Order();
        order.items.addAll(items);
        order.pricingRules.addAll(pricingRules);
        order.state = status.toState();
        order.placedAt = placedAt;
        return order;
    }

    public void addItem(OrderItem item) {
        Objects.requireNonNull(item, "Item is required");
        ensureEditable();
        items.add(item);
    }

    public OrderItem removeItem(int index) {
        ensureEditable();
        if (index < 0 || index >= items.size()) {
            throw new IndexOutOfBoundsException("No item at position " + index);
        }
        return items.remove(index);
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public long countOf(ItemType type) {
        return items.stream().filter(i -> i.getType() == type).count();
    }

    public void applyPricingRule(PricingRule rule) {
        Objects.requireNonNull(rule, "Pricing rule is required");
        ensureEditable();
        pricingRules.add(rule);
    }

    public List<PricingRule> getPricingRules() {
        return Collections.unmodifiableList(pricingRules);
    }

    public BigDecimal getSubtotal() {
        return Money.normalize(items.stream()
                .map(OrderItem::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    public BigDecimal getDiscount() {
        BigDecimal discount = pricingRules.stream()
                .map(rule -> rule.discountFor(this))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return Money.normalize(discount.min(getSubtotal()));
    }

    public BigDecimal getTotal() {
        return Money.normalize(getSubtotal().subtract(getDiscount()));
    }

    public void validateForCheckout() {
        if (items.isEmpty()) {
            throw new InvalidOrderException("Your order is empty");
        }
        boolean hasPizza = countOf(ItemType.PIZZA) > 0;
        boolean hasSide = countOf(ItemType.DRINK) > 0 || countOf(ItemType.GARLIC_KNOTS) > 0;
        if (!hasPizza && !hasSide) {
            throw new InvalidOrderException("An order without pizza must include a drink or garlic knots");
        }
    }

    public void place(LocalDateTime now) {
        Objects.requireNonNull(now, "Time is required");
        validateForCheckout();
        state = state.place();
        placedAt = now;
    }

    public void advance() {
        state = state.advance();
    }

    public void cancel() {
        state = state.cancel();
    }

    public OrderStatus getStatus() {
        return state.status();
    }

    public boolean isEditable() {
        return state.isEditable();
    }

    public LocalDateTime getPlacedAt() {
        return placedAt;
    }

    private void ensureEditable() {
        if (!state.isEditable()) {
            throw new InvalidOrderException("Order is " + state.status() + " and can no longer be changed");
        }
    }

    public enum OrderStatus {
        DRAFT,
        PLACED,
        PREPARING,
        BAKING,
        READY,
        COMPLETED,
        CANCELLED;

        public OrderState toState() {
            return switch (this) {
                case DRAFT -> OrderStates.DRAFT;
                case PLACED -> OrderStates.PLACED;
                case PREPARING -> OrderStates.PREPARING;
                case BAKING -> OrderStates.BAKING;
                case READY -> OrderStates.READY;
                case COMPLETED -> OrderStates.COMPLETED;
                case CANCELLED -> OrderStates.CANCELLED;
            };
        }
    }

    public interface OrderState {
        OrderStatus status();

        default OrderState place() {
            throw new IllegalStatusTransitionException(status(), OrderStatus.PLACED);
        }

        default OrderState advance() {
            throw new IllegalStatusTransitionException(status(), "advance");
        }

        default OrderState cancel() {
            throw new IllegalStatusTransitionException(status(), OrderStatus.CANCELLED);
        }

        default boolean isEditable() {
            return false;
        }

        default boolean isFinal() {
            return false;
        }
    }

    public static final class OrderStates {
        public static final OrderState DRAFT = new Draft();
        public static final OrderState PLACED = new Placed();
        public static final OrderState PREPARING = new Preparing();
        public static final OrderState BAKING = new Baking();
        public static final OrderState READY = new Ready();
        public static final OrderState COMPLETED = new Completed();
        public static final OrderState CANCELLED = new Cancelled();

        private OrderStates() {
        }

        static final class Draft implements OrderState {
            @Override
            public OrderStatus status() {
                return OrderStatus.DRAFT;
            }

            @Override
            public OrderState place() {
                return PLACED;
            }

            @Override
            public OrderState cancel() {
                return CANCELLED;
            }

            @Override
            public boolean isEditable() {
                return true;
            }
        }

        static final class Placed implements OrderState {
            @Override
            public OrderStatus status() {
                return OrderStatus.PLACED;
            }

            @Override
            public OrderState advance() {
                return PREPARING;
            }

            @Override
            public OrderState cancel() {
                return CANCELLED;
            }
        }

        static final class Preparing implements OrderState {
            @Override
            public OrderStatus status() {
                return OrderStatus.PREPARING;
            }

            @Override
            public OrderState advance() {
                return BAKING;
            }

            @Override
            public OrderState cancel() {
                return CANCELLED;
            }
        }

        static final class Baking implements OrderState {
            @Override
            public OrderStatus status() {
                return OrderStatus.BAKING;
            }

            @Override
            public OrderState advance() {
                return READY;
            }
        }

        static final class Ready implements OrderState {
            @Override
            public OrderStatus status() {
                return OrderStatus.READY;
            }

            @Override
            public OrderState advance() {
                return COMPLETED;
            }
        }

        static final class Completed implements OrderState {
            @Override
            public OrderStatus status() {
                return OrderStatus.COMPLETED;
            }

            @Override
            public boolean isFinal() {
                return true;
            }
        }

        static final class Cancelled implements OrderState {
            @Override
            public OrderStatus status() {
                return OrderStatus.CANCELLED;
            }

            @Override
            public boolean isFinal() {
                return true;
            }
        }
    }

    public static class IllegalStatusTransitionException extends RuntimeException {
        private final OrderStatus from;

        public IllegalStatusTransitionException(OrderStatus from, OrderStatus to) {
            super("Cannot change an order from " + from + " to " + to);
            this.from = from;
        }

        public IllegalStatusTransitionException(OrderStatus from, String action) {
            super("Cannot " + action + " an order that is " + from);
            this.from = from;
        }

        public OrderStatus getFrom() {
            return from;
        }
    }

    public static class InvalidOrderException extends RuntimeException {
        public InvalidOrderException(String message) {
            super(message);
        }
    }

    public interface PricingRule {
        String getDescription();

        BigDecimal discountFor(Order order);
    }

    public static class PercentOffPromo implements PricingRule {
        private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

        private final String code;
        private final int percent;

        public PercentOffPromo(String code, int percent) {
            if (code == null || code.isBlank()) {
                throw new IllegalArgumentException("Promo code is required");
            }
            if (percent < 1 || percent > 100) {
                throw new IllegalArgumentException("Percent must be between 1 and 100");
            }
            this.code = code;
            this.percent = percent;
        }

        public String getCode() {
            return code;
        }

        @Override
        public String getDescription() {
            return code + " (" + percent + "% off)";
        }

        @Override
        public BigDecimal discountFor(Order order) {
            return Money.normalize(order.getSubtotal().multiply(BigDecimal.valueOf(percent)).divide(HUNDRED));
        }
    }
}
