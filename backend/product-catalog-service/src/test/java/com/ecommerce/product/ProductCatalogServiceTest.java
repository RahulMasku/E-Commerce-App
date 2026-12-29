package com.ecommerce.product;

import com.ecommerce.product.api.dto.ProductRequest;
import com.ecommerce.product.application.ProductCatalogService;
import com.ecommerce.product.common.exception.BusinessException;
import com.ecommerce.product.common.exception.ResourceNotFoundException;
import com.ecommerce.product.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductCatalogServiceTest {

    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductImageRepository imageRepository;

    private ProductCatalogService service;

    @BeforeEach
    void setUp() {
        service = new ProductCatalogService(categoryRepository, productRepository, imageRepository);
    }

    @Test
    void createProductRejectsDuplicateSku() {
        when(productRepository.existsBySkuIgnoreCase("SKU-100")).thenReturn(true);

        assertThatThrownBy(() -> service.createProduct(new ProductRequest(
                "sku-100", "Phone", "phone", "Desc", "Acme",
                new BigDecimal("499.99"), "INR", UUID.randomUUID(), null)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void createProductValidatesCategoryExists() {
        UUID catId = UUID.randomUUID();
        when(productRepository.existsBySkuIgnoreCase("SKU-101")).thenReturn(false);
        when(productRepository.existsBySlugIgnoreCase("phone-2")).thenReturn(false);
        when(categoryRepository.findById(catId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createProduct(new ProductRequest(
                "SKU-101", "Phone 2", "phone-2", "Desc", "Acme",
                new BigDecimal("599.99"), "INR", catId, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
