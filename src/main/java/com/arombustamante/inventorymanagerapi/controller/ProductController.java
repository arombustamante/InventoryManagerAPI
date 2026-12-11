package com.arombustamante.inventorymanagerapi.controller;

import com.arombustamante.inventorymanagerapi.dto.ProductRequest;
import com.arombustamante.inventorymanagerapi.dto.ProductResponse;
import com.arombustamante.inventorymanagerapi.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    @Autowired
    private ProductService productService;

    @GetMapping
    public List<ProductResponse> getAll() {
        return productService.productList();
    }

    @GetMapping("/{id}")
    public ProductResponse getById(@PathVariable Long id) {
        return productService.productFindById(id);
    }

    @PostMapping
    public ProductResponse create(@Valid @RequestBody ProductRequest request) {
        return productService.productSave(request);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        productService.productDelete(id);
    }

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return productService.productUpdate(id, request);
    }

}
