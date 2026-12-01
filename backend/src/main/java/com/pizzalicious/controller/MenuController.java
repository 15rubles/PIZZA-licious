package com.pizzalicious.controller;

import com.pizzalicious.model.OrderItem.DrinkFlavor;
import com.pizzalicious.model.OrderItem.DrinkSize;
import com.pizzalicious.model.OrderItem.GarlicKnots;
import com.pizzalicious.model.Pizza.CrustType;
import com.pizzalicious.model.Pizza.PizzaSize;
import com.pizzalicious.model.Pizza.SignaturePizza;
import com.pizzalicious.model.Pizza.SignaturePizzaFactory;
import com.pizzalicious.model.Topping;
import com.pizzalicious.model.Topping.ToppingCatalog;
import com.pizzalicious.model.Topping.ToppingCategory;
import com.pizzalicious.view.OrderDtos.MenuResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/menu")
@Tag(name = "Menu")
public class MenuController {
    private final MenuResponse menu = buildMenu();

    @Operation(summary = "Sizes, crusts, toppings, drinks and signature pizzas with prices (public)")
    @GetMapping
    public MenuResponse menu() {
        return menu;
    }

    static MenuResponse buildMenu() {
        List<MenuResponse.SizeOption> sizes = Arrays.stream(PizzaSize.values())
                .map(s -> new MenuResponse.SizeOption(s.name(), s.getDisplayName(), s.getInches(),
                        s.getCrustPrice(), s.getStuffedCrustPrice()))
                .toList();

        List<MenuResponse.Option> crusts = Arrays.stream(CrustType.values())
                .map(c -> new MenuResponse.Option(c.name(), c.getDisplayName()))
                .toList();

        Map<ToppingCategory, List<MenuResponse.ToppingOption>> toppings = new LinkedHashMap<>();
        for (ToppingCategory category : ToppingCategory.values()) {
            toppings.put(category, ToppingCatalog.ALL.stream()
                    .filter(t -> t.getCategory() == category)
                    .map(MenuController::toppingOption)
                    .toList());
        }

        List<MenuResponse.PricedOption> drinkSizes = Arrays.stream(DrinkSize.values())
                .map(d -> new MenuResponse.PricedOption(d.name(), d.getDisplayName(), d.getPrice()))
                .toList();

        List<MenuResponse.Option> flavors = Arrays.stream(DrinkFlavor.values())
                .map(f -> new MenuResponse.Option(f.name(), f.getDisplayName()))
                .toList();

        List<MenuResponse.SignatureOption> signatures = SignaturePizzaFactory.all().stream()
                .map(MenuController::signatureOption)
                .toList();

        return new MenuResponse(sizes, crusts, toppings, drinkSizes, flavors, GarlicKnots.UNIT_PRICE, signatures);
    }

    private static MenuResponse.ToppingOption toppingOption(Topping topping) {
        return new MenuResponse.ToppingOption(topping.getName(), topping.isPremium(),
                pricesBySize(size -> topping.priceFor(size, false)),
                pricesBySize(size -> topping.priceFor(size, true)));
    }

    private static Map<PizzaSize, BigDecimal> pricesBySize(Function<PizzaSize, BigDecimal> price) {
        return Arrays.stream(PizzaSize.values())
                .collect(Collectors.toMap(Function.identity(), price, (a, b) -> a, () -> new EnumMap<>(PizzaSize.class)));
    }

    private static MenuResponse.SignatureOption signatureOption(SignaturePizza pizza) {
        List<MenuResponse.ToppingRef> toppings = pizza.getToppings().stream()
                .map(t -> new MenuResponse.ToppingRef(t.topping().getName(), t.topping().getCategory(), t.extra()))
                .toList();
        return new MenuResponse.SignatureOption(pizza.getKey(), pizza.getSignatureName(), pizza.getSize(),
                pizza.getCrust(), toppings, pizza.getPrice());
    }
}
