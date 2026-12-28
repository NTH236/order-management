package com.example.product;

import com.example.product.client.AuthServiceClient;
import com.example.product.dto.ProductDto;
import com.example.product.dto.StockUpdateRequest;
import com.example.product.dto.TokenValidationResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ProductServiceApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthServiceClient authServiceClient;

    private static final String TEST_TOKEN = "valid-mock-jwt-token";

    @BeforeEach
    void setUp() {
        when(authServiceClient.validateToken(eq(TEST_TOKEN)))
                .thenReturn(TokenValidationResponse.builder()
                        .valid(true)
                        .username("admin")
                        .roles(List.of("ROLE_ADMIN"))
                        .message("Token is valid")
                        .build());
    }

    @Test
    void testUnauthorizedWithoutToken() throws Exception {
        mockMvc.perform(get("/products"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void testPublicHealthEndpoint() throws Exception {
        mockMvc.perform(get("/products/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"))
                .andExpect(jsonPath("$.data.port").value("8082"));
    }

    @Test
    void testGetAllProducts() throws Exception {
        mockMvc.perform(get("/products")
                        .header("Authorization", "Bearer " + TEST_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].name").value("Laptop Dell XPS 15"))
                .andExpect(jsonPath("$.data[0].costPrice").value(1100.00));
    }

    @Test
    void testGetProductById() throws Exception {
        mockMvc.perform(get("/products/1")
                        .header("Authorization", "Bearer " + TEST_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.name").value("Laptop Dell XPS 15"))
                .andExpect(jsonPath("$.data.price").value(1500.00))
                .andExpect(jsonPath("$.data.costPrice").value(1100.00))
                .andExpect(jsonPath("$.data.quantity").value(10))
                .andExpect(jsonPath("$.data.stockQuantity").value(10));
    }

    @Test
    void testDeductStockSuccessAndRestore() throws Exception {
        StockUpdateRequest deductReq = new StockUpdateRequest(2);

        mockMvc.perform(put("/products/2/deduct-stock")
                        .header("Authorization", "Bearer " + TEST_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(deductReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockQuantity").value(3))
                .andExpect(jsonPath("$.data.quantity").value(3));

        mockMvc.perform(put("/products/2/restore-stock")
                        .header("Authorization", "Bearer " + TEST_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(deductReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stockQuantity").value(5));
    }

    @Test
    void testDeductStockInsufficient() throws Exception {
        StockUpdateRequest deductReq = new StockUpdateRequest(1);

        mockMvc.perform(put("/products/5/deduct-stock")
                        .header("Authorization", "Bearer " + TEST_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(deductReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("only has 0 items in stock")));
    }

    @Test
    void testPartialUpdateQuantity() throws Exception {
        ProductDto partial = ProductDto.builder().stockQuantity(12).build();
        mockMvc.perform(put("/products/3")
                        .header("Authorization", "Bearer " + TEST_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(partial)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Mechanical Keyboard Keychron Q1"))
                .andExpect(jsonPath("$.data.quantity").value(12));

        // Restore back to 25
        ProductDto restore = ProductDto.builder().stockQuantity(25).build();
        mockMvc.perform(put("/products/3")
                        .header("Authorization", "Bearer " + TEST_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(restore)))
                .andExpect(status().isOk());
    }
}
