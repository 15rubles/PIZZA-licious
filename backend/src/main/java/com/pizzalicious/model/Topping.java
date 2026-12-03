package com.pizzalicious.model;

import com.pizzalicious.model.Pizza.PizzaSize;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

public abstract class Topping {
    @Getter
    private final String name;

    protected Topping(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Topping name is required");
        }
        this.name = name;
    }

    public abstract ToppingCategory getCategory();

    public abstract BigDecimal priceFor(PizzaSize size, boolean extra);

    public boolean isPremium() {
        return false;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Topping other)) {
            return false;
        }
        return name.equals(other.name) && getCategory() == other.getCategory();
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, getCategory());
    }

    @Override
    public String toString() {
        return name;
    }

    public enum ToppingCategory {
        MEAT,
        CHEESE,
        REGULAR,
        SAUCE,
        SIDE
    }

    public abstract static class PremiumTopping extends Topping {
        protected PremiumTopping(String name) {
            super(name);
        }

        protected abstract BigDecimal basePrice(PizzaSize size);

        protected abstract BigDecimal extraPrice(PizzaSize size);

        @Override
        public final BigDecimal priceFor(PizzaSize size, boolean extra) {
            BigDecimal price = basePrice(size);
            return extra ? price.add(extraPrice(size)) : price;
        }

        @Override
        public boolean isPremium() {
            return true;
        }
    }

    public static final class Meat extends PremiumTopping {
        public Meat(String name) {
            super(name);
        }

        @Override
        public ToppingCategory getCategory() {
            return ToppingCategory.MEAT;
        }

        @Override
        protected BigDecimal basePrice(PizzaSize size) {
            return switch (size) {
                case PERSONAL -> Money.of("1.00");
                case MEDIUM -> Money.of("2.00");
                case LARGE -> Money.of("3.00");
            };
        }

        @Override
        protected BigDecimal extraPrice(PizzaSize size) {
            return switch (size) {
                case PERSONAL -> Money.of("0.50");
                case MEDIUM -> Money.of("1.00");
                case LARGE -> Money.of("1.50");
            };
        }
    }

    public static final class Cheese extends PremiumTopping {
        public Cheese(String name) {
            super(name);
        }

        @Override
        public ToppingCategory getCategory() {
            return ToppingCategory.CHEESE;
        }

        @Override
        protected BigDecimal basePrice(PizzaSize size) {
            return switch (size) {
                case PERSONAL -> Money.of("0.75");
                case MEDIUM -> Money.of("1.50");
                case LARGE -> Money.of("2.25");
            };
        }

        @Override
        protected BigDecimal extraPrice(PizzaSize size) {
            return switch (size) {
                case PERSONAL -> Money.of("0.30");
                case MEDIUM -> Money.of("0.60");
                case LARGE -> Money.of("0.90");
            };
        }
    }

    public abstract static class IncludedTopping extends Topping {
        protected IncludedTopping(String name) {
            super(name);
        }

        @Override
        public final BigDecimal priceFor(PizzaSize size, boolean extra) {
            return Money.ZERO;
        }
    }

    public static final class RegularTopping extends IncludedTopping {
        public RegularTopping(String name) {
            super(name);
        }

        @Override
        public ToppingCategory getCategory() {
            return ToppingCategory.REGULAR;
        }
    }

    public static final class Sauce extends IncludedTopping {
        public Sauce(String name) {
            super(name);
        }

        @Override
        public ToppingCategory getCategory() {
            return ToppingCategory.SAUCE;
        }
    }

    public static final class Side extends IncludedTopping {
        public Side(String name) {
            super(name);
        }

        @Override
        public ToppingCategory getCategory() {
            return ToppingCategory.SIDE;
        }
    }

    @NoArgsConstructor(access = AccessLevel.PRIVATE)
    public static final class ToppingCatalog {
        public static final List<Topping> MEATS = Stream.of(
                "pepperoni", "sausage", "ham", "bacon", "chicken", "meatball")
                .<Topping>map(Meat::new).toList();

        public static final List<Topping> CHEESES = Stream.of(
                "mozzarella", "parmesan", "ricotta", "goat cheese", "feta")
                .<Topping>map(Cheese::new).toList();

        public static final List<Topping> REGULAR = Stream.of(
                "onions", "mushrooms", "bell peppers", "olives", "tomatoes", "spinach", "basil", "pineapple", "anchovies")
                .<Topping>map(RegularTopping::new).toList();

        public static final List<Topping> SAUCES = Stream.of(
                "marinara", "alfredo", "pesto", "bbq", "buffalo", "olive oil")
                .<Topping>map(Sauce::new).toList();

        public static final List<Topping> SIDES = Stream.of(
                "red pepper", "parmesan packet")
                .<Topping>map(Side::new).toList();

        public static final List<Topping> ALL = Stream.of(MEATS, CHEESES, REGULAR, SAUCES, SIDES)
                .flatMap(List::stream).toList();

        private static final Map<String, Topping> BY_NAME = ALL.stream()
                .collect(Collectors.toUnmodifiableMap(t -> t.getName(), Function.identity()));

        public static Optional<Topping> find(String name) {
            if (name == null) {
                return Optional.empty();
            }
            return Optional.ofNullable(BY_NAME.get(name.trim().toLowerCase(Locale.ROOT)));
        }

        public static Topping get(String name) {
            return find(name).orElseThrow(() -> new IllegalArgumentException("Unknown topping: " + name));
        }
    }
}
