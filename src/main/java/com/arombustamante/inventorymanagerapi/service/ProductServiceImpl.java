package com.arombustamante.inventorymanagerapi.service;

import com.arombustamante.inventorymanagerapi.dto.ProductRequest;
import com.arombustamante.inventorymanagerapi.dto.ProductResponse;
import com.arombustamante.inventorymanagerapi.entity.Product;
import com.arombustamante.inventorymanagerapi.exception.ResourceNotFoundException;
import com.arombustamante.inventorymanagerapi.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProductServiceImpl implements ProductService {

    @Autowired
    private ProductRepository productRepository;

    @Override
    public List<ProductResponse> productList() {
        return productRepository.findAll().stream()
                .map(ProductResponse::from)
                .toList();
    }

    @Override
    public ProductResponse productSave(ProductRequest request) {
        Product product = new Product();
        applyRequest(product, request);
        return ProductResponse.from(productRepository.save(product));
    }

    @Override
    public ProductResponse productUpdate(Long id, ProductRequest request) {
        Product productExist = findProduct(id);
        applyRequest(productExist, request);
        return ProductResponse.from(productRepository.save(productExist));
    }

    @Override
    public void productDelete(Long id) {
        productRepository.delete(findProduct(id));
    }

    @Override
    public ProductResponse productFindById(Long id) {
        return ProductResponse.from(findProduct(id));
    }

    private Product findProduct(Long id) {
        return productRepository.findById(id).orElseThrow(
                () -> new ResourceNotFoundException("Product not found with id: " + id)
        );
    }

    // The id always comes from the URL or the database, never from the request body.
    private void applyRequest(Product product, ProductRequest request) {
        product.setName(request.name());
        product.setCategory(request.category());
        product.setStock(request.stock());
        product.setPrice(request.price());
    }
}
