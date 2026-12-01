package com.pizzalicious.controller;

import com.pizzalicious.model.Order.OrderStatus;
import com.pizzalicious.service.AuthService.AppUserDetails;
import com.pizzalicious.service.KitchenService;
import com.pizzalicious.service.OrderEventHub;
import com.pizzalicious.view.OrderDtos.OrderResponse;
import com.pizzalicious.view.OrderDtos.StatusChangeRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/kitchen")
@Tag(name = "Kitchen")
public class KitchenController {
    private final KitchenService kitchen;
    private final OrderEventHub eventHub;

    public KitchenController(KitchenService kitchen, OrderEventHub eventHub) {
        this.kitchen = kitchen;
        this.eventHub = eventHub;
    }

    @Operation(summary = "Order queue, oldest first. Default: PLACED, PREPARING, BAKING, READY")
    @GetMapping("/orders")
    public List<OrderResponse> queue(@RequestParam(name = "status", required = false) Set<OrderStatus> statuses) {
        return kitchen.queue(statuses);
    }

    @GetMapping("/orders/{id}")
    public OrderResponse get(@PathVariable Long id) {
        return kitchen.get(id);
    }

    @Operation(summary = "Move an order forward or cancel it. 409 if the version is stale or the move is illegal")
    @PatchMapping("/orders/{id}/status")
    public OrderResponse changeStatus(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id,
                                      @Valid @RequestBody StatusChangeRequest body) {
        return kitchen.changeStatus(id, body, user.getId());
    }

    @Operation(summary = "Live feed of new and updated orders (Server-Sent Events)")
    @GetMapping(path = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events() {
        return eventHub.subscribeKitchen();
    }
}
