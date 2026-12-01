package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.zerowaste.dto.shoppingcart.CartItemRequestDto;
import com.example.zerowaste.dto.shoppingcart.ShoppingCartResponseDto;
import com.example.zerowaste.exception.BuyYourOwnItemException;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.exception.NotEnoughQuantityException;
import com.example.zerowaste.mapper.CartMapper;
import com.example.zerowaste.model.CartItem;
import com.example.zerowaste.model.Product;
import com.example.zerowaste.model.ShoppingCart;
import com.example.zerowaste.model.User;
import com.example.zerowaste.repository.CartItemRepository;
import com.example.zerowaste.repository.ProductRepository;
import com.example.zerowaste.repository.ShoppingCartRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link ShoppingCartServiceImpl} (FR-06 Koszyk, SPEC-04, DL-04).
 */
@ExtendWith(MockitoExtension.class)
class ShoppingCartServiceImplTest {

    private static final Long BUYER_ID = 1L;
    private static final Long SELLER_ID = 2L;
    private static final Long OTHER_USER_ID = 3L;
    private static final Long PRODUCT_ID = 10L;
    private static final Long OTHER_PRODUCT_ID = 11L;
    private static final Long ITEM_ID = 100L;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ShoppingCartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private CartMapper cartMapper;

    @InjectMocks
    private ShoppingCartServiceImpl shoppingCartService;

    private User seller;
    private ShoppingCart buyerCart;
    private Product product;

    @BeforeEach
    void setUp() {
        seller = user(SELLER_ID);
        buyerCart = cart(50L, user(BUYER_ID));
        product = product(PRODUCT_ID, "12.50", 5, seller);
    }

    @Nested
    class GetCartByOwnerId {

        @Test
        void returnsMappedCartOfOwner() {
            ShoppingCartResponseDto dto = new ShoppingCartResponseDto();
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartMapper.toDto(buyerCart)).thenReturn(dto);

            ShoppingCartResponseDto result = shoppingCartService.getCartByOwnerId(BUYER_ID);

            assertSame(dto, result);
        }

        @Test
        void throwsWhenCartDoesNotExist() {
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.empty());

            EntityNotFoundException ex = assertThrows(EntityNotFoundException.class,
                    () -> shoppingCartService.getCartByOwnerId(BUYER_ID));

            assertTrue(ex.getMessage().contains(String.valueOf(BUYER_ID)));
        }
    }

    @Nested
    class AddItem {

        @Test
        void addsItemWithCalculatedTotalPrice() {
            ShoppingCartResponseDto dto = new ShoppingCartResponseDto();
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartMapper.toDto(buyerCart)).thenReturn(dto);

            ShoppingCartResponseDto result = shoppingCartService.addItem(BUYER_ID, request(PRODUCT_ID, 2));

            ArgumentCaptor<CartItem> captor = ArgumentCaptor.forClass(CartItem.class);
            verify(cartItemRepository).save(captor.capture());
            CartItem saved = captor.getValue();

            assertSame(dto, result);
            assertSame(product, saved.getProduct());
            assertSame(buyerCart, saved.getShoppingCart());
            assertEquals(2, saved.getQuantity());
            assertEquals(new BigDecimal("25.00"), saved.getTotalPrice());
            assertTrue(buyerCart.getCartItems().contains(saved));
        }

        @Test
        void allowsQuantityEqualToStock() {
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));

            shoppingCartService.addItem(BUYER_ID, request(PRODUCT_ID, 5));

            verify(cartItemRepository).save(any(CartItem.class));
            assertEquals(1, buyerCart.getCartItems().size());
        }

        @Test
        void allowsFreeProduct() {
            Product freeProduct = product(PRODUCT_ID, "0", 1, seller);
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(freeProduct));
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));

            shoppingCartService.addItem(BUYER_ID, request(PRODUCT_ID, 1));

            CartItem saved = buyerCart.getCartItems().iterator().next();
            assertEquals(0, BigDecimal.ZERO.compareTo(saved.getTotalPrice()));
        }

        @Test
        void throwsWhenProductNotFound() {
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class,
                    () -> shoppingCartService.addItem(BUYER_ID, request(PRODUCT_ID, 1)));

            verify(cartRepository, never()).findByOwner_Id(any());
            verify(cartItemRepository, never()).save(any());
        }

        @Test
        void throwsWhenQuantityExceedsStock() {
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

            assertThrows(NotEnoughQuantityException.class,
                    () -> shoppingCartService.addItem(BUYER_ID, request(PRODUCT_ID, 6)));

            verify(cartItemRepository, never()).save(any());
            assertTrue(buyerCart.getCartItems().isEmpty());
        }

        @Test
        void throwsWhenUserAddsOwnProduct() {
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

            assertThrows(BuyYourOwnItemException.class,
                    () -> shoppingCartService.addItem(SELLER_ID, request(PRODUCT_ID, 1)));

            verify(cartItemRepository, never()).save(any());
        }

        @Test
        void throwsWhenCartNotFound() {
            when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class,
                    () -> shoppingCartService.addItem(BUYER_ID, request(PRODUCT_ID, 1)));

            verify(cartItemRepository, never()).save(any());
        }
    }

    @Nested
    class UpdateItem {

        private CartItem item;

        @BeforeEach
        void setUpItem() {
            item = cartItem(ITEM_ID, buyerCart, product, 1);
        }

        @Test
        void updatesQuantityAndRecalculatesTotalPrice() {
            ShoppingCartResponseDto dto = new ShoppingCartResponseDto();
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartItemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item));
            when(cartMapper.toDto(buyerCart)).thenReturn(dto);

            ShoppingCartResponseDto result =
                    shoppingCartService.updateItem(BUYER_ID, ITEM_ID, request(PRODUCT_ID, 3));

            assertSame(dto, result);
            assertEquals(3, item.getQuantity());
            assertEquals(new BigDecimal("37.50"), item.getTotalPrice());
            assertSame(product, item.getProduct());
            verify(cartItemRepository).save(item);
            verify(productRepository, never()).findById(any());
        }

        @Test
        void keepsProductWhenRequestHasNoProductId() {
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartItemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item));

            shoppingCartService.updateItem(BUYER_ID, ITEM_ID, request(null, 2));

            assertSame(product, item.getProduct());
            assertEquals(new BigDecimal("25.00"), item.getTotalPrice());
            verify(productRepository, never()).findById(any());
        }

        @Test
        void swapsProductWhenDifferentProductIdGiven() {
            Product otherProduct = product(OTHER_PRODUCT_ID, "4.00", 10, seller);
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartItemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item));
            when(productRepository.findById(OTHER_PRODUCT_ID)).thenReturn(Optional.of(otherProduct));

            shoppingCartService.updateItem(BUYER_ID, ITEM_ID, request(OTHER_PRODUCT_ID, 2));

            assertSame(otherProduct, item.getProduct());
            assertEquals(2, item.getQuantity());
            assertEquals(new BigDecimal("8.00"), item.getTotalPrice());
            verify(cartItemRepository).save(item);
        }

        @Test
        void throwsWhenNewProductNotFound() {
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartItemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item));
            when(productRepository.findById(OTHER_PRODUCT_ID)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class,
                    () -> shoppingCartService.updateItem(BUYER_ID, ITEM_ID, request(OTHER_PRODUCT_ID, 1)));

            assertSame(product, item.getProduct());
            verify(cartItemRepository, never()).save(any());
        }

        @Test
        void throwsWhenQuantityExceedsStock() {
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartItemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item));

            assertThrows(NotEnoughQuantityException.class,
                    () -> shoppingCartService.updateItem(BUYER_ID, ITEM_ID, request(PRODUCT_ID, 6)));

            assertEquals(1, item.getQuantity());
            verify(cartItemRepository, never()).save(any());
        }

        @Test
        void throwsWhenItemBelongsToAnotherUsersCart() {
            ShoppingCart otherCart = cart(51L, user(OTHER_USER_ID));
            CartItem foreignItem = cartItem(ITEM_ID, otherCart, product, 1);
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartItemRepository.findById(ITEM_ID)).thenReturn(Optional.of(foreignItem));

            assertThrows(IllegalArgumentException.class,
                    () -> shoppingCartService.updateItem(BUYER_ID, ITEM_ID, request(PRODUCT_ID, 2)));

            assertEquals(1, foreignItem.getQuantity());
            verify(cartItemRepository, never()).save(any());
        }

        @Test
        void throwsWhenCartNotFound() {
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class,
                    () -> shoppingCartService.updateItem(BUYER_ID, ITEM_ID, request(PRODUCT_ID, 2)));

            verify(cartItemRepository, never()).findById(any());
        }

        @Test
        void throwsWhenItemNotFound() {
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartItemRepository.findById(ITEM_ID)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class,
                    () -> shoppingCartService.updateItem(BUYER_ID, ITEM_ID, request(PRODUCT_ID, 2)));

            verify(cartItemRepository, never()).save(any());
        }
    }

    @Nested
    class RemoveItem {

        @Test
        void removesItemFromCartAndRepository() {
            CartItem item = cartItem(ITEM_ID, buyerCart, product, 1);
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartItemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item));

            shoppingCartService.removeItem(BUYER_ID, ITEM_ID);

            assertFalse(buyerCart.getCartItems().contains(item));
            verify(cartItemRepository).delete(item);
        }

        @Test
        void throwsWhenItemBelongsToAnotherUsersCart() {
            ShoppingCart otherCart = cart(51L, user(OTHER_USER_ID));
            CartItem foreignItem = cartItem(ITEM_ID, otherCart, product, 1);
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartItemRepository.findById(ITEM_ID)).thenReturn(Optional.of(foreignItem));

            assertThrows(IllegalArgumentException.class,
                    () -> shoppingCartService.removeItem(BUYER_ID, ITEM_ID));

            assertTrue(otherCart.getCartItems().contains(foreignItem));
            verify(cartItemRepository, never()).delete(any());
        }

        @Test
        void throwsWhenCartNotFound() {
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class,
                    () -> shoppingCartService.removeItem(BUYER_ID, ITEM_ID));

            verify(cartItemRepository, never()).delete(any());
        }

        @Test
        void throwsWhenItemNotFound() {
            when(cartRepository.findByOwner_Id(BUYER_ID)).thenReturn(Optional.of(buyerCart));
            when(cartItemRepository.findById(ITEM_ID)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class,
                    () -> shoppingCartService.removeItem(BUYER_ID, ITEM_ID));

            verify(cartItemRepository, never()).delete(any());
        }
    }

    private static User user(Long id) {
        User user = new User();
        user.setId(id);
        user.setEmail("user" + id + "@test.pl");
        return user;
    }

    private static ShoppingCart cart(Long id, User owner) {
        ShoppingCart cart = new ShoppingCart();
        cart.setId(id);
        cart.setOwner(owner);
        cart.setTotalPrice(BigDecimal.ZERO);
        return cart;
    }

    private static Product product(Long id, String price, int quantity, User seller) {
        Product product = new Product();
        product.setId(id);
        product.setTitle("Product " + id);
        product.setPrice(new BigDecimal(price));
        product.setQuantity(quantity);
        product.setSeller(seller);
        return product;
    }

    private static CartItem cartItem(Long id, ShoppingCart cart, Product product, int quantity) {
        CartItem item = new CartItem();
        item.setId(id);
        item.setShoppingCart(cart);
        item.setProduct(product);
        item.setQuantity(quantity);
        item.setTotalPrice(product.getPrice().multiply(BigDecimal.valueOf(quantity)));
        cart.getCartItems().add(item);
        return item;
    }

    private static CartItemRequestDto request(Long productId, int quantity) {
        CartItemRequestDto request = new CartItemRequestDto();
        request.setProductId(productId);
        request.setQuantity(quantity);
        return request;
    }
}
