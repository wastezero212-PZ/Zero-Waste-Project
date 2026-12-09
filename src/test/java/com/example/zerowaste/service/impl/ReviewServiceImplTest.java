package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.zerowaste.dto.review.ReviewDto;
import com.example.zerowaste.dto.review.ReviewRequestDto;
import com.example.zerowaste.dto.review.SellerRatingDto;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.exception.ReviewException;
import com.example.zerowaste.mapper.ReviewMapper;
import com.example.zerowaste.mapper.impl.ReviewMapperImpl;
import com.example.zerowaste.model.Order;
import com.example.zerowaste.model.Review;
import com.example.zerowaste.model.User;
import com.example.zerowaste.repository.OrderRepository;
import com.example.zerowaste.repository.ReviewRepository;
import com.example.zerowaste.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

    private static final Long BUYER_ID = 1L;
    private static final Long SELLER_ID = 2L;
    private static final Long ORDER_ID = 100L;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Spy
    private ReviewMapper reviewMapper = new ReviewMapperImpl();

    @InjectMocks
    private ReviewServiceImpl reviewService;

    @Nested
    class AddReview {

        @Test
        void savesReviewForSellerOfOrder() {
            User buyer = user(BUYER_ID, "Jan", "Kowalski");
            User seller = user(SELLER_ID, "Anna", "Nowak");
            Order order = order(ORDER_ID, buyer, seller);
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));
            when(reviewRepository.existsByOrder_Id(ORDER_ID)).thenReturn(false);
            when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> inv.getArgument(0));

            final ReviewDto result = reviewService.addReview(BUYER_ID, request(ORDER_ID, 5, "Super"));

            ArgumentCaptor<Review> captor = ArgumentCaptor.forClass(Review.class);
            verify(reviewRepository).save(captor.capture());
            Review saved = captor.getValue();
            assertSame(order, saved.getOrder());
            assertSame(buyer, saved.getAuthor());
            assertSame(seller, saved.getSeller());
            assertEquals(5, saved.getRating());
            assertEquals("Super", saved.getComment());

            assertEquals(ORDER_ID, result.getOrderId());
            assertEquals(BUYER_ID, result.getAuthorId());
            assertEquals("Jan Kowalski", result.getAuthorName());
            assertEquals(SELLER_ID, result.getSellerId());
            assertEquals(5, result.getRating());
        }

        @Test
        void throwsWhenOrderDoesNotExist() {
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.empty());

            EntityNotFoundException ex = assertThrows(EntityNotFoundException.class,
                    () -> reviewService.addReview(BUYER_ID, request(ORDER_ID, 4, null)));

            assertEquals("Order not found with id: " + ORDER_ID, ex.getMessage());
            verify(reviewRepository, never()).save(any());
        }

        @Test
        void throwsWhenUserIsNotBuyerOfOrder() {
            Order order = order(ORDER_ID, user(3L, "Ewa", "Inna"), user(SELLER_ID, "Anna", "Nowak"));
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));

            assertThrows(ReviewException.class, () -> reviewService.addReview(BUYER_ID, request(ORDER_ID, 4, null)));

            verify(reviewRepository, never()).save(any());
        }

        @Test
        void throwsWhenOrderAlreadyReviewed() {
            Order order = order(ORDER_ID, user(BUYER_ID, "Jan", "Kowalski"), user(SELLER_ID, "Anna", "Nowak"));
            when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(order));
            when(reviewRepository.existsByOrder_Id(ORDER_ID)).thenReturn(true);

            assertThrows(ReviewException.class, () -> reviewService.addReview(BUYER_ID, request(ORDER_ID, 4, null)));

            verify(reviewRepository, never()).save(any());
        }
    }

    @Nested
    class GetSellerReviews {

        @Test
        void returnsMappedPageOfReviews() {
            Pageable pageable = PageRequest.of(0, 10);
            Review review = review(7L, order(ORDER_ID, user(BUYER_ID, "Jan", "Kowalski"), user(SELLER_ID, "Anna", "Nowak")), 4);
            when(userRepository.existsById(SELLER_ID)).thenReturn(true);
            when(reviewRepository.findAllBySeller_Id(SELLER_ID, pageable))
                    .thenReturn(new PageImpl<>(List.of(review), pageable, 1));

            Page<ReviewDto> result = reviewService.getSellerReviews(SELLER_ID, pageable);

            assertEquals(1, result.getTotalElements());
            assertEquals(7L, result.getContent().get(0).getId());
            assertEquals(4, result.getContent().get(0).getRating());
            assertEquals("Jan Kowalski", result.getContent().get(0).getAuthorName());
        }

        @Test
        void throwsWhenSellerDoesNotExist() {
            Pageable pageable = PageRequest.of(0, 10);
            when(userRepository.existsById(SELLER_ID)).thenReturn(false);

            assertThrows(EntityNotFoundException.class, () -> reviewService.getSellerReviews(SELLER_ID, pageable));

            verify(reviewRepository, never()).findAllBySeller_Id(any(), any());
        }
    }

    @Nested
    class GetSellerRating {

        @Test
        void returnsRoundedAverageAndCount() {
            when(userRepository.existsById(SELLER_ID)).thenReturn(true);
            when(reviewRepository.findAverageRatingBySellerId(SELLER_ID)).thenReturn(4.3333333);
            when(reviewRepository.countBySeller_Id(SELLER_ID)).thenReturn(3L);

            SellerRatingDto result = reviewService.getSellerRating(SELLER_ID);

            assertEquals(SELLER_ID, result.getSellerId());
            assertEquals(4.33, result.getAverageRating());
            assertEquals(3L, result.getReviewCount());
        }

        @Test
        void returnsZeroWhenSellerHasNoReviews() {
            when(userRepository.existsById(SELLER_ID)).thenReturn(true);
            when(reviewRepository.findAverageRatingBySellerId(SELLER_ID)).thenReturn(null);
            when(reviewRepository.countBySeller_Id(SELLER_ID)).thenReturn(0L);

            SellerRatingDto result = reviewService.getSellerRating(SELLER_ID);

            assertEquals(0.0, result.getAverageRating());
            assertEquals(0L, result.getReviewCount());
        }

        @Test
        void throwsWhenSellerDoesNotExist() {
            when(userRepository.existsById(SELLER_ID)).thenReturn(false);

            assertThrows(EntityNotFoundException.class, () -> reviewService.getSellerRating(SELLER_ID));
        }
    }

    private static User user(Long id, String firstName, String lastName) {
        User user = new User();
        user.setId(id);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        return user;
    }

    private static Order order(Long id, User buyer, User seller) {
        Order order = new Order();
        order.setId(id);
        order.setBuyer(buyer);
        order.setSeller(seller);
        return order;
    }

    private static Review review(Long id, Order order, int rating) {
        Review review = new Review();
        review.setId(id);
        review.setOrder(order);
        review.setAuthor(order.getBuyer());
        review.setSeller(order.getSeller());
        review.setRating(rating);
        return review;
    }

    private static ReviewRequestDto request(Long orderId, int rating, String comment) {
        ReviewRequestDto request = new ReviewRequestDto();
        request.setOrderId(orderId);
        request.setRating(rating);
        request.setComment(comment);
        return request;
    }
}
