package com.arombustamante.inventorymanagerapi.repository;

import com.arombustamante.inventorymanagerapi.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
