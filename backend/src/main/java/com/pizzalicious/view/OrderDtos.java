package com.pizzalicious.view;

import com.pizzalicious.model.Order.OrderStatus;
import com.pizzalicious.model.OrderItem.DrinkFlavor;
import com.pizzalicious.model.OrderItem.DrinkSize;
import com.pizzalicious.model.OrderItem.ItemType;
import com.pizzalicious.model.Pizza.CrustType;
import com.pizzalicious.model.Pizza.PizzaSize;
import com.pizzalicious.model.Topping.ToppingCategory;
import com.pizzalicious.model.entity.ReceiptEntity;
import com.pizzalicious.model.entity.ReceiptEntity.ReceiptSnapshot;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OrderDtos {
    public record AddPizzaRequest(
            String signature,
            PizzaSize size,
            CrustType crust,
            Boolean stuffedCrust,
            @Valid @Size(max = 30) List<ToppingSelection> toppings) {
    }

    public record ToppingSelection(@NotBlank String name, boolean extra) {
    }

    public record AddDrinkRequest(@NotNull DrinkSize size, @NotNull DrinkFlavor flavor) {
    }

    public record AddGarlicKnotsRequest(@Min(1) @Max(20) Integer quantity) {
    }

    public record PromoCodeRequest(@NotBlank String code) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record OrderResponse(
            Long id,
            OrderStatus status,
            Long version,
            String customerName,
            List<ItemResponse> items,
            BigDecimal subtotal,
            List<DiscountResponse> discounts,
            BigDecimal discount,
            BigDecimal total,
            String promoCode,
            Instant createdAt,
            Instant placedAt,
            String receiptNumber,
            List<StatusChangeResponse> history) {
    }

    public record ItemResponse(Long id, ItemType type, String name, List<String> details, BigDecimal price) {
    }

    public record DiscountResponse(String description, BigDecimal amount) {
    }

    public record StatusChangeResponse(OrderStatus from, OrderStatus to, String changedBy, Instant changedAt) {
    }

    public record MenuResponse(
            List<SizeOption> sizes,
            List<Option> crusts,
            Map<ToppingCategory, List<ToppingOption>> toppings,
            List<PricedOption> drinkSizes,
            List<Option> drinkFlavors,
            BigDecimal garlicKnotsPrice,
            List<SignatureOption> signaturePizzas) {
        public record Option(String code, String name) {
        }

        public record PricedOption(String code, String name, BigDecimal price) {
        }

        public record SizeOption(String code, String name, int inches, BigDecimal crustPrice,
                                 BigDecimal stuffedCrustPrice) {
        }

        public record ToppingOption(String name, boolean premium,
                                    Map<PizzaSize, BigDecimal> price,
                                    Map<PizzaSize, BigDecimal> priceWithExtra) {
        }

        public record SignatureOption(String key, String name, PizzaSize size, CrustType crust,
                                      List<ToppingRef> toppings, BigDecimal price) {
        }

        public record ToppingRef(String name, ToppingCategory category, boolean extra) {
        }
    }

    public record StatusChangeRequest(@NotNull Action action, @NotNull Long version) {
        public enum Action {
            ADVANCE,
            CANCEL
        }
    }

    public record ReceiptResponse(String receiptNumber, String fileName, Instant createdAt,
                                  ReceiptSnapshot snapshot, String text) {
        public static ReceiptResponse from(ReceiptEntity entity) {
            return new ReceiptResponse(entity.getReceiptNumber(), entity.getFileName(), entity.getCreatedAt(),
                    entity.getSnapshot(), entity.getTextBody());
        }
    }
}
