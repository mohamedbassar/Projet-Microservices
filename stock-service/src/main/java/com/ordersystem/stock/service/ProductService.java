package com.ordersystem.stock.service;

import com.ordersystem.stock.dto.request.CreateProductRequest;
import com.ordersystem.stock.dto.request.UpdateProductRequest;
import com.ordersystem.stock.dto.response.ProductResponse;

import java.util.List;

public interface ProductService {
    ProductResponse createProduct(CreateProductRequest request);

    ProductResponse getProductById(Long id);

    List<ProductResponse> getAllProducts();

    ProductResponse updateProduct(Long id, UpdateProductRequest request);

    void deleteProduct(Long id);
}
