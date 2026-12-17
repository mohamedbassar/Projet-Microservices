package com.ordersystem.stock.service.impl;

import com.ordersystem.stock.dto.request.CreateProductRequest;
import com.ordersystem.stock.dto.request.UpdateProductRequest;
import com.ordersystem.stock.dto.response.ProductResponse;
import com.ordersystem.stock.entity.Product;
import com.ordersystem.stock.entity.ReservationStatus;
import com.ordersystem.stock.exception.ProductInUseException;
import com.ordersystem.stock.exception.ProductNotFoundException;
import com.ordersystem.stock.mapper.ProductMapper;
import com.ordersystem.stock.repository.ProductRepository;
import com.ordersystem.stock.repository.StockReservationRepository;
import com.ordersystem.stock.service.ProductService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;
    private final StockReservationRepository reservationRepository;
    private final ProductMapper productMapper;

    public ProductServiceImpl(
            ProductRepository productRepository,
            StockReservationRepository reservationRepository,
            ProductMapper productMapper
    ) {
        this.productRepository = productRepository;
        this.reservationRepository = reservationRepository;
        this.productMapper = productMapper;
    }

    @Override
    @Transactional
    public ProductResponse createProduct(CreateProductRequest request) {
        Product product = productMapper.toEntity(request);
        return productMapper.toResponse(productRepository.save(product));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {
        return productMapper.toResponse(findProduct(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll().stream()
                .map(productMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(Long id, UpdateProductRequest request) {
        Product product = findProduct(id);
        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setQuantity(request.quantity());
        return productMapper.toResponse(product);
    }

    @Override
    @Transactional
    public void deleteProduct(Long id) {
        Product product = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with id: " + id));
        if (reservationRepository.existsByProductIdAndStatus(id, ReservationStatus.RESERVED)) {
            throw new ProductInUseException("Product is part of an active stock reservation");
        }
        productRepository.delete(product);
    }

    private Product findProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with id: " + id));
    }
}
