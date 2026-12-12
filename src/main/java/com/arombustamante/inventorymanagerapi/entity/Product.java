package com.arombustamante.inventorymanagerapi.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Entity
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String category;
    private Integer stock;
    // BigDecimal avoids rounding errors that double has with money (0.1 + 0.2 != 0.3).
    @Column(precision = 12, scale = 2)
    private BigDecimal price;

}
