package com.example.zerowaste.controller;

import com.example.zerowaste.dto.review.ReviewDto;
import com.example.zerowaste.dto.review.ReviewRequestDto;
import com.example.zerowaste.dto.review.SellerRatingDto;
import com.example.zerowaste.model.User;
import com.example.zerowaste.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Review Controller", description = "Endpoints for reviewing sellers")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Review the seller of an order placed by the currently logged-in user (rating 1-5, once per order).")
    public ReviewDto addReview(@AuthenticationPrincipal User user, @Valid @RequestBody ReviewRequestDto request) {
        return reviewService.addReview(user.getId(), request);
    }

    @GetMapping("/seller/{sellerId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get all reviews of the seller paginated.")
    public Page<ReviewDto> getSellerReviews(@PathVariable Long sellerId, Pageable pageable) {
        return reviewService.getSellerReviews(sellerId, pageable);
    }

    @GetMapping("/seller/{sellerId}/rating")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get the average rating and number of reviews of the seller.")
    public SellerRatingDto getSellerRating(@PathVariable Long sellerId) {
        return reviewService.getSellerRating(sellerId);
    }
}
