package com.example.zerowaste.service.impl;

import com.example.zerowaste.dto.review.ReviewDto;
import com.example.zerowaste.dto.review.ReviewRequestDto;
import com.example.zerowaste.dto.review.SellerRatingDto;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.exception.ReviewException;
import com.example.zerowaste.mapper.ReviewMapper;
import com.example.zerowaste.model.Order;
import com.example.zerowaste.model.Review;
import com.example.zerowaste.repository.OrderRepository;
import com.example.zerowaste.repository.ReviewRepository;
import com.example.zerowaste.repository.UserRepository;
import com.example.zerowaste.service.ReviewService;
import jakarta.transaction.Transactional;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviewRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ReviewMapper reviewMapper;

    @Override
    @Transactional
    public ReviewDto addReview(Long userId, ReviewRequestDto request) {
        Order order = orderRepository.findById(request.getOrderId()).orElseThrow(
                () -> new EntityNotFoundException("Order not found with id: " + request.getOrderId())
        );

        if (!Objects.equals(order.getBuyer().getId(), userId)) {
            throw new ReviewException("You can only review sellers of your own orders.");
        }

        if (reviewRepository.existsByOrder_Id(order.getId())) {
            throw new ReviewException("Order with id: " + order.getId() + " has already been reviewed.");
        }

        Review review = reviewMapper.toEntity(request);
        review.setOrder(order);
        review.setAuthor(order.getBuyer());
        review.setSeller(order.getSeller());

        return reviewMapper.toDto(reviewRepository.save(review));
    }

    @Override
    public Page<ReviewDto> getSellerReviews(Long sellerId, Pageable pageable) {
        checkSellerExists(sellerId);
        return reviewRepository.findAllBySeller_Id(sellerId, pageable)
                .map(reviewMapper::toDto);
    }

    @Override
    public SellerRatingDto getSellerRating(Long sellerId) {
        checkSellerExists(sellerId);
        Double average = reviewRepository.findAverageRatingBySellerId(sellerId);

        SellerRatingDto rating = new SellerRatingDto();
        rating.setSellerId(sellerId);
        rating.setAverageRating(average == null ? 0.0 : Math.round(average * 100) / 100.0);
        rating.setReviewCount(reviewRepository.countBySeller_Id(sellerId));
        return rating;
    }

    private void checkSellerExists(Long sellerId) {
        if (!userRepository.existsById(sellerId)) {
            throw new EntityNotFoundException("User not found with id: " + sellerId);
        }
    }
}
