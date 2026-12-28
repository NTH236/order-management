package com.example.order.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductDto {
    private Long id;
    private String name;
    private String description;

    @JsonAlias({"unit_price", "unitPrice", "price"})
    private BigDecimal price;

    @JsonAlias({"cost_price", "costPrice", "cost"})
    private BigDecimal costPrice;

    @JsonAlias({"stockQuantity", "stock_quantity", "quantity", "stock"})
    private Integer stockQuantity;

    private String category;
}
