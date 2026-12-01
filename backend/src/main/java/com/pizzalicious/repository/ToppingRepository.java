package com.pizzalicious.repository;

import com.pizzalicious.model.entity.ToppingEntity;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ToppingRepository extends JpaRepository<ToppingEntity, Long> {
}
