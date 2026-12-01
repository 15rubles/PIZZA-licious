package com.pizzalicious.service;

import com.pizzalicious.model.Order;
import com.pizzalicious.model.Order.OrderStatus;
import com.pizzalicious.model.entity.OrderEntity;
import com.pizzalicious.repository.OrderRepository;
import com.pizzalicious.service.OrderMapper.OrderResponseFactory;
import com.pizzalicious.service.OrderService.NotFoundException;
import com.pizzalicious.service.OrderService.OrderStatusRecorder;
import com.pizzalicious.view.OrderDtos.OrderResponse;
import com.pizzalicious.view.OrderDtos.StatusChangeRequest;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class KitchenService {
    static final Set<OrderStatus> ACTIVE = EnumSet.of(
            OrderStatus.PLACED, OrderStatus.PREPARING, OrderStatus.BAKING, OrderStatus.READY);

    private final OrderRepository orders;
    private final OrderMapper mapper;
    private final OrderResponseFactory responses;
    private final OrderStatusRecorder statusRecorder;

    public KitchenService(OrderRepository orders, OrderMapper mapper, OrderResponseFactory responses,
                          OrderStatusRecorder statusRecorder) {
        this.orders = orders;
        this.mapper = mapper;
        this.responses = responses;
        this.statusRecorder = statusRecorder;
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> queue(Set<OrderStatus> statuses) {
        Set<OrderStatus> wanted = statuses == null || statuses.isEmpty()
                ? EnumSet.copyOf(ACTIVE) : EnumSet.copyOf(statuses);
        wanted.remove(OrderStatus.DRAFT);
        if (wanted.isEmpty()) {
            return List.of();
        }
        return orders.findByStatusInOrderByPlacedAtAsc(wanted).stream()
                .map(e -> responses.summary(e, mapper.toDomain(e)))
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long orderId) {
        OrderEntity entity = load(orderId);
        return responses.detailed(entity, mapper.toDomain(entity));
    }

    public OrderResponse changeStatus(Long orderId, StatusChangeRequest request, Long employeeId) {
        OrderEntity entity = load(orderId);
        if (!entity.getVersion().equals(request.version())) {
            throw new OptimisticLockingFailureException(
                    "Order " + orderId + " was updated by someone else. Refresh and try again.");
        }

        Order order = mapper.toDomain(entity);
        OrderStatus from = order.getStatus();
        switch (request.action()) {
            case ADVANCE -> order.advance();
            case CANCEL -> order.cancel();
        }

        mapper.copyState(order, entity);
        orders.flush();
        statusRecorder.record(entity, from, order.getStatus(), employeeId);
        return responses.detailed(entity, order);
    }

    private OrderEntity load(Long orderId) {
        return orders.findById(orderId)
                .filter(e -> e.getStatus() != OrderStatus.DRAFT)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " not found"));
    }
}
