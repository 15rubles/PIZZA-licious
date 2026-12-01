package com.pizzalicious.service;

import com.pizzalicious.config.AppConfig.AppProperties;
import com.pizzalicious.model.Order;
import com.pizzalicious.model.Order.InvalidOrderException;
import com.pizzalicious.model.Order.OrderStatus;
import com.pizzalicious.model.Order.PercentOffPromo;
import com.pizzalicious.model.Order.PricingRule;
import com.pizzalicious.model.OrderItem;
import com.pizzalicious.model.OrderItem.Drink;
import com.pizzalicious.model.OrderItem.GarlicKnots;
import com.pizzalicious.model.Pizza;
import com.pizzalicious.model.Pizza.PizzaTopping;
import com.pizzalicious.model.Pizza.SignaturePizzaFactory;
import com.pizzalicious.model.Topping.ToppingCatalog;
import com.pizzalicious.model.entity.OrderEntity;
import com.pizzalicious.model.entity.OrderEntity.OrderItemEntity;
import com.pizzalicious.model.entity.OrderEntity.OrderStatusHistoryEntity;
import com.pizzalicious.model.entity.UserEntity;
import com.pizzalicious.repository.OrderRepository;
import com.pizzalicious.repository.OrderStatusHistoryRepository;
import com.pizzalicious.repository.ReceiptRepository;
import com.pizzalicious.repository.UserRepository;
import com.pizzalicious.service.OrderEventHub.OrderUpdatedEvent;
import com.pizzalicious.service.OrderMapper.OrderResponseFactory;
import com.pizzalicious.view.OrderDtos.AddDrinkRequest;
import com.pizzalicious.view.OrderDtos.AddPizzaRequest;
import com.pizzalicious.view.OrderDtos.OrderResponse;
import com.pizzalicious.view.OrderDtos.ReceiptResponse;
import com.pizzalicious.view.OrderDtos.ToppingSelection;

import java.io.Serial;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class OrderService {
    private final OrderRepository orders;
    private final UserRepository users;
    private final ReceiptRepository receipts;
    private final OrderMapper mapper;
    private final OrderResponseFactory responses;
    private final PizzaAssembler pizzaAssembler;
    private final PromoCodeService promoCodes;
    private final ReceiptService receiptService;
    private final OrderStatusRecorder statusRecorder;
    private final Clock clock;

    public OrderService(OrderRepository orders, UserRepository users, ReceiptRepository receipts,
                        OrderMapper mapper, OrderResponseFactory responses, PizzaAssembler pizzaAssembler,
                        PromoCodeService promoCodes, ReceiptService receiptService,
                        OrderStatusRecorder statusRecorder, Clock clock) {
        this.orders = orders;
        this.users = users;
        this.receipts = receipts;
        this.mapper = mapper;
        this.responses = responses;
        this.pizzaAssembler = pizzaAssembler;
        this.promoCodes = promoCodes;
        this.receiptService = receiptService;
        this.statusRecorder = statusRecorder;
        this.clock = clock;
    }

    public OrderResponse create(Long customerId) {
        OrderEntity entity = orders.saveAndFlush(new OrderEntity(users.getReferenceById(customerId)));
        return responses.detailed(entity, mapper.toDomain(entity));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> mine(Long customerId) {
        return orders.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(e -> responses.summary(e, mapper.toDomain(e)))
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long customerId, Long orderId) {
        OrderEntity entity = owned(customerId, orderId);
        return responses.detailed(entity, mapper.toDomain(entity));
    }

    public OrderResponse addPizza(Long customerId, Long orderId, AddPizzaRequest request) {
        return addItem(customerId, orderId, pizzaAssembler.assemble(request));
    }

    public OrderResponse addDrink(Long customerId, Long orderId, AddDrinkRequest request) {
        return addItem(customerId, orderId, new Drink(request.size(), request.flavor()));
    }

    public OrderResponse addGarlicKnots(Long customerId, Long orderId, Integer quantity) {
        return addItem(customerId, orderId, new GarlicKnots(quantity == null ? 1 : quantity));
    }

    private OrderResponse addItem(Long customerId, Long orderId, OrderItem item) {
        OrderEntity entity = owned(customerId, orderId);
        Order order = mapper.toDomain(entity);
        order.addItem(item);
        entity.addItem(mapper.toEntity(item));
        return saveAndRespond(entity, order);
    }

    public OrderResponse removeItem(Long customerId, Long orderId, Long itemId) {
        OrderEntity entity = owned(customerId, orderId);
        Order order = mapper.toDomain(entity);
        List<OrderItemEntity> items = entity.getItems();
        int index = -1;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(itemId)) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            throw new NotFoundException("Item " + itemId + " is not on this order");
        }
        order.removeItem(index);
        entity.removeItem(items.get(index));
        return saveAndRespond(entity, order);
    }

    public OrderResponse applyPromo(Long customerId, Long orderId, String code) {
        OrderEntity entity = owned(customerId, orderId);
        Order order = mapper.toDomain(entity);
        PercentOffPromo promo = promoCodes.find(code)
                .map(PercentOffPromo.class::cast)
                .orElseThrow(() -> new InvalidOrderException("Unknown promo code: " + code));
        if (!order.isEditable()) {
            throw new InvalidOrderException("Promo codes can only be added before checkout");
        }
        entity.setPromoCode(promo.getCode());
        return saveAndRespond(entity, mapper.toDomain(entity));
    }

    public OrderResponse removePromo(Long customerId, Long orderId) {
        OrderEntity entity = owned(customerId, orderId);
        if (!mapper.toDomain(entity).isEditable()) {
            throw new InvalidOrderException("Promo codes can only be changed before checkout");
        }
        entity.setPromoCode(null);
        return saveAndRespond(entity, mapper.toDomain(entity));
    }

    public OrderResponse checkout(Long customerId, Long orderId) {
        OrderEntity entity = owned(customerId, orderId);
        Order order = mapper.toDomain(entity);
        OrderStatus from = order.getStatus();

        order.place(LocalDateTime.now(clock));

        mapper.copyState(order, entity);
        orders.flush();
        receiptService.createFor(entity, order);
        statusRecorder.record(entity, from, order.getStatus(), customerId);
        return responses.detailed(entity, order);
    }

    public Optional<OrderResponse> cancel(Long customerId, Long orderId) {
        OrderEntity entity = owned(customerId, orderId);
        Order order = mapper.toDomain(entity);
        if (order.getStatus() == OrderStatus.DRAFT) {
            orders.delete(entity);
            return Optional.empty();
        }
        OrderStatus from = order.getStatus();
        order.cancel();
        mapper.copyState(order, entity);
        orders.flush();
        statusRecorder.record(entity, from, order.getStatus(), customerId);
        return Optional.of(responses.detailed(entity, order));
    }

    @Transactional(readOnly = true)
    public ReceiptResponse receipt(Long customerId, Long orderId) {
        OrderEntity entity = owned(customerId, orderId);
        return receipts.findByOrderId(entity.getId())
                .map(ReceiptResponse::from)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " has no receipt yet"));
    }

    @Transactional(readOnly = true)
    public void assertOwned(Long customerId, Long orderId) {
        owned(customerId, orderId);
    }

    private OrderEntity owned(Long customerId, Long orderId) {
        return orders.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
    }

    private OrderResponse saveAndRespond(OrderEntity entity, Order order) {
        mapper.copyState(order, entity);
        orders.flush();
        return responses.detailed(entity, order);
    }

    @Component
    public static class PizzaAssembler {
        public Pizza assemble(AddPizzaRequest request) {
            Pizza pizza = hasText(request.signature()) ? signature(request) : custom(request);
            if (request.stuffedCrust() != null) {
                pizza.setStuffedCrust(request.stuffedCrust());
            }
            return pizza;
        }

        private Pizza signature(AddPizzaRequest request) {
            Pizza pizza = SignaturePizzaFactory.create(request.signature());
            if (request.size() != null) {
                pizza.setSize(request.size());
            }
            if (request.crust() != null) {
                pizza.setCrust(request.crust());
            }
            if (request.toppings() != null) {
                pizza.replaceToppings(toppings(request.toppings()));
            }
            return pizza;
        }

        private Pizza custom(AddPizzaRequest request) {
            if (request.size() == null) {
                throw new InvalidOrderException("Choose a pizza size");
            }
            if (request.crust() == null) {
                throw new InvalidOrderException("Choose a crust");
            }
            Pizza.Builder builder = Pizza.builder().size(request.size()).crust(request.crust());
            if (request.toppings() != null) {
                toppings(request.toppings()).forEach(t -> builder.topping(t.topping(), t.extra()));
            }
            return builder.build();
        }

        private static List<PizzaTopping> toppings(List<ToppingSelection> selections) {
            return selections.stream()
                    .map(s -> new PizzaTopping(ToppingCatalog.get(s.name()), s.extra()))
                    .toList();
        }

        private static boolean hasText(String value) {
            return value != null && !value.isBlank();
        }
    }

    @Service
    public static class PromoCodeService {
        private final Map<String, Integer> percentByCode;

        public PromoCodeService(AppProperties properties) {
            this.percentByCode = properties.promoCodes();
        }

        public Optional<PricingRule> find(String code) {
            if (code == null || code.isBlank()) {
                return Optional.empty();
            }
            String normalized = code.trim().toUpperCase(Locale.ROOT);
            Integer percent = percentByCode.get(normalized);
            return percent == null ? Optional.empty() : Optional.of(new PercentOffPromo(normalized, percent));
        }
    }

    @Component
    public static class OrderStatusRecorder {
        private final OrderStatusHistoryRepository history;
        private final UserRepository users;
        private final ApplicationEventPublisher events;
        private final Clock clock;

        public OrderStatusRecorder(OrderStatusHistoryRepository history, UserRepository users,
                                   ApplicationEventPublisher events, Clock clock) {
            this.history = history;
            this.users = users;
            this.events = events;
            this.clock = clock;
        }

        @Transactional(propagation = Propagation.MANDATORY)
        public void record(OrderEntity order, OrderStatus from, OrderStatus to, Long actorUserId) {
            UserEntity actor = actorUserId == null ? null : users.getReferenceById(actorUserId);
            history.save(new OrderStatusHistoryEntity(order.getId(), from, to, actor, clock.instant()));
            events.publishEvent(new OrderUpdatedEvent(order.getId(), to));
        }
    }

    public static class NotFoundException extends RuntimeException {
        @Serial
        private static final long serialVersionUID = 1L;

        public NotFoundException(String message) {
            super(message);
        }
    }
}
