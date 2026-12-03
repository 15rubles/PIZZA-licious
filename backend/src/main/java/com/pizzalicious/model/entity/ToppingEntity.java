package com.pizzalicious.model.entity;

import com.pizzalicious.model.Topping.ToppingCategory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "toppings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ToppingEntity {
    @Id
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ToppingCategory category;
}
