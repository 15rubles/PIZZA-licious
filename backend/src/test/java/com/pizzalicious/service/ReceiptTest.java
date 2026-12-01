package com.pizzalicious.service;

import com.pizzalicious.model.Order;
import com.pizzalicious.model.Order.PercentOffPromo;
import com.pizzalicious.model.OrderItem.Drink;
import com.pizzalicious.model.OrderItem.DrinkFlavor;
import com.pizzalicious.model.OrderItem.DrinkSize;
import com.pizzalicious.model.Pizza;
import com.pizzalicious.model.Pizza.CrustType;
import com.pizzalicious.model.Pizza.PizzaSize;
import com.pizzalicious.service.ReceiptService.ReceiptFileNames;
import com.pizzalicious.service.ReceiptService.ReceiptFileWriter;
import com.pizzalicious.service.ReceiptService.ReceiptFormatter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

class ReceiptTest {
    private static final LocalDateTime PLACED = LocalDateTime.of(2023, 3, 29, 12, 15, 23);

    @TempDir
    Path receiptsDir;

    private static Order sampleOrder() {
        Order order = new Order();
        order.addItem(Pizza.builder().size(PizzaSize.LARGE).crust(CrustType.THIN)
                .extra("pepperoni").topping("mozzarella").topping("marinara").build());
        order.addItem(new Drink(DrinkSize.MEDIUM, DrinkFlavor.COLA));
        order.applyPricingRule(new PercentOffPromo("PIZZA10", 10));
        order.place(PLACED);
        return order;
    }

    @Test
    void fileNameFollowsTheSpecPattern() {
        assertThat(ReceiptFileNames.fileName(PLACED)).isEqualTo("20230329-121523.txt");
    }

    @Test
    void receiptListsItemsDetailsDiscountAndTotal() {
        String text = ReceiptFormatter.format(sampleOrder(), "20230329-121523");

        assertThat(text)
                .contains("Receipt: 20230329-121523")
                .contains("Placed:  2023-03-29 12:15:23")
                .contains("1. Custom Pizza")
                .contains("   Large 16\", Thin crust")
                .contains("   Meats: pepperoni (extra)")
                .contains("2. Medium Cola")
                .contains("PIZZA10 (10% off)")
                .contains("-$2.58");
        assertThat(text.lines()).anySatisfy(line ->
                assertThat(line).startsWith("TOTAL").endsWith("$23.17"));
    }

    @Test
    void amountsAreRightAligned() {
        String text = ReceiptFormatter.format(sampleOrder(), "20230329-121523");

        assertThat(text.lines().filter(line -> line.endsWith("$23.25")))
                .allSatisfy(line -> assertThat(line).hasSize(ReceiptFormatter.WIDTH));
    }

    @Test
    void writesFileNamedAfterPlacedTime() throws IOException {
        ReceiptFileWriter writer = new ReceiptFileWriter(receiptsDir);

        Path file = writer.write("20230329-121523", "hello");

        assertThat(file.getFileName().toString()).isEqualTo("20230329-121523.txt");
        assertThat(Files.readString(file)).isEqualTo("hello");
    }

    @Test
    void sameSecondOrdersDoNotOverwriteEachOther() throws IOException {
        ReceiptFileWriter writer = new ReceiptFileWriter(receiptsDir);

        Path first = writer.write("20230329-121523", "first");
        Path second = writer.write("20230329-121523", "second");
        Path third = writer.write("20230329-121523", "third");

        assertThat(second.getFileName().toString()).isEqualTo("20230329-121523-2.txt");
        assertThat(third.getFileName().toString()).isEqualTo("20230329-121523-3.txt");
        assertThat(Files.readString(first)).isEqualTo("first");
    }
}
