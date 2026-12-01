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
import java.util.Objects;

@Entity
@Table(name = "orders")
public class OrderEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private UserEntity customer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal discount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(name = "promo_code")
    private String promoCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "placed_at")
    private Instant placedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    @OneToMany(mappedBy = "parentOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<OrderItemEntity> items = new ArrayList<>();

    protected OrderEntity() {
    }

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

    public Long getId() {
        return id;
    }

    public UserEntity getCustomer() {
        return customer;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public String getPromoCode() {
        return promoCode;
    }

    public void setPromoCode(String promoCode) {
        this.promoCode = promoCode;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }

    public void setPlacedAt(Instant placedAt) {
        this.placedAt = placedAt;
    }

    public Long getVersion() {
        return version;
    }

    public List<OrderItemEntity> getItems() {
        return Collections.unmodifiableList(items);
    }

    @Entity
    @Table(name = "order_items")
    @Inheritance(strategy = InheritanceType.SINGLE_TABLE)
    @DiscriminatorColumn(name = "item_type", discriminatorType = DiscriminatorType.STRING, length = 20)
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

        public Long getId() {
            return id;
        }

        public OrderEntity getParentOrder() {
            return parentOrder;
        }

        public Integer getPosition() {
            return position;
        }
    }

    @Entity
    @DiscriminatorValue("PIZZA")
    public static class PizzaItemEntity extends OrderItemEntity {
        @Enumerated(EnumType.STRING)
        @Column(name = "pizza_size")
        private PizzaSize pizzaSize;

        @Enumerated(EnumType.STRING)
        @Column(name = "crust")
        private CrustType crust;

        @Column(name = "stuffed_crust")
        private Boolean stuffedCrust;

        @Column(name = "signature_name")
        private String signatureKey;

        @ElementCollection
        @CollectionTable(name = "pizza_toppings", joinColumns = @JoinColumn(name = "order_item_id"))
        private List<PizzaToppingValue> toppings = new ArrayList<>();

        protected PizzaItemEntity() {
        }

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

        public CrustType getCrust() {
            return crust;
        }

        public boolean isStuffedCrust() {
            return Boolean.TRUE.equals(stuffedCrust);
        }

        public String getSignatureKey() {
            return signatureKey;
        }

        public List<PizzaToppingValue> getToppings() {
            return toppings;
        }
    }

    @Entity
    @DiscriminatorValue("DRINK")
    public static class DrinkItemEntity extends OrderItemEntity {
        @Enumerated(EnumType.STRING)
        @Column(name = "drink_size")
        private DrinkSize drinkSize;

        @Enumerated(EnumType.STRING)
        @Column(name = "drink_flavor")
        private DrinkFlavor flavor;

        protected DrinkItemEntity() {
        }

        public DrinkItemEntity(DrinkSize size, DrinkFlavor flavor) {
            this.drinkSize = size;
            this.flavor = flavor;
        }

        public DrinkSize getSize() {
            return drinkSize;
        }

        public DrinkFlavor getFlavor() {
            return flavor;
        }
    }

    @Entity
    @DiscriminatorValue("GARLIC_KNOTS")
    public static class GarlicKnotsItemEntity extends OrderItemEntity {
        @Column(name = "quantity")
        private Integer quantity;

        protected GarlicKnotsItemEntity() {
        }

        public GarlicKnotsItemEntity(int quantity) {
            this.quantity = quantity;
        }

        public int getQuantity() {
            return quantity == null ? 1 : quantity;
        }
    }

    @Embeddable
    public static class PizzaToppingValue {
        @Column(name = "topping_id", nullable = false)
        private Long toppingId;

        @Column(name = "extra", nullable = false)
        private boolean extra;

        protected PizzaToppingValue() {
        }

        public PizzaToppingValue(Long toppingId, boolean extra) {
            this.toppingId = toppingId;
            this.extra = extra;
        }

        public Long getToppingId() {
            return toppingId;
        }

        public boolean isExtra() {
            return extra;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof PizzaToppingValue other)) {
                return false;
            }
            return extra == other.extra && Objects.equals(toppingId, other.toppingId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(toppingId, extra);
        }
    }

    @Entity
    @Table(name = "order_status_history")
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

        protected OrderStatusHistoryEntity() {
        }

        public OrderStatusHistoryEntity(Long orderId, OrderStatus fromStatus, OrderStatus toStatus,
                                        UserEntity changedBy, Instant changedAt) {
            this.orderId = orderId;
            this.fromStatus = fromStatus;
            this.toStatus = toStatus;
            this.changedBy = changedBy;
            this.changedAt = changedAt;
        }

        public Long getId() {
            return id;
        }

        public Long getOrderId() {
            return orderId;
        }

        public OrderStatus getFromStatus() {
            return fromStatus;
        }

        public OrderStatus getToStatus() {
            return toStatus;
        }

        public UserEntity getChangedBy() {
            return changedBy;
        }

        public Instant getChangedAt() {
            return changedAt;
        }
    }
}
