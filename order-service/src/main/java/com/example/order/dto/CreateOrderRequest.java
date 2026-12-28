package com.example.order.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CreateOrderRequest {
    @NotBlank(message = "Customer name is required")
    @JsonAlias({"customer_name", "customerName"})
    private String customerName;

    @NotBlank(message = "Customer email is required")
    @Email(message = "Customer email must be valid")
    @JsonAlias({"customer_email", "customerEmail"})
    private String customerEmail;

    @Valid
    @Builder.Default
    @JsonAlias({"order_items", "items", "orderItems"})
    private List<CreateOrderItemRequest> items = new ArrayList<>();
}
