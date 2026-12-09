package com.example.zerowaste.service;

import com.example.zerowaste.dto.review.ReviewDto;
import com.example.zerowaste.dto.review.ReviewRequestDto;
import com.example.zerowaste.dto.review.SellerRatingDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ReviewService {

    ReviewDto addReview(Long userId, ReviewRequestDto request);

    Page<ReviewDto> getSellerReviews(Long sellerId, Pageable pageable);

    SellerRatingDto getSellerRating(Long sellerId);
}
