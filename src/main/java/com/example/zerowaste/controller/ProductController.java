package com.example.zerowaste.controller;

import com.example.zerowaste.dto.product.ProductDto;
import com.example.zerowaste.dto.product.ProductMapPinDto;
import com.example.zerowaste.dto.product.ProductRequestDto;
import com.example.zerowaste.model.User;
import com.example.zerowaste.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Product Controller", description = "Endpoints for managing products")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    @PostMapping
    @PreAuthorize("hasRole('USER')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create new product")
    public ProductDto createProduct(
            @Valid @RequestBody ProductRequestDto requestDto,
            @AuthenticationPrincipal User user) {
        return productService.save(requestDto, user.getEmail());
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get all products paginated")
    public Page<ProductDto> getAllProducts(Pageable pageable) {
        return productService.findAll(pageable);
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get product by id")
    public ProductDto getProductById(@PathVariable Long id) {
        return productService.getById(id);
    }

    @GetMapping("/category/{id}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get products by category paginated")
    public Page<ProductDto> getProductsByCategory(
            @PathVariable Long id, Pageable pageable) {
        return productService.findByCategoryId(id, pageable);
    }

    @GetMapping("/user/{id}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get products by seller paginated")
    public Page<ProductDto> getProductsBySeller(
            @PathVariable Long id, Pageable pageable) {
        return productService.findBySellerId(id, pageable);
    }

    @GetMapping("/user")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get products sold by authenticated user paginated")
    public Page<ProductDto> getProductsSoldByMe(
            @AuthenticationPrincipal User user, Pageable pageable) {
        return productService.findBySellerId(user.getId(), pageable);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('USER')")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Update product by id")
    public ProductDto updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductRequestDto requestDto,
            @AuthenticationPrincipal User user) {
        return productService.updateById(id, requestDto, user.getEmail());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('USER')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete product by id")
    public void deleteProduct(
            @PathVariable Long id,
            @AuthenticationPrincipal User user) {
        productService.deleteById(id, user.getEmail());
    }

    @GetMapping("/map")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get product pins inside map bounds")
    public List<ProductMapPinDto> getProductsInMapBounds(
            @RequestParam Double minLat,
            @RequestParam Double maxLat,
            @RequestParam Double minLon,
            @RequestParam Double maxLon) {
        return productService.findInMapBounds(minLat, maxLat, minLon, maxLon);
    }

    @GetMapping("/nearby")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get products near user location")
    public List<ProductMapPinDto> getNearbyProducts(
            @RequestParam Double lat,
            @RequestParam Double lon,
            @RequestParam(defaultValue = "3000") Double radiusMeters) {
        return productService.findNearby(lat, lon, radiusMeters);
    }
}
