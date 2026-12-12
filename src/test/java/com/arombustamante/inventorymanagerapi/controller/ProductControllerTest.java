package com.arombustamante.inventorymanagerapi.controller;

import com.arombustamante.inventorymanagerapi.dto.ProductRequest;
import com.arombustamante.inventorymanagerapi.dto.ProductResponse;
import com.arombustamante.inventorymanagerapi.exception.ResourceNotFoundException;
import com.arombustamante.inventorymanagerapi.security.JwtAuthFilter;
import com.arombustamante.inventorymanagerapi.security.SecurityConfig;
import com.arombustamante.inventorymanagerapi.security.SecurityProblemHandler;
import com.arombustamante.inventorymanagerapi.service.JwtService;
import com.arombustamante.inventorymanagerapi.service.ProductService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import({SecurityConfig.class, JwtAuthFilter.class, SecurityProblemHandler.class})
class ProductControllerTest {

    private static final String ADMIN_TOKEN = "Bearer admin-token";
    private static final String USER_TOKEN = "Bearer user-token";

    private static final String VALID_PRODUCT = """
            {"name": "Hammer", "category": "Tools", "stock": 5, "price": 9.99}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private JwtService jwtService;

    @BeforeEach
    void setUpTokens() {
        when(jwtService.extractUsername("admin-token")).thenReturn("admin@test.com");
        when(jwtService.extractRoles("admin-token")).thenReturn(List.of("ADMIN"));
        when(jwtService.extractUsername("user-token")).thenReturn("user@test.com");
        when(jwtService.extractRoles("user-token")).thenReturn(List.of("USER"));
    }

    // --- Security ---

    @Test
    void withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Authentication required"));
        verifyNoInteractions(productService);
    }

    @Test
    void withInvalidToken_returns401() throws Exception {
        when(jwtService.extractUsername("bad-token")).thenThrow(new JwtException("invalid"));

        mockMvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, "Bearer bad-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid or expired token"));
        verifyNoInteractions(productService);
    }

    @Test
    void withNonAdminRole_returns403() throws Exception {
        mockMvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, USER_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value("You do not have permission to access this resource"));
        verifyNoInteractions(productService);
    }

    // --- Endpoints ---

    @Test
    void getAll_returnsProducts() throws Exception {
        when(productService.findAll()).thenReturn(List.of(
                new ProductResponse(1L, "Hammer", "Tools", 5, new BigDecimal("9.99"))));

        mockMvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, ADMIN_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("Hammer"));
    }

    @Test
    void getById_whenMissing_returns404() throws Exception {
        when(productService.findById(99L))
                .thenThrow(new ResourceNotFoundException("Product not found with id: 99"));

        mockMvc.perform(get("/api/products/99").header(HttpHeaders.AUTHORIZATION, ADMIN_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Product not found with id: 99"));
    }

    @Test
    void getById_withNonNumericId_returns400() throws Exception {
        mockMvc.perform(get("/api/products/abc").header(HttpHeaders.AUTHORIZATION, ADMIN_TOKEN))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_withValidBody_returns201WithLocation() throws Exception {
        when(productService.create(any(ProductRequest.class)))
                .thenReturn(new ProductResponse(1L, "Hammer", "Tools", 5, new BigDecimal("9.99")));

        mockMvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, ADMIN_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PRODUCT))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "http://localhost/api/products/1"))
                .andExpect(jsonPath("$.id").value(1));

        verify(productService).create(new ProductRequest("Hammer", "Tools", 5, new BigDecimal("9.99")));
    }

    @Test
    void create_withInvalidBody_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, ADMIN_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "", "category": "Tools", "stock": -1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.stock").exists())
                .andExpect(jsonPath("$.errors.price").exists());
        verifyNoInteractions(productService);
    }

    @Test
    void create_withMoreThanTwoDecimalsInPrice_returns400() throws Exception {
        mockMvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, ADMIN_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Hammer", "category": "Tools", "stock": 5, "price": 9.999}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.price").exists());
        verifyNoInteractions(productService);
    }

    @Test
    void create_withMalformedJson_returns400() throws Exception {
        mockMvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, ADMIN_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_usesIdFromUrl() throws Exception {
        when(productService.update(eq(1L), any(ProductRequest.class)))
                .thenReturn(new ProductResponse(1L, "Hammer", "Tools", 5, new BigDecimal("9.99")));

        mockMvc.perform(put("/api/products/1")
                        .header(HttpHeaders.AUTHORIZATION, ADMIN_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_PRODUCT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void delete_whenExists_returns204() throws Exception {
        mockMvc.perform(delete("/api/products/1").header(HttpHeaders.AUTHORIZATION, ADMIN_TOKEN))
                .andExpect(status().isNoContent());
        verify(productService).delete(1L);
    }

    @Test
    void delete_whenMissing_returns404() throws Exception {
        doThrow(new ResourceNotFoundException("Product not found with id: 99"))
                .when(productService).delete(99L);

        mockMvc.perform(delete("/api/products/99").header(HttpHeaders.AUTHORIZATION, ADMIN_TOKEN))
                .andExpect(status().isNotFound());
    }

}
