package com.arombustamante.inventorymanagerapi.service;

import com.arombustamante.inventorymanagerapi.dto.ProductRequest;
import com.arombustamante.inventorymanagerapi.dto.ProductResponse;

import java.util.List;

public interface ProductService {

    List<ProductResponse> productList();

    ProductResponse productSave(ProductRequest request);

    ProductResponse productUpdate(Long id, ProductRequest request);

    void productDelete(Long id);

    ProductResponse productFindById(Long id);

}
