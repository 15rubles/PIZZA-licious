package com.pizzalicious.controller;

import com.pizzalicious.service.AuthService.AppUserDetails;
import com.pizzalicious.service.OrderEventHub;
import com.pizzalicious.service.OrderService;
import com.pizzalicious.view.OrderDtos.AddDrinkRequest;
import com.pizzalicious.view.OrderDtos.AddGarlicKnotsRequest;
import com.pizzalicious.view.OrderDtos.AddPizzaRequest;
import com.pizzalicious.view.OrderDtos.OrderResponse;
import com.pizzalicious.view.OrderDtos.PromoCodeRequest;
import com.pizzalicious.view.OrderDtos.ReceiptResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Customer orders")
public class OrderController {
    private final OrderService orders;
    private final OrderEventHub eventHub;

    public OrderController(OrderService orders, OrderEventHub eventHub) {
        this.orders = orders;
        this.eventHub = eventHub;
    }

    @Operation(summary = "Start a new order (Home screen: New Order)")
    @PostMapping
    public ResponseEntity<OrderResponse> create(@AuthenticationPrincipal AppUserDetails user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orders.create(user.getId()));
    }

    @Operation(summary = "My orders, newest first")
    @GetMapping("/mine")
    public List<OrderResponse> mine(@AuthenticationPrincipal AppUserDetails user) {
        return orders.mine(user.getId());
    }

    @Operation(summary = "Order details and total (Order + Checkout screens)")
    @GetMapping("/{id}")
    public OrderResponse get(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id) {
        return orders.get(user.getId(), id);
    }

    @Operation(summary = "Add a custom or signature pizza")
    @PostMapping("/{id}/pizzas")
    public OrderResponse addPizza(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id,
                                  @Valid @RequestBody AddPizzaRequest body) {
        return orders.addPizza(user.getId(), id, body);
    }

    @PostMapping("/{id}/drinks")
    public OrderResponse addDrink(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id,
                                  @Valid @RequestBody AddDrinkRequest body) {
        return orders.addDrink(user.getId(), id, body);
    }

    @Operation(summary = "Add garlic knots (body optional, quantity defaults to 1)")
    @PostMapping("/{id}/garlic-knots")
    public OrderResponse addGarlicKnots(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id,
                                        @Valid @RequestBody(required = false) AddGarlicKnotsRequest body) {
        return orders.addGarlicKnots(user.getId(), id, body == null ? null : body.quantity());
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public OrderResponse removeItem(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id,
                                    @PathVariable Long itemId) {
        return orders.removeItem(user.getId(), id, itemId);
    }

    @PostMapping("/{id}/promo")
    public OrderResponse applyPromo(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id,
                                    @Valid @RequestBody PromoCodeRequest body) {
        return orders.applyPromo(user.getId(), id, body.code());
    }

    @DeleteMapping("/{id}/promo")
    public OrderResponse removePromo(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id) {
        return orders.removePromo(user.getId(), id);
    }

    @Operation(summary = "Confirm the order: validates, places it and creates the receipt")
    @PostMapping("/{id}/checkout")
    public OrderResponse checkout(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id) {
        return orders.checkout(user.getId(), id);
    }

    @Operation(summary = "Cancel: a draft is deleted (204), a placed order becomes CANCELLED (200)")
    @DeleteMapping("/{id}")
    public ResponseEntity<OrderResponse> cancel(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id) {
        return orders.cancel(user.getId(), id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary = "Receipt as JSON, or ?format=txt to download the text file")
    @GetMapping("/{id}/receipt")
    public ResponseEntity<?> receipt(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id,
                                     @RequestParam(defaultValue = "json") String format) {
        ReceiptResponse receipt = orders.receipt(user.getId(), id);
        if ("txt".equalsIgnoreCase(format)) {
            return ResponseEntity.ok()
                    .contentType(new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8))
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.attachment().filename(receipt.fileName()).build().toString())
                    .body(receipt.text());
        }
        return ResponseEntity.ok(receipt);
    }

    @Operation(summary = "Live status updates for one order (Server-Sent Events)")
    @GetMapping(path = "/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id) {
        orders.assertOwned(user.getId(), id);
        return eventHub.subscribeOrder(id);
    }
}
