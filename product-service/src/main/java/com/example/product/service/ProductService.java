package com.example.product.service;

import com.example.product.dto.ProductDto;
import com.example.product.entity.Product;
import com.example.product.exception.InsufficientStockException;
import com.example.product.exception.ResourceNotFoundException;
import com.example.product.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@Transactional
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductDto> getAllProducts() {
        return productRepository.findAll().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductDto getProductById(Long id) {
        Product product = findProductById(id);
        return toDto(product);
    }

    public ProductDto deductStock(Long id, Integer quantity) {
        Product product = findProductById(id);

        if (product.getStockQuantity() < quantity) {
            throw new InsufficientStockException(
                    String.format("Product '%s' (ID: %d) only has %d items in stock, but %d requested",
                            product.getName(), id, product.getStockQuantity(), quantity));
        }

        product.setStockQuantity(product.getStockQuantity() - quantity);
        Product saved = productRepository.save(product);
        return toDto(saved);
    }

    public ProductDto restoreStock(Long id, Integer quantity) {
        Product product = findProductById(id);
        product.setStockQuantity(product.getStockQuantity() + quantity);
        Product saved = productRepository.save(product);
        return toDto(saved);
    }

    public ProductDto createProduct(ProductDto dto) {
        BigDecimal costPrice = dto.getCostPrice() != null
                ? dto.getCostPrice()
                : dto.getPrice().multiply(new BigDecimal("0.70")).setScale(2, RoundingMode.HALF_UP);

        Product product = Product.builder()
                .name(dto.getName())
                .description(dto.getDescription())
                .price(dto.getPrice())
                .costPrice(costPrice)
                .stockQuantity(dto.getStockQuantity())
                .category(dto.getCategory())
                .build();
        return toDto(productRepository.save(product));
    }

    public ProductDto updateProduct(Long id, ProductDto dto) {
        Product product = findProductById(id);
        if (dto.getName() != null && !dto.getName().isBlank()) {
            product.setName(dto.getName());
        }
        if (dto.getDescription() != null) {
            product.setDescription(dto.getDescription());
        }
        if (dto.getPrice() != null) {
            product.setPrice(dto.getPrice());
        }
        if (dto.getCostPrice() != null) {
            product.setCostPrice(dto.getCostPrice());
        }
        if (dto.getStockQuantity() != null) {
            product.setStockQuantity(dto.getStockQuantity());
        }
        if (dto.getCategory() != null) {
            product.setCategory(dto.getCategory());
        }
        return toDto(productRepository.save(product));
    }

    public void deleteProduct(Long id) {
        Product product = findProductById(id);
        productRepository.delete(product);
    }

    private Product findProductById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
    }

    public ProductDto toDto(Product product) {
        BigDecimal resolvedCost = product.getCostPrice() != null
                ? product.getCostPrice()
                : (product.getPrice() != null
                ? product.getPrice().multiply(new BigDecimal("0.70")).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);

        return ProductDto.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .price(product.getPrice())
                .costPrice(resolvedCost)
                .stockQuantity(product.getStockQuantity())
                .category(product.getCategory())
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }
}
