package com.arombustamante.inventorymanagerapi.service;

import com.arombustamante.inventorymanagerapi.dto.ProductRequest;
import com.arombustamante.inventorymanagerapi.dto.ProductResponse;

import java.util.List;

public interface ProductService {

    List<ProductResponse> findAll();

    ProductResponse findById(Long id);

    ProductResponse create(ProductRequest request);

    ProductResponse update(Long id, ProductRequest request);

    void delete(Long id);

}
