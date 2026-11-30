package com.pizzalicious.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public abstract class OrderItem {
    public abstract ItemType getType();

    public abstract String getName();

    public abstract List<String> getDetails();

    public abstract BigDecimal getPrice();

    public enum ItemType {
        PIZZA,
        DRINK,
        GARLIC_KNOTS
    }

    public static class Drink extends OrderItem {
        private final DrinkSize size;
        private final DrinkFlavor flavor;

        public Drink(DrinkSize size, DrinkFlavor flavor) {
            this.size = Objects.requireNonNull(size, "Drink size is required");
            this.flavor = Objects.requireNonNull(flavor, "Drink flavor is required");
        }

        public DrinkSize getSize() {
            return size;
        }

        public DrinkFlavor getFlavor() {
            return flavor;
        }

        @Override
        public ItemType getType() {
            return ItemType.DRINK;
        }

        @Override
        public String getName() {
            return size.getDisplayName() + " " + flavor.getDisplayName();
        }

        @Override
        public List<String> getDetails() {
            return List.of();
        }

        @Override
        public BigDecimal getPrice() {
            return size.getPrice();
        }
    }

    public enum DrinkSize {
        SMALL("Small", "2.00"),
        MEDIUM("Medium", "2.50"),
        LARGE("Large", "3.00");

        private final String displayName;
        private final BigDecimal price;

        DrinkSize(String displayName, String price) {
            this.displayName = displayName;
            this.price = Money.of(price);
        }

        public String getDisplayName() {
            return displayName;
        }

        public BigDecimal getPrice() {
            return price;
        }
    }

    public enum DrinkFlavor {
        COLA("Cola"),
        DIET_COLA("Diet Cola"),
        LEMONADE("Lemonade"),
        ICED_TEA("Iced Tea"),
        ROOT_BEER("Root Beer");

        private final String displayName;

        DrinkFlavor(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public static class GarlicKnots extends OrderItem {
        public static final BigDecimal UNIT_PRICE = Money.of("1.50");

        private final int quantity;

        public GarlicKnots() {
            this(1);
        }

        public GarlicKnots(int quantity) {
            if (quantity < 1) {
                throw new IllegalArgumentException("Quantity must be at least 1");
            }
            this.quantity = quantity;
        }

        public int getQuantity() {
            return quantity;
        }

        @Override
        public ItemType getType() {
            return ItemType.GARLIC_KNOTS;
        }

        @Override
        public String getName() {
            return quantity == 1 ? "Garlic Knots" : "Garlic Knots x" + quantity;
        }

        @Override
        public List<String> getDetails() {
            return List.of();
        }

        @Override
        public BigDecimal getPrice() {
            return UNIT_PRICE.multiply(BigDecimal.valueOf(quantity));
        }
    }
}
