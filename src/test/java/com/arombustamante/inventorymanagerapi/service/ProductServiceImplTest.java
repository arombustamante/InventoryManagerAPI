package com.arombustamante.inventorymanagerapi.service;

import com.arombustamante.inventorymanagerapi.dto.ProductRequest;
import com.arombustamante.inventorymanagerapi.dto.ProductResponse;
import com.arombustamante.inventorymanagerapi.entity.Product;
import com.arombustamante.inventorymanagerapi.exception.ResourceNotFoundException;
import com.arombustamante.inventorymanagerapi.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductServiceImpl productService;

    private static Product product(Long id, String name, int stock) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setCategory("Tools");
        product.setStock(stock);
        product.setPrice(new BigDecimal("9.99"));
        return product;
    }

    @Test
    void findAll_returnsAllProductsAsResponses() {
        when(productRepository.findAll()).thenReturn(List.of(product(1L, "Hammer", 5), product(2L, "Saw", 3)));

        List<ProductResponse> result = productService.findAll();

        assertThat(result).extracting(ProductResponse::name).containsExactly("Hammer", "Saw");
    }

    @Test
    void findById_whenExists_returnsProduct() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product(1L, "Hammer", 5)));

        ProductResponse result = productService.findById(1L);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Hammer");
    }

    @Test
    void findById_whenMissing_throwsNotFound() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void create_copiesRequestFieldsAndSaves() {
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        ProductResponse result = productService.create(new ProductRequest("Drill", "Power tools", 7, new BigDecimal("120.0")));

        assertThat(result).isEqualTo(new ProductResponse(10L, "Drill", "Power tools", 7, new BigDecimal("120.0")));
    }

    @Test
    void update_keepsIdFromUrlAndUpdatesFields() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product(1L, "Hammer", 5)));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse result = productService.update(1L, new ProductRequest("Big hammer", "Tools", 2, new BigDecimal("15.0")));

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Big hammer");
        assertThat(result.stock()).isEqualTo(2);
    }

    @Test
    void update_whenMissing_throwsNotFoundAndDoesNotSave() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.update(99L, new ProductRequest("X", "Y", 1, new BigDecimal("1.0"))))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(productRepository, never()).save(any());
    }

    @Test
    void delete_whenExists_deletesProduct() {
        Product existing = product(1L, "Hammer", 5);
        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));

        productService.delete(1L);

        verify(productRepository).delete(existing);
    }

    @Test
    void delete_whenMissing_throwsNotFound() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(productRepository, never()).delete(any());
    }

}
