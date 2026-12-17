package com.ordersystem.stock.mapper;

import com.ordersystem.stock.dto.request.CreateProductRequest;
import com.ordersystem.stock.dto.response.ProductResponse;
import com.ordersystem.stock.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {
    public ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getQuantity()
        );
    }

    public Product toEntity(CreateProductRequest request) {
        return new Product(
                request.name(),
                request.description(),
                request.price(),
                request.quantity()
        );
    }
}
