package com.arombustamante.inventorymanagerapi.service;

import com.arombustamante.inventorymanagerapi.dto.ProductRequest;
import com.arombustamante.inventorymanagerapi.dto.ProductResponse;
import com.arombustamante.inventorymanagerapi.entity.Product;
import com.arombustamante.inventorymanagerapi.exception.ResourceNotFoundException;
import com.arombustamante.inventorymanagerapi.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;

    @Override
    public List<ProductResponse> findAll() {
        return productRepository.findAll().stream()
                .map(ProductResponse::from)
                .toList();
    }

    @Override
    public ProductResponse findById(Long id) {
        return ProductResponse.from(findProduct(id));
    }

    @Override
    public ProductResponse create(ProductRequest request) {
        Product product = new Product();
        applyRequest(product, request);
        return ProductResponse.from(productRepository.save(product));
    }

    @Override
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = findProduct(id);
        applyRequest(product, request);
        return ProductResponse.from(productRepository.save(product));
    }

    @Override
    public void delete(Long id) {
        productRepository.delete(findProduct(id));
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
