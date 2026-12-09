package com.example.zerowaste.controller;

import com.example.zerowaste.dto.watchlist.WatchedProductDto;
import com.example.zerowaste.model.User;
import com.example.zerowaste.service.WatchlistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Watchlist Controller", description = "Endpoints for managing watched products")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/watchlist")
public class WatchlistController {

    private final WatchlistService watchlistService;

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get products watched by the currently logged-in user paginated.")
    public Page<WatchedProductDto> getWatchlist(@AuthenticationPrincipal User user, Pageable pageable) {
        return watchlistService.getWatchlist(user.getId(), pageable);
    }

    @PostMapping("/{productId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a product to the watchlist of the currently logged-in user.")
    public WatchedProductDto addProduct(@AuthenticationPrincipal User user, @PathVariable Long productId) {
        return watchlistService.addProduct(user.getId(), productId);
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a product from the watchlist of the currently logged-in user.")
    public void removeProduct(@AuthenticationPrincipal User user, @PathVariable Long productId) {
        watchlistService.removeProduct(user.getId(), productId);
    }
}
