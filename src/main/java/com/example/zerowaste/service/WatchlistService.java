package com.example.zerowaste.service;

import com.example.zerowaste.dto.watchlist.WatchedProductDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface WatchlistService {

    Page<WatchedProductDto> getWatchlist(Long userId, Pageable pageable);

    WatchedProductDto addProduct(Long userId, Long productId);

    void removeProduct(Long userId, Long productId);
}
