package com.example.zerowaste.service;

import com.example.zerowaste.dto.product.ProductDto;
import com.example.zerowaste.dto.product.ProductMapPinDto;
import com.example.zerowaste.dto.product.ProductRequestDto;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ProductService {

    ProductDto save(ProductRequestDto requestDto, String sellerEmail);

    Page<ProductDto> findAll(Pageable pageable);

    Page<ProductDto> findByCategoryId(Long categoryId, Pageable pageable);

    Page<ProductDto> findBySellerId(Long sellerId, Pageable pageable);

    ProductDto getById(Long id);

    ProductDto updateById(Long id, ProductRequestDto requestDto, String sellerEmail);

    void deleteById(Long id, String sellerEmail);

    List<ProductMapPinDto> findInMapBounds(
            Double minLat, Double maxLat, Double minLon, Double maxLon);

    List<ProductMapPinDto> findNearby(Double lat, Double lon, Double radiusMeters);
}
