package com.pizzalicious.model;

import com.pizzalicious.model.OrderItem.ItemType;
import com.pizzalicious.model.Topping.ToppingCatalog;
import com.pizzalicious.model.Topping.ToppingCategory;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public class Pizza extends OrderItem {
    private PizzaSize size;
    private CrustType crust;
    private boolean stuffedCrust;
    private final List<PizzaTopping> toppings = new ArrayList<>();

    protected Pizza(PizzaSize size, CrustType crust) {
        this.size = Objects.requireNonNull(size, "Pizza size is required");
        this.crust = Objects.requireNonNull(crust, "Crust type is required");
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public BigDecimal getPrice() {
        BigDecimal price = size.getCrustPrice();
        for (PizzaTopping topping : toppings) {
            price = price.add(topping.priceFor(size));
        }
        if (stuffedCrust) {
            price = price.add(size.getStuffedCrustPrice());
        }
        return Money.normalize(price);
    }

    public final void addTopping(Topping topping, boolean extra) {
        Objects.requireNonNull(topping, "Topping is required");
        if (hasTopping(topping.getName())) {
            throw new IllegalArgumentException(
                    topping.getName() + " is already on this pizza - mark it as extra instead");
        }
        toppings.add(new PizzaTopping(topping, extra));
    }

    public final void addTopping(Topping topping) {
        addTopping(topping, false);
    }

    public void removeTopping(String name) {
        boolean removed = toppings.removeIf(t -> t.topping().getName().equalsIgnoreCase(name));
        if (!removed) {
            throw new IllegalArgumentException(name + " is not on this pizza");
        }
    }

    public void setExtra(String name, boolean extra) {
        for (int i = 0; i < toppings.size(); i++) {
            PizzaTopping current = toppings.get(i);
            if (current.topping().getName().equalsIgnoreCase(name)) {
                toppings.set(i, new PizzaTopping(current.topping(), extra));
                return;
            }
        }
        throw new IllegalArgumentException(name + " is not on this pizza");
    }

    public final void replaceToppings(List<PizzaTopping> newToppings) {
        Objects.requireNonNull(newToppings, "Toppings are required");
        List<PizzaTopping> previous = new ArrayList<>(toppings);
        toppings.clear();
        try {
            newToppings.forEach(t -> addTopping(t.topping(), t.extra()));
        } catch (RuntimeException e) {
            toppings.clear();
            toppings.addAll(previous);
            throw e;
        }
    }

    public boolean hasTopping(String name) {
        return toppings.stream().anyMatch(t -> t.topping().getName().equalsIgnoreCase(name));
    }

    public void setSize(PizzaSize size) {
        this.size = Objects.requireNonNull(size, "Pizza size is required");
    }

    public void setCrust(CrustType crust) {
        this.crust = Objects.requireNonNull(crust, "Crust type is required");
    }

    public void setStuffedCrust(boolean stuffedCrust) {
        this.stuffedCrust = stuffedCrust;
    }

    public PizzaSize getSize() {
        return size;
    }

    public CrustType getCrust() {
        return crust;
    }

    public boolean isStuffedCrust() {
        return stuffedCrust;
    }

    public List<PizzaTopping> getToppings() {
        return Collections.unmodifiableList(toppings);
    }

    public List<PizzaTopping> getToppings(ToppingCategory category) {
        return toppings.stream().filter(t -> t.topping().getCategory() == category).toList();
    }

    @Override
    public ItemType getType() {
        return ItemType.PIZZA;
    }

    @Override
    public String getName() {
        return "Custom Pizza";
    }

    @Override
    public List<String> getDetails() {
        List<String> lines = new ArrayList<>();
        lines.add(size.getDisplayName() + ", " + crust.getDisplayName() + " crust"
                + (stuffedCrust ? ", stuffed crust" : ""));
        addLine(lines, "Meats", ToppingCategory.MEAT);
        addLine(lines, "Cheese", ToppingCategory.CHEESE);
        addLine(lines, "Toppings", ToppingCategory.REGULAR);
        addLine(lines, "Sauces", ToppingCategory.SAUCE);
        addLine(lines, "Sides", ToppingCategory.SIDE);
        return lines;
    }

    private void addLine(List<String> lines, String label, ToppingCategory category) {
        List<PizzaTopping> inCategory = getToppings(category);
        if (!inCategory.isEmpty()) {
            lines.add(label + ": " + inCategory.stream().map(PizzaTopping::label).collect(Collectors.joining(", ")));
        }
    }

    public static final class Builder {
        private PizzaSize size;
        private CrustType crust;
        private boolean stuffedCrust;
        private final List<PizzaTopping> toppings = new ArrayList<>();

        private Builder() {
        }

        public Builder size(PizzaSize size) {
            this.size = size;
            return this;
        }

        public Builder crust(CrustType crust) {
            this.crust = crust;
            return this;
        }

        public Builder topping(Topping topping) {
            return topping(topping, false);
        }

        public Builder topping(Topping topping, boolean extra) {
            toppings.add(new PizzaTopping(topping, extra));
            return this;
        }

        public Builder topping(String name) {
            return topping(ToppingCatalog.get(name), false);
        }

        public Builder extra(String name) {
            return topping(ToppingCatalog.get(name), true);
        }

        public Builder stuffedCrust(boolean stuffedCrust) {
            this.stuffedCrust = stuffedCrust;
            return this;
        }

        public Pizza build() {
            if (size == null) {
                throw new IllegalStateException("Choose a pizza size");
            }
            if (crust == null) {
                throw new IllegalStateException("Choose a crust");
            }
            Pizza pizza = new Pizza(size, crust);
            toppings.forEach(t -> pizza.addTopping(t.topping(), t.extra()));
            pizza.setStuffedCrust(stuffedCrust);
            return pizza;
        }
    }

    public enum PizzaSize {
        PERSONAL(8, "Personal", "8.50", "2.00"),
        MEDIUM(12, "Medium", "12.00", "3.00"),
        LARGE(16, "Large", "16.50", "4.00");

        private final int inches;
        private final String label;
        private final BigDecimal crustPrice;
        private final BigDecimal stuffedCrustPrice;

        PizzaSize(int inches, String label, String crustPrice, String stuffedCrustPrice) {
            this.inches = inches;
            this.label = label;
            this.crustPrice = Money.of(crustPrice);
            this.stuffedCrustPrice = Money.of(stuffedCrustPrice);
        }

        public int getInches() {
            return inches;
        }

        public BigDecimal getCrustPrice() {
            return crustPrice;
        }

        public BigDecimal getStuffedCrustPrice() {
            return stuffedCrustPrice;
        }

        public String getDisplayName() {
            return label + " " + inches + "\"";
        }
    }

    public enum CrustType {
        THIN("Thin"),
        REGULAR("Regular"),
        THICK("Thick"),
        CAULIFLOWER("Cauliflower");

        private final String displayName;

        CrustType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public record PizzaTopping(Topping topping, boolean extra) {
        public PizzaTopping {
            Objects.requireNonNull(topping, "Topping is required");
        }

        public BigDecimal priceFor(PizzaSize size) {
            return topping.priceFor(size, extra);
        }

        public String label() {
            return extra ? topping.getName() + " (extra)" : topping.getName();
        }
    }

    public abstract static class SignaturePizza extends Pizza {
        protected SignaturePizza(PizzaSize size, CrustType crust) {
            super(size, crust);
        }

        public abstract String getKey();

        public abstract String getSignatureName();

        @Override
        public String getName() {
            return getSignatureName();
        }
    }

    public static class Margherita extends SignaturePizza {
        public static final String KEY = "margherita";

        public Margherita() {
            super(PizzaSize.MEDIUM, CrustType.REGULAR);
            addTopping(ToppingCatalog.get("mozzarella"));
            addTopping(ToppingCatalog.get("tomatoes"));
            addTopping(ToppingCatalog.get("basil"));
            addTopping(ToppingCatalog.get("marinara"));
            addTopping(ToppingCatalog.get("olive oil"));
        }

        @Override
        public String getKey() {
            return KEY;
        }

        @Override
        public String getSignatureName() {
            return "Margherita";
        }
    }

    public static class Veggie extends SignaturePizza {
        public static final String KEY = "veggie";

        public Veggie() {
            super(PizzaSize.PERSONAL, CrustType.REGULAR);
            addTopping(ToppingCatalog.get("bell peppers"));
            addTopping(ToppingCatalog.get("spinach"));
            addTopping(ToppingCatalog.get("olives"));
            addTopping(ToppingCatalog.get("onions"));
            addTopping(ToppingCatalog.get("marinara"));
            addTopping(ToppingCatalog.get("mozzarella"));
        }

        @Override
        public String getKey() {
            return KEY;
        }

        @Override
        public String getSignatureName() {
            return "Veggie";
        }
    }

    public static final class SignaturePizzaFactory {
        private static final Map<String, Supplier<SignaturePizza>> RECIPES = new LinkedHashMap<>();

        static {
            RECIPES.put(Margherita.KEY, Margherita::new);
            RECIPES.put(Veggie.KEY, Veggie::new);
        }

        private SignaturePizzaFactory() {
        }

        public static SignaturePizza create(String key) {
            if (key == null) {
                throw new IllegalArgumentException("Signature pizza key is required");
            }
            Supplier<SignaturePizza> recipe = RECIPES.get(key.trim().toLowerCase(Locale.ROOT));
            if (recipe == null) {
                throw new IllegalArgumentException("Unknown signature pizza: " + key);
            }
            return recipe.get();
        }

        public static List<SignaturePizza> all() {
            return RECIPES.values().stream().map(Supplier::get).toList();
        }
    }
}
