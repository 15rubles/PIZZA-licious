package com.pizzalicious.service;

import com.pizzalicious.model.Order.OrderStatus;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
public class OrderEventHub {
    private static final Logger log = LoggerFactory.getLogger(OrderEventHub.class);
    private static final long TIMEOUT_MS = Duration.ofMinutes(30).toMillis();

    private final List<SseEmitter> kitchen = new CopyOnWriteArrayList<>();
    private final Map<Long, List<SseEmitter>> byOrder = new ConcurrentHashMap<>();

    public SseEmitter subscribeKitchen() {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        kitchen.add(emitter);
        Runnable remove = () -> kitchen.remove(emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> remove.run());
        sendConnected(emitter);
        return emitter;
    }

    public SseEmitter subscribeOrder(Long orderId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        byOrder.computeIfAbsent(orderId, id -> new CopyOnWriteArrayList<>()).add(emitter);
        Runnable remove = () -> byOrder.computeIfPresent(orderId, (id, list) -> {
            list.remove(emitter);
            return list.isEmpty() ? null : list;
        });
        emitter.onCompletion(remove);
        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> remove.run());
        sendConnected(emitter);
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderUpdated(OrderUpdatedEvent event) {
        broadcast(kitchen, "order", event);
        broadcast(byOrder.getOrDefault(event.orderId(), List.of()), "status", event);
    }

    @Scheduled(fixedRate = 25_000)
    public void heartbeat() {
        heartbeat(kitchen);
        byOrder.values().forEach(this::heartbeat);
    }

    public int connectionCount() {
        return kitchen.size() + byOrder.values().stream().mapToInt(List::size).sum();
    }

    private void heartbeat(List<SseEmitter> emitters) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException e) {
                emitters.remove(emitter);
            }
        }
    }

    private void broadcast(List<SseEmitter> emitters, String name, Object data) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(name).data(data));
            } catch (IOException | IllegalStateException e) {
                log.debug("Dropping closed SSE connection: {}", e.getMessage());
                emitters.remove(emitter);
            }
        }
    }

    private void sendConnected(SseEmitter emitter) {
        try {
            emitter.send(SseEmitter.event().name("connected").data("ok"));
        } catch (IOException e) {
            emitter.completeWithError(e);
        }
    }

    public record OrderUpdatedEvent(Long orderId, OrderStatus status) {
    }

    public record OrderPlacedEvent(Long orderId, Long receiptId, String fileBaseName, String receiptText) {
    }
}
