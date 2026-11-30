package com.pizzalicious.repository;

import com.pizzalicious.model.Order.OrderStatus;
import com.pizzalicious.model.entity.OrderEntity;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<OrderEntity, Long> {
    Optional<OrderEntity> findByIdAndCustomerId(Long id, Long customerId);

    List<OrderEntity> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    List<OrderEntity> findByStatusInOrderByPlacedAtAsc(Collection<OrderStatus> statuses);
}
