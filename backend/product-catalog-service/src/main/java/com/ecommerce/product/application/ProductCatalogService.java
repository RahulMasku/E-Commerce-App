package com.ecommerce.product.application;

import com.ecommerce.product.api.dto.*;
import com.ecommerce.product.common.exception.BusinessException;
import com.ecommerce.product.common.exception.ResourceNotFoundException;
import com.ecommerce.product.domain.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class ProductCatalogService {

    private static final Logger log = LoggerFactory.getLogger(ProductCatalogService.class);

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductImageRepository imageRepository;

    public ProductCatalogService(
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            ProductImageRepository imageRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.imageRepository = imageRepository;
    }

    // === Category Operations ===

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        return categoryRepository.findAll().stream()
                .map(this::toCategoryResponse)
                .toList();
    }

    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {
        String slug = request.slug().trim().toLowerCase();
        if (categoryRepository.existsBySlugIgnoreCase(slug)) {
            throw new BusinessException("Category slug already exists", HttpStatus.CONFLICT);
        }
        if (request.parentId() != null && !categoryRepository.existsById(request.parentId())) {
            throw new ResourceNotFoundException("Parent category not found");
        }
        Category category = new Category(
                UUID.randomUUID(),
                request.name().trim(),
                slug,
                request.description(),
                request.parentId()
        );
        categoryRepository.save(category);
        return toCategoryResponse(category);
    }

    @Transactional
    public CategoryResponse updateCategory(UUID categoryId, CategoryRequest request) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        String slug = request.slug().trim().toLowerCase();
        if (!category.getSlug().equalsIgnoreCase(slug) && categoryRepository.existsBySlugIgnoreCase(slug)) {
            throw new BusinessException("Category slug already exists", HttpStatus.CONFLICT);
        }
        if (request.parentId() != null) {
            if (request.parentId().equals(categoryId)) {
                throw new BusinessException("Category cannot be its own parent", HttpStatus.BAD_REQUEST);
            }
            if (!categoryRepository.existsById(request.parentId())) {
                throw new ResourceNotFoundException("Parent category not found");
            }
        }
        category.setName(request.name().trim());
        category.setSlug(slug);
        category.setDescription(request.description());
        category.setParentId(request.parentId());
        categoryRepository.save(category);
        return toCategoryResponse(category);
    }

    @Transactional
    public void deleteCategory(UUID categoryId) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        if (productRepository.existsByCategoryId(categoryId)) {
            throw new BusinessException("Cannot delete category with assigned products", HttpStatus.CONFLICT);
        }
        categoryRepository.delete(category);
    }

    // === Product Operations ===

    @Transactional(readOnly = true)
    public Page<ProductResponse> searchProducts(
            String query,
            UUID categoryId,
            String brand,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean includeInactive,
            Pageable pageable) {
        Boolean activeOnly = Boolean.TRUE.equals(includeInactive) ? null : Boolean.TRUE;
        var spec = ProductSpecifications.withFilters(query, categoryId, brand, minPrice, maxPrice, activeOnly);
        return productRepository.findAll(spec, pageable).map(this::toProductResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProduct(UUID productId, boolean isAdminOrInternal) {
        Product product = findProductOrThrow(productId);
        if (!isAdminOrInternal && !product.isActive()) {
            throw new ResourceNotFoundException("Product not found");
        }
        return toProductResponse(product);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getProductsBatch(List<UUID> productIds) {
        return productRepository.findAllByIdIn(productIds).stream()
                .map(this::toProductResponse)
                .toList();
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        String sku = request.sku().trim().toUpperCase();
        String slug = request.slug().trim().toLowerCase();
        if (productRepository.existsBySkuIgnoreCase(sku)) {
            throw new BusinessException("Product SKU already exists", HttpStatus.CONFLICT);
        }
        if (productRepository.existsBySlugIgnoreCase(slug)) {
            throw new BusinessException("Product slug already exists", HttpStatus.CONFLICT);
        }
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

        String currency = StringUtils.hasText(request.currency()) ? request.currency().trim().toUpperCase() : "INR";
        Product product = new Product(
                UUID.randomUUID(),
                sku,
                request.name().trim(),
                slug,
                request.description(),
                request.brand() != null ? request.brand().trim() : null,
                request.price(),
                currency,
                category,
                request.imageUrl()
        );
        productRepository.save(product);
        log.info("Created product id={} sku={}", product.getId(), product.getSku());
        return toProductResponse(product);
    }

    @Transactional
    public ProductResponse updateProduct(UUID productId, ProductRequest request) {
        Product product = findProductOrThrow(productId);
        String sku = request.sku().trim().toUpperCase();
        String slug = request.slug().trim().toLowerCase();

        if (!product.getSku().equalsIgnoreCase(sku) && productRepository.existsBySkuIgnoreCase(sku)) {
            throw new BusinessException("Product SKU already exists", HttpStatus.CONFLICT);
        }
        if (!product.getSlug().equalsIgnoreCase(slug) && productRepository.existsBySlugIgnoreCase(slug)) {
            throw new BusinessException("Product slug already exists", HttpStatus.CONFLICT);
        }
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

        product.setSku(sku);
        product.setName(request.name().trim());
        product.setSlug(slug);
        product.setDescription(request.description());
        product.setBrand(request.brand() != null ? request.brand().trim() : null);
        product.setPrice(request.price());
        if (StringUtils.hasText(request.currency())) {
            product.setCurrency(request.currency().trim().toUpperCase());
        }
        product.setCategory(category);
        product.setImageUrl(request.imageUrl());

        productRepository.save(product);
        return toProductResponse(product);
    }

    @Transactional
    public ProductResponse setProductActive(UUID productId, boolean active) {
        Product product = findProductOrThrow(productId);
        product.setActive(active);
        productRepository.save(product);
        log.info("Updated product active status id={} active={}", productId, active);
        return toProductResponse(product);
    }

    @Transactional
    public void softDeleteProduct(UUID productId) {
        // Soft deletion preserves historical order references
        setProductActive(productId, false);
    }

    @Transactional
    public ProductImageResponse addProductImage(UUID productId, ProductImageRequest request) {
        Product product = findProductOrThrow(productId);
        ProductImage image = new ProductImage(
                UUID.randomUUID(),
                productId,
                request.imageUrl().trim(),
                request.altText(),
                request.displayOrder(),
                request.primary()
        );
        imageRepository.save(image);
        if (request.primary() || !StringUtils.hasText(product.getImageUrl())) {
            product.setImageUrl(image.getImageUrl());
            productRepository.save(product);
        }
        return toImageResponse(image);
    }

    @Transactional
    public void deleteProductImage(UUID productId, UUID imageId) {
        ProductImage image = imageRepository.findByIdAndProductId(imageId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product image not found"));
        imageRepository.delete(image);
    }

    private Product findProductOrThrow(UUID productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private CategoryResponse toCategoryResponse(Category c) {
        return new CategoryResponse(
                c.getId(), c.getName(), c.getSlug(), c.getDescription(),
                c.getParentId(), c.getCreatedAt(), c.getUpdatedAt()
        );
    }

    private ProductResponse toProductResponse(Product p) {
        List<ProductImageResponse> images = imageRepository
                .findAllByProductIdOrderByDisplayOrderAscCreatedAtAsc(p.getId())
                .stream()
                .map(this::toImageResponse)
                .toList();
        return new ProductResponse(
                p.getId(),
                p.getSku(),
                p.getName(),
                p.getSlug(),
                p.getDescription(),
                p.getBrand(),
                p.getPrice(),
                p.getCurrency(),
                p.getCategory().getId(),
                p.getCategory().getName(),
                p.getImageUrl(),
                p.isActive(),
                images,
                p.getCreatedAt(),
                p.getUpdatedAt()
        );
    }

    private ProductImageResponse toImageResponse(ProductImage i) {
        return new ProductImageResponse(
                i.getId(), i.getImageUrl(), i.getAltText(),
                i.getDisplayOrder(), i.isPrimary(), i.getCreatedAt()
        );
    }
}
