package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.zerowaste.event.OrderCreatedEvent;
import com.example.zerowaste.exception.EmptyShoppingCartException;
import com.example.zerowaste.exception.NotEnoughQuantityException;
import com.example.zerowaste.mapper.OrderMapper;
import com.example.zerowaste.mapper.impl.OrderMapperImpl;
import com.example.zerowaste.model.CartItem;
import com.example.zerowaste.model.Order;
import com.example.zerowaste.model.Product;
import com.example.zerowaste.model.ShoppingCart;
import com.example.zerowaste.model.User;
import com.example.zerowaste.repository.CartItemRepository;
import com.example.zerowaste.repository.OrderItemRepository;
import com.example.zerowaste.repository.OrderRepository;
import com.example.zerowaste.repository.ProductRepository;
import com.example.zerowaste.repository.ShoppingCartRepository;
import com.example.zerowaste.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/**
 * createOrders tests focused on TH2026GR2-86 (order emails) and TC-ORD-01 / TC-ORD-02.
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private UserRepository userRepository;
    @Spy
    private OrderMapper orderMapper = new OrderMapperImpl();
    @Mock
    private ShoppingCartRepository cartRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private OrderItemRepository orderItemRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private OrderServiceImpl orderService;

    private User buyer;
    private ShoppingCart cart;

    @BeforeEach
    void setUp() {
        buyer = user(1L, "buyer@test.pl", "Anna", "Nowak");
        cart = new ShoppingCart();
        cart.setId(50L);
        cart.setOwner(buyer);
    }

    @Test
    void publishesOneEventPerSellerOrder() {
        User sellerA = user(2L, "a@test.pl", "Jan", "Kowalski");
        User sellerB = user(3L, "b@test.pl", "Ewa", "Zielińska");
        Product chair = product(10L, "Krzesło", "10.00", 5, sellerA);
        Product lamp = product(11L, "Lampa", "0", 1, sellerB);
        addToCart(chair, 2);
        addToCart(lamp, 1);

        when(userRepository.findById(1L)).thenReturn(Optional.of(buyer));
        when(cartRepository.findByOwner_Id(1L)).thenReturn(Optional.of(cart));
        when(userRepository.findAllById(any())).thenReturn(List.of(sellerA, sellerB));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order order = inv.getArgument(0);
            order.setId(order.getSeller().getId() * 100);
            return order;
        });
        when(productRepository.findById(10L)).thenReturn(Optional.of(chair));
        when(productRepository.findById(11L)).thenReturn(Optional.of(lamp));

        orderService.createOrders(1L);

        ArgumentCaptor<OrderCreatedEvent> captor = ArgumentCaptor.forClass(OrderCreatedEvent.class);
        verify(eventPublisher, times(2)).publishEvent(captor.capture());
        Map<String, OrderCreatedEvent> bySeller = captor.getAllValues().stream()
                .collect(Collectors.toMap(OrderCreatedEvent::sellerEmail, Function.identity()));

        OrderCreatedEvent chairOrder = bySeller.get("a@test.pl");
        assertEquals(200L, chairOrder.orderId());
        assertEquals("buyer@test.pl", chairOrder.buyerEmail());
        assertEquals("Anna Nowak", chairOrder.buyerName());
        assertEquals("Jan Kowalski", chairOrder.sellerName());
        assertEquals(new BigDecimal("20.00"), chairOrder.totalPrice());
        assertEquals(List.of(new OrderCreatedEvent.Line("Krzesło", 2, new BigDecimal("20.00"))),
                chairOrder.items());

        OrderCreatedEvent lampOrder = bySeller.get("b@test.pl");
        assertEquals(300L, lampOrder.orderId());
        assertEquals(0, BigDecimal.ZERO.compareTo(lampOrder.totalPrice()));

        assertEquals(3, chair.getQuantity());
        assertEquals(0, lamp.getQuantity());
        assertEquals(0, cart.getCartItems().size());
    }

    @Test
    void noEventWhenCartIsEmpty() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(buyer));
        when(cartRepository.findByOwner_Id(1L)).thenReturn(Optional.of(cart));

        assertThrows(EmptyShoppingCartException.class, () -> orderService.createOrders(1L));

        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void noEventWhenStockTooLow() {
        User seller = user(2L, "a@test.pl", "Jan", "Kowalski");
        addToCart(product(10L, "Krzesło", "10.00", 1, seller), 2);
        when(userRepository.findById(1L)).thenReturn(Optional.of(buyer));
        when(cartRepository.findByOwner_Id(1L)).thenReturn(Optional.of(cart));

        assertThrows(NotEnoughQuantityException.class, () -> orderService.createOrders(1L));

        verify(orderRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    private void addToCart(Product product, int quantity) {
        CartItem item = new CartItem();
        item.setShoppingCart(cart);
        item.setProduct(product);
        item.setQuantity(quantity);
        item.setTotalPrice(product.getPrice().multiply(BigDecimal.valueOf(quantity)));
        cart.getCartItems().add(item);
    }

    private static User user(Long id, String email, String firstName, String lastName) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        return user;
    }

    private static Product product(Long id, String title, String price, int quantity, User seller) {
        Product product = new Product();
        product.setId(id);
        product.setTitle(title);
        product.setPrice(new BigDecimal(price));
        product.setQuantity(quantity);
        product.setSeller(seller);
        return product;
    }
}
