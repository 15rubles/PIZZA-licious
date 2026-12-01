package com.pizzalicious.service;

import com.pizzalicious.model.Money;
import com.pizzalicious.model.Order;
import com.pizzalicious.model.Order.PricingRule;
import com.pizzalicious.model.OrderItem;
import com.pizzalicious.model.entity.OrderEntity;
import com.pizzalicious.model.entity.ReceiptEntity;
import com.pizzalicious.model.entity.ReceiptEntity.ReceiptSnapshot;
import com.pizzalicious.repository.ReceiptRepository;
import com.pizzalicious.service.OrderEventHub.OrderPlacedEvent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class ReceiptService {
    private final ReceiptRepository receipts;
    private final ApplicationEventPublisher events;

    public ReceiptService(ReceiptRepository receipts, ApplicationEventPublisher events) {
        this.receipts = receipts;
        this.events = events;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ReceiptEntity createFor(OrderEntity entity, Order order) {
        String baseName = ReceiptFileNames.baseName(order.getPlacedAt());
        String receiptNumber = baseName + "-" + entity.getId();
        String text = ReceiptFormatter.format(order, receiptNumber);

        ReceiptEntity receipt = receipts.save(new ReceiptEntity(entity.getId(), receiptNumber,
                baseName + ".txt", snapshot(order, receiptNumber), text));

        events.publishEvent(new OrderPlacedEvent(entity.getId(), receipt.getId(), baseName, text));
        return receipt;
    }

    static ReceiptSnapshot snapshot(Order order, String receiptNumber) {
        List<ReceiptSnapshot.Line> lines = order.getItems().stream()
                .map(item -> new ReceiptSnapshot.Line(item.getName(), item.getDetails(), item.getPrice()))
                .toList();
        List<ReceiptSnapshot.Discount> discounts = order.getPricingRules().stream()
                .map(rule -> new ReceiptSnapshot.Discount(rule.getDescription(), Money.normalize(rule.discountFor(order))))
                .toList();
        return new ReceiptSnapshot(receiptNumber, order.getPlacedAt().toString(), lines,
                order.getSubtotal(), discounts, order.getTotal());
    }

    public static final class ReceiptFormatter {
        static final int WIDTH = 42;
        private static final DateTimeFormatter PLACED_AT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        private ReceiptFormatter() {
        }

        public static String format(Order order, String receiptNumber) {
            Objects.requireNonNull(order.getPlacedAt(), "Only placed orders have receipts");
            StringBuilder out = new StringBuilder();
            String heavy = "=".repeat(WIDTH);
            String light = "-".repeat(WIDTH);

            out.append(heavy).append('\n');
            out.append(center("PIZZA-licious")).append('\n');
            out.append(heavy).append('\n');
            out.append("Receipt: ").append(receiptNumber).append('\n');
            out.append("Placed:  ").append(order.getPlacedAt().format(PLACED_AT)).append('\n');
            out.append(light).append('\n');

            List<OrderItem> items = order.getItems();
            for (int i = 0; i < items.size(); i++) {
                OrderItem item = items.get(i);
                out.append(line((i + 1) + ". " + item.getName(), Money.format(item.getPrice()))).append('\n');
                for (String detail : item.getDetails()) {
                    out.append("   ").append(detail).append('\n');
                }
            }

            out.append(light).append('\n');
            out.append(line("Subtotal", Money.format(order.getSubtotal()))).append('\n');
            for (PricingRule rule : order.getPricingRules()) {
                BigDecimal discount = rule.discountFor(order);
                out.append(line(rule.getDescription(), "-" + Money.format(discount))).append('\n');
            }
            out.append(line("TOTAL", Money.format(order.getTotal()))).append('\n');
            out.append(heavy).append('\n');
            out.append(center("Thank you for your order!")).append('\n');
            return out.toString();
        }

        static String line(String left, String right) {
            int spaces = Math.max(1, WIDTH - left.length() - right.length());
            return left + " ".repeat(spaces) + right;
        }

        static String center(String text) {
            int pad = Math.max(0, (WIDTH - text.length()) / 2);
            return " ".repeat(pad) + text;
        }
    }

    public static final class ReceiptFileNames {
        private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

        private ReceiptFileNames() {
        }

        public static String baseName(LocalDateTime placedAt) {
            return placedAt.format(FORMAT);
        }

        public static String fileName(LocalDateTime placedAt) {
            return baseName(placedAt) + ".txt";
        }
    }

    public static class ReceiptFileWriter {
        private static final int MAX_ATTEMPTS = 100;

        private final Path directory;

        public ReceiptFileWriter(Path directory) {
            this.directory = directory;
        }

        public Path write(String baseName, String content) {
            try {
                Files.createDirectories(directory);
                for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
                    String name = attempt == 1 ? baseName + ".txt" : baseName + "-" + attempt + ".txt";
                    Path file = directory.resolve(name);
                    try {
                        Files.writeString(file, content, StandardCharsets.UTF_8,
                                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                        return file;
                    } catch (FileAlreadyExistsException taken) {
                    }
                }
                throw new IllegalStateException("Too many receipts named " + baseName);
            } catch (IOException e) {
                throw new UncheckedIOException("Could not write receipt " + baseName, e);
            }
        }
    }

    @Component
    public static class ReceiptFileListener {
        private static final Logger log = LoggerFactory.getLogger(ReceiptFileListener.class);

        private final ReceiptFileWriter writer;
        private final ReceiptRepository receipts;

        public ReceiptFileListener(ReceiptFileWriter writer, ReceiptRepository receipts) {
            this.writer = writer;
            this.receipts = receipts;
        }

        @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public void onOrderPlaced(OrderPlacedEvent event) {
            try {
                Path file = writer.write(event.fileBaseName(), event.receiptText());
                String actualName = file.getFileName().toString();
                if (!actualName.equals(event.fileBaseName() + ".txt")) {
                    receipts.findById(event.receiptId()).ifPresent(r -> r.setFileName(actualName));
                }
                log.info("Receipt for order {} written to {}", event.orderId(), file);
            } catch (RuntimeException e) {
                log.error("Could not write receipt file for order {}", event.orderId(), e);
            }
        }
    }
}
