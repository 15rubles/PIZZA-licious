package com.pizzalicious.model.entity;

import com.pizzalicious.model.Order.OrderStatus;
import com.pizzalicious.model.OrderItem.DrinkFlavor;
import com.pizzalicious.model.OrderItem.DrinkSize;
import com.pizzalicious.model.Pizza.CrustType;
import com.pizzalicious.model.Pizza.PizzaSize;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private UserEntity customer;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal discount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Setter
    @Column(name = "promo_code")
    private String promoCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Setter
    @Column(name = "placed_at")
    private Instant placedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    @OneToMany(mappedBy = "parentOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    @Getter(AccessLevel.NONE)
    private List<OrderItemEntity> items = new ArrayList<>();

    public OrderEntity(UserEntity customer) {
        this.customer = customer;
        this.status = OrderStatus.DRAFT;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public void addItem(OrderItemEntity item) {
        item.attachTo(this, nextPosition());
        items.add(item);
    }

    public void removeItem(OrderItemEntity item) {
        items.remove(item);
    }

    private int nextPosition() {
        return items.stream().mapToInt(OrderItemEntity::getPosition).max().orElse(0) + 1;
    }

    public void setTotals(BigDecimal subtotal, BigDecimal discount, BigDecimal total) {
        this.subtotal = subtotal;
        this.discount = discount;
        this.total = total;
    }

    public List<OrderItemEntity> getItems() {
        return Collections.unmodifiableList(items);
    }

    @Entity
    @Table(name = "order_items")
    @Inheritance(strategy = InheritanceType.SINGLE_TABLE)
    @DiscriminatorColumn(name = "item_type", discriminatorType = DiscriminatorType.STRING, length = 20)
    @Getter
    public abstract static class OrderItemEntity {
        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Long id;

        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "order_id", nullable = false)
        private OrderEntity parentOrder;

        @Column(nullable = false)
        private Integer position;

        void attachTo(OrderEntity order, int position) {
            this.parentOrder = order;
            this.position = position;
        }
    }

    @Entity
    @DiscriminatorValue("PIZZA")
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class PizzaItemEntity extends OrderItemEntity {
        @Enumerated(EnumType.STRING)
        @Column(name = "pizza_size")
        private PizzaSize pizzaSize;

        @Enumerated(EnumType.STRING)
        @Getter
        @Column(name = "crust")
        private CrustType crust;

        @Column(name = "stuffed_crust")
        private Boolean stuffedCrust;

        @Getter
        @Column(name = "signature_name")
        private String signatureKey;

        @Getter
        @ElementCollection
        @CollectionTable(name = "pizza_toppings", joinColumns = @JoinColumn(name = "order_item_id"))
        private List<PizzaToppingValue> toppings = new ArrayList<>();

        public PizzaItemEntity(PizzaSize size, CrustType crust, boolean stuffedCrust, String signatureKey,
                               List<PizzaToppingValue> toppings) {
            this.pizzaSize = size;
            this.crust = crust;
            this.stuffedCrust = stuffedCrust;
            this.signatureKey = signatureKey;
            this.toppings = new ArrayList<>(toppings);
        }

        public PizzaSize getSize() {
            return pizzaSize;
        }

        public boolean isStuffedCrust() {
            return Boolean.TRUE.equals(stuffedCrust);
        }
    }

    @Entity
    @DiscriminatorValue("DRINK")
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class DrinkItemEntity extends OrderItemEntity {
        @Enumerated(EnumType.STRING)
        @Column(name = "drink_size")
        private DrinkSize drinkSize;

        @Enumerated(EnumType.STRING)
        @Getter
        @Column(name = "drink_flavor")
        private DrinkFlavor flavor;

        public DrinkItemEntity(DrinkSize size, DrinkFlavor flavor) {
            this.drinkSize = size;
            this.flavor = flavor;
        }

        public DrinkSize getSize() {
            return drinkSize;
        }
    }

    @Entity
    @DiscriminatorValue("GARLIC_KNOTS")
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    @AllArgsConstructor
    public static class GarlicKnotsItemEntity extends OrderItemEntity {
        @Column(name = "quantity")
        private Integer quantity;

        public int getQuantity() {
            return quantity == null ? 1 : quantity;
        }
    }

    @Embeddable
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class PizzaToppingValue {
        @Column(name = "topping_id", nullable = false)
        private Long toppingId;

        @Column(name = "extra", nullable = false)
        private boolean extra;
    }

    @Entity
    @Table(name = "order_status_history")
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class OrderStatusHistoryEntity {
        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Long id;

        @Column(name = "order_id", nullable = false)
        private Long orderId;

        @Enumerated(EnumType.STRING)
        @Column(name = "from_status")
        private OrderStatus fromStatus;

        @Enumerated(EnumType.STRING)
        @Column(name = "to_status", nullable = false)
        private OrderStatus toStatus;

        @ManyToOne(fetch = FetchType.LAZY)
        @JoinColumn(name = "changed_by")
        private UserEntity changedBy;

        @Column(name = "changed_at", nullable = false)
        private Instant changedAt;

        public OrderStatusHistoryEntity(Long orderId, OrderStatus fromStatus, OrderStatus toStatus,
                                        UserEntity changedBy, Instant changedAt) {
            this.orderId = orderId;
            this.fromStatus = fromStatus;
            this.toStatus = toStatus;
            this.changedBy = changedBy;
            this.changedAt = changedAt;
        }
    }
}
