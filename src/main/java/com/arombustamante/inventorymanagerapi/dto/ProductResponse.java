package com.arombustamante.inventorymanagerapi.dto;

import com.arombustamante.inventorymanagerapi.entity.Product;

import java.math.BigDecimal;

public record ProductResponse(
        Long id,
        String name,
        String category,
        Integer stock,
        BigDecimal price
) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getCategory(),
                product.getStock(),
                product.getPrice()
        );
    }

}
