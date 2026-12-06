package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.zerowaste.dto.watchlist.WatchedProductDto;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.exception.WatchlistException;
import com.example.zerowaste.mapper.WatchlistMapper;
import com.example.zerowaste.mapper.impl.WatchlistMapperImpl;
import com.example.zerowaste.model.Product;
import com.example.zerowaste.model.User;
import com.example.zerowaste.model.WatchedProduct;
import com.example.zerowaste.repository.ProductRepository;
import com.example.zerowaste.repository.UserRepository;
import com.example.zerowaste.repository.WatchedProductRepository;
import java.math.BigDecimal;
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
class WatchlistServiceImplTest {

    private static final Long BUYER_ID = 1L;
    private static final Long SELLER_ID = 2L;
    private static final Long PRODUCT_ID = 10L;

    @Mock
    private WatchedProductRepository watchedProductRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Spy
    private WatchlistMapper watchlistMapper = new WatchlistMapperImpl();

    @InjectMocks
    private WatchlistServiceImpl watchlistService;

    @Nested
    class GetWatchlist {

        @Test
        void returnsMappedPageOfWatchedProducts() {
            Pageable pageable = PageRequest.of(0, 10);
            WatchedProduct watched = watched(5L, user(BUYER_ID), product(PRODUCT_ID, user(SELLER_ID)));
            when(watchedProductRepository.findAllByUser_Id(BUYER_ID, pageable))
                    .thenReturn(new PageImpl<>(List.of(watched), pageable, 1));

            Page<WatchedProductDto> result = watchlistService.getWatchlist(BUYER_ID, pageable);

            assertEquals(1, result.getTotalElements());
            WatchedProductDto dto = result.getContent().get(0);
            assertEquals(5L, dto.getId());
            assertEquals(PRODUCT_ID, dto.getProductId());
            assertEquals("Lamp", dto.getProductTitle());
            assertEquals(new BigDecimal("49.99"), dto.getProductPrice());
            assertEquals(3, dto.getProductQuantity());
            assertEquals(SELLER_ID, dto.getSellerId());
        }

        @Test
        void returnsEmptyPageWhenNothingWatched() {
            Pageable pageable = PageRequest.of(0, 10);
            when(watchedProductRepository.findAllByUser_Id(BUYER_ID, pageable)).thenReturn(Page.empty(pageable));

            assertEquals(0, watchlistService.getWatchlist(BUYER_ID, pageable).getTotalElements());
        }
    }

    @Nested
    class AddProduct {

        @Test
        void savesWatchedProductForUser() {
            User buyer = user(BUYER_ID);
            Product product = product(PRODUCT_ID, user(SELLER_ID));
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
            when(watchedProductRepository.existsByUser_IdAndProduct_Id(BUYER_ID, PRODUCT_ID)).thenReturn(false);
            when(userRepository.findById(BUYER_ID)).thenReturn(Optional.of(buyer));
            when(watchedProductRepository.save(any(WatchedProduct.class))).thenAnswer(inv -> inv.getArgument(0));

            final WatchedProductDto result = watchlistService.addProduct(BUYER_ID, PRODUCT_ID);

            ArgumentCaptor<WatchedProduct> captor = ArgumentCaptor.forClass(WatchedProduct.class);
            verify(watchedProductRepository).save(captor.capture());
            assertSame(buyer, captor.getValue().getUser());
            assertSame(product, captor.getValue().getProduct());
            assertEquals(PRODUCT_ID, result.getProductId());
            assertEquals(SELLER_ID, result.getSellerId());
        }

        @Test
        void throwsWhenProductDoesNotExist() {
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.empty());

            EntityNotFoundException ex = assertThrows(EntityNotFoundException.class,
                    () -> watchlistService.addProduct(BUYER_ID, PRODUCT_ID));

            assertEquals("Product not found with id: " + PRODUCT_ID, ex.getMessage());
            verify(watchedProductRepository, never()).save(any());
        }

        @Test
        void throwsWhenWatchingOwnProduct() {
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product(PRODUCT_ID, user(BUYER_ID))));

            assertThrows(WatchlistException.class, () -> watchlistService.addProduct(BUYER_ID, PRODUCT_ID));

            verify(watchedProductRepository, never()).save(any());
        }

        @Test
        void throwsWhenProductAlreadyWatched() {
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product(PRODUCT_ID, user(SELLER_ID))));
            when(watchedProductRepository.existsByUser_IdAndProduct_Id(BUYER_ID, PRODUCT_ID)).thenReturn(true);

            assertThrows(WatchlistException.class, () -> watchlistService.addProduct(BUYER_ID, PRODUCT_ID));

            verify(watchedProductRepository, never()).save(any());
        }

        @Test
        void throwsWhenUserDoesNotExist() {
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product(PRODUCT_ID, user(SELLER_ID))));
            when(watchedProductRepository.existsByUser_IdAndProduct_Id(BUYER_ID, PRODUCT_ID)).thenReturn(false);
            when(userRepository.findById(BUYER_ID)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class, () -> watchlistService.addProduct(BUYER_ID, PRODUCT_ID));

            verify(watchedProductRepository, never()).save(any());
        }
    }

    @Nested
    class RemoveProduct {

        @Test
        void deletesWatchedProduct() {
            WatchedProduct watched = watched(5L, user(BUYER_ID), product(PRODUCT_ID, user(SELLER_ID)));
            when(watchedProductRepository.findByUser_IdAndProduct_Id(BUYER_ID, PRODUCT_ID)).thenReturn(Optional.of(watched));

            watchlistService.removeProduct(BUYER_ID, PRODUCT_ID);

            verify(watchedProductRepository).delete(watched);
        }

        @Test
        void throwsWhenProductNotOnWatchlist() {
            when(watchedProductRepository.findByUser_IdAndProduct_Id(BUYER_ID, PRODUCT_ID)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class, () -> watchlistService.removeProduct(BUYER_ID, PRODUCT_ID));

            verify(watchedProductRepository, never()).delete(any());
        }
    }

    private static User user(Long id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    private static Product product(Long id, User seller) {
        Product product = new Product();
        product.setId(id);
        product.setTitle("Lamp");
        product.setPrice(new BigDecimal("49.99"));
        product.setQuantity(3);
        product.setSeller(seller);
        return product;
    }

    private static WatchedProduct watched(Long id, User user, Product product) {
        WatchedProduct watched = new WatchedProduct();
        watched.setId(id);
        watched.setUser(user);
        watched.setProduct(product);
        return watched;
    }
}
