package com.pizzalicious.repository;

import com.pizzalicious.model.entity.ReceiptEntity;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceiptRepository extends JpaRepository<ReceiptEntity, Long> {
    Optional<ReceiptEntity> findByOrderId(Long orderId);
}
