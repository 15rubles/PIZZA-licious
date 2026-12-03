package com.pizzalicious.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "receipts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReceiptEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false, unique = true)
    private Long orderId;

    @Column(name = "receipt_number", nullable = false, unique = true)
    private String receiptNumber;

    @Setter
    @Column(name = "file_name", nullable = false)
    private String fileName;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "snapshot", nullable = false)
    private ReceiptSnapshot snapshot;

    @Column(name = "text_body", nullable = false, columnDefinition = "text")
    private String textBody;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public ReceiptEntity(Long orderId, String receiptNumber, String fileName, ReceiptSnapshot snapshot,
                         String textBody) {
        this.orderId = orderId;
        this.receiptNumber = receiptNumber;
        this.fileName = fileName;
        this.snapshot = snapshot;
        this.textBody = textBody;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public record ReceiptSnapshot(
            String receiptNumber,
            String placedAt,
            List<Line> items,
            BigDecimal subtotal,
            List<Discount> discounts,
            BigDecimal total) {
        public record Line(String name, List<String> details, BigDecimal price) {
        }

        public record Discount(String description, BigDecimal amount) {
        }
    }
}
