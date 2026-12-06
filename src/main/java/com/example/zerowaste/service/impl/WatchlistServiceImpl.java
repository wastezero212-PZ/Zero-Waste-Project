package com.example.zerowaste.service.impl;

import com.example.zerowaste.dto.watchlist.WatchedProductDto;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.exception.WatchlistException;
import com.example.zerowaste.mapper.WatchlistMapper;
import com.example.zerowaste.model.Product;
import com.example.zerowaste.model.User;
import com.example.zerowaste.model.WatchedProduct;
import com.example.zerowaste.repository.ProductRepository;
import com.example.zerowaste.repository.UserRepository;
import com.example.zerowaste.repository.WatchedProductRepository;
import com.example.zerowaste.service.WatchlistService;
import jakarta.transaction.Transactional;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WatchlistServiceImpl implements WatchlistService {

    private final WatchedProductRepository watchedProductRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final WatchlistMapper watchlistMapper;

    @Override
    public Page<WatchedProductDto> getWatchlist(Long userId, Pageable pageable) {
        return watchedProductRepository.findAllByUser_Id(userId, pageable)
                .map(watchlistMapper::toDto);
    }

    @Override
    @Transactional
    public WatchedProductDto addProduct(Long userId, Long productId) {
        Product product = productRepository.findById(productId).orElseThrow(
                () -> new EntityNotFoundException("Product not found with id: " + productId)
        );

        if (Objects.equals(product.getSeller().getId(), userId)) {
            throw new WatchlistException("Cannot watch your own product.");
        }

        if (watchedProductRepository.existsByUser_IdAndProduct_Id(userId, productId)) {
            throw new WatchlistException("Product with id: " + productId + " is already on your watchlist.");
        }

        User user = userRepository.findById(userId).orElseThrow(
                () -> new EntityNotFoundException("User not found with id: " + userId)
        );

        WatchedProduct watchedProduct = new WatchedProduct();
        watchedProduct.setUser(user);
        watchedProduct.setProduct(product);

        return watchlistMapper.toDto(watchedProductRepository.save(watchedProduct));
    }

    @Override
    @Transactional
    public void removeProduct(Long userId, Long productId) {
        WatchedProduct watchedProduct = watchedProductRepository.findByUser_IdAndProduct_Id(userId, productId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Product with id: " + productId + " not found on your watchlist"));

        watchedProductRepository.delete(watchedProduct);
    }
}
