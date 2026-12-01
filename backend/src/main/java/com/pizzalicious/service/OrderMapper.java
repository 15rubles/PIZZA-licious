package com.pizzalicious.service;

import com.pizzalicious.config.AppConfig.AppProperties;
import com.pizzalicious.model.Money;
import com.pizzalicious.model.Order;
import com.pizzalicious.model.Order.OrderStatus;
import com.pizzalicious.model.Order.PricingRule;
import com.pizzalicious.model.OrderItem;
import com.pizzalicious.model.OrderItem.Drink;
import com.pizzalicious.model.OrderItem.GarlicKnots;
import com.pizzalicious.model.Pizza;
import com.pizzalicious.model.Pizza.PizzaTopping;
import com.pizzalicious.model.Pizza.SignaturePizza;
import com.pizzalicious.model.Pizza.SignaturePizzaFactory;
import com.pizzalicious.model.Topping;
import com.pizzalicious.model.Topping.ToppingCatalog;
import com.pizzalicious.model.entity.OrderEntity;
import com.pizzalicious.model.entity.OrderEntity.DrinkItemEntity;
import com.pizzalicious.model.entity.OrderEntity.GarlicKnotsItemEntity;
import com.pizzalicious.model.entity.OrderEntity.OrderItemEntity;
import com.pizzalicious.model.entity.OrderEntity.PizzaItemEntity;
import com.pizzalicious.model.entity.OrderEntity.PizzaToppingValue;
import com.pizzalicious.model.entity.ReceiptEntity;
import com.pizzalicious.model.entity.ToppingEntity;
import com.pizzalicious.repository.OrderStatusHistoryRepository;
import com.pizzalicious.repository.ReceiptRepository;
import com.pizzalicious.repository.ToppingRepository;
import com.pizzalicious.service.OrderService.PromoCodeService;
import com.pizzalicious.view.OrderDtos.DiscountResponse;
import com.pizzalicious.view.OrderDtos.ItemResponse;
import com.pizzalicious.view.OrderDtos.OrderResponse;
import com.pizzalicious.view.OrderDtos.StatusChangeResponse;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class OrderMapper {
    private final ToppingLookup toppings;
    private final PromoCodeService promoCodes;
    private final ZoneId zone;

    public OrderMapper(ToppingLookup toppings, PromoCodeService promoCodes, AppProperties properties) {
        this.toppings = toppings;
        this.promoCodes = promoCodes;
        this.zone = properties.zoneId();
    }

    public Order toDomain(OrderEntity entity) {
        List<OrderItem> items = entity.getItems().stream().map(this::toDomainItem).toList();
        List<PricingRule> rules = promoCodes.find(entity.getPromoCode()).stream().toList();
        return Order.restore(entity.getStatus(), toLocal(entity.getPlacedAt()), items, rules);
    }

    public OrderItem toDomainItem(OrderItemEntity entity) {
        if (entity instanceof PizzaItemEntity pizza) {
            return toDomainPizza(pizza);
        }
        if (entity instanceof DrinkItemEntity drink) {
            return new Drink(drink.getSize(), drink.getFlavor());
        }
        if (entity instanceof GarlicKnotsItemEntity knots) {
            return new GarlicKnots(knots.getQuantity());
        }
        throw new IllegalStateException("Unknown item type: " + entity.getClass().getSimpleName());
    }

    private Pizza toDomainPizza(PizzaItemEntity entity) {
        List<PizzaTopping> stored = entity.getToppings().stream()
                .map(v -> new PizzaTopping(toppings.toppingFor(v.getToppingId()), v.isExtra()))
                .sorted(Comparator.comparingInt(t -> ToppingCatalog.ALL.indexOf(t.topping())))
                .toList();

        Pizza pizza = entity.getSignatureKey() != null
                ? SignaturePizzaFactory.create(entity.getSignatureKey())
                : Pizza.builder().size(entity.getSize()).crust(entity.getCrust()).build();
        pizza.setSize(entity.getSize());
        pizza.setCrust(entity.getCrust());
        pizza.setStuffedCrust(entity.isStuffedCrust());
        pizza.replaceToppings(stored);
        return pizza;
    }

    public OrderItemEntity toEntity(OrderItem item) {
        if (item instanceof Pizza pizza) {
            List<PizzaToppingValue> values = pizza.getToppings().stream()
                    .map(t -> new PizzaToppingValue(toppings.idOf(t.topping()), t.extra()))
                    .toList();
            String signatureKey = pizza instanceof SignaturePizza signature ? signature.getKey() : null;
            return new PizzaItemEntity(pizza.getSize(), pizza.getCrust(), pizza.isStuffedCrust(),
                    signatureKey, values);
        }
        if (item instanceof Drink drink) {
            return new DrinkItemEntity(drink.getSize(), drink.getFlavor());
        }
        if (item instanceof GarlicKnots knots) {
            return new GarlicKnotsItemEntity(knots.getQuantity());
        }
        throw new IllegalArgumentException("Unknown item type: " + item.getClass().getSimpleName());
    }

    public void copyState(Order order, OrderEntity entity) {
        entity.setStatus(order.getStatus());
        entity.setTotals(order.getSubtotal(), order.getDiscount(), order.getTotal());
        entity.setPlacedAt(toInstant(order.getPlacedAt()));
    }

    public LocalDateTime toLocal(Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, zone);
    }

    public Instant toInstant(LocalDateTime local) {
        return local == null ? null : local.atZone(zone).toInstant();
    }

    @Component
    public static class ToppingLookup {
        private final ToppingRepository repository;
        private volatile Map<String, Long> idByName;
        private volatile Map<Long, Topping> toppingById;

        public ToppingLookup(ToppingRepository repository) {
            this.repository = repository;
        }

        public Long idOf(Topping topping) {
            Long id = idsByName().get(topping.getName());
            if (id == null) {
                throw new IllegalStateException("Topping missing from database: " + topping.getName());
            }
            return id;
        }

        public Topping toppingFor(Long id) {
            Topping topping = toppingsById().get(id);
            if (topping == null) {
                throw new IllegalStateException("Unknown topping id: " + id);
            }
            return topping;
        }

        private Map<String, Long> idsByName() {
            if (idByName == null) {
                load();
            }
            return idByName;
        }

        private Map<Long, Topping> toppingsById() {
            if (toppingById == null) {
                load();
            }
            return toppingById;
        }

        private synchronized void load() {
            if (idByName != null && toppingById != null) {
                return;
            }
            Map<String, Long> ids = repository.findAll().stream()
                    .collect(Collectors.toUnmodifiableMap(ToppingEntity::getName, ToppingEntity::getId));
            Map<Long, Topping> toppings = ToppingCatalog.ALL.stream()
                    .filter(t -> ids.containsKey(t.getName()))
                    .collect(Collectors.toUnmodifiableMap(t -> ids.get(t.getName()), Function.identity()));
            toppingById = toppings;
            idByName = ids;
        }
    }

    @Component
    public static class OrderResponseFactory {
        private final ReceiptRepository receipts;
        private final OrderStatusHistoryRepository history;

        public OrderResponseFactory(ReceiptRepository receipts, OrderStatusHistoryRepository history) {
            this.receipts = receipts;
            this.history = history;
        }

        public OrderResponse summary(OrderEntity entity, Order order) {
            return build(entity, order, null);
        }

        public OrderResponse detailed(OrderEntity entity, Order order) {
            List<StatusChangeResponse> changes = history.findByOrderIdOrderByChangedAtAscIdAsc(entity.getId()).stream()
                    .map(h -> new StatusChangeResponse(h.getFromStatus(), h.getToStatus(),
                            h.getChangedBy() == null ? null : h.getChangedBy().getName(), h.getChangedAt()))
                    .toList();
            return build(entity, order, changes);
        }

        private OrderResponse build(OrderEntity entity, Order order, List<StatusChangeResponse> changes) {
            List<OrderItemEntity> itemEntities = entity.getItems();
            List<OrderItem> items = order.getItems();
            List<ItemResponse> itemResponses = new ArrayList<>();
            for (int i = 0; i < items.size(); i++) {
                OrderItem item = items.get(i);
                itemResponses.add(new ItemResponse(itemEntities.get(i).getId(), item.getType(), item.getName(),
                        item.getDetails(), item.getPrice()));
            }

            List<DiscountResponse> discounts = order.getPricingRules().stream()
                    .map(r -> new DiscountResponse(r.getDescription(), Money.normalize(r.discountFor(order))))
                    .toList();

            String receiptNumber = order.getStatus() == OrderStatus.DRAFT ? null
                    : receipts.findByOrderId(entity.getId()).map(ReceiptEntity::getReceiptNumber).orElse(null);

            return new OrderResponse(
                    entity.getId(),
                    order.getStatus(),
                    entity.getVersion(),
                    entity.getCustomer() == null ? null : entity.getCustomer().getName(),
                    itemResponses,
                    order.getSubtotal(),
                    discounts,
                    order.getDiscount(),
                    order.getTotal(),
                    entity.getPromoCode(),
                    entity.getCreatedAt(),
                    entity.getPlacedAt(),
                    receiptNumber,
                    changes);
        }
    }
}
