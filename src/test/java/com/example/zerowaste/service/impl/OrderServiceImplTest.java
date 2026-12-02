package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.zerowaste.dto.order.OrderDto;
import com.example.zerowaste.dto.order.OrderItemDto;
import com.example.zerowaste.event.OrderCreatedEvent;
import com.example.zerowaste.exception.EmptyShoppingCartException;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.exception.NotEnoughQuantityException;
import com.example.zerowaste.mapper.OrderMapper;
import com.example.zerowaste.model.CartItem;
import com.example.zerowaste.model.Order;
import com.example.zerowaste.model.OrderItem;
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
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * createOrders tests focused on TH2026GR2-86 (order emails) and TC-ORD-01 / TC-ORD-02.
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private OrderMapper orderMapper;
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
        when(orderMapper.toCreatedEvent(any(Order.class))).thenAnswer(inv -> {
            Order order = inv.getArgument(0);
            List<OrderCreatedEvent.Line> lines = order.getOrderItems().stream()
                    .map(item -> new OrderCreatedEvent.Line(
                            item.getProduct().getTitle(),
                            item.getQuantity(),
                            item.getTotalPrice()))
                    .toList();
            return new OrderCreatedEvent(
                    order.getId(),
                    order.getOrderDate(),
                    order.getBuyer().getEmail(),
                    order.getBuyer().getFirstName() + " " + order.getBuyer().getLastName(),
                    order.getSeller().getEmail(),
                    order.getSeller().getFirstName() + " " + order.getSeller().getLastName(),
                    order.getTotalPrice(),
                    lines
            );
        });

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

    @Test
    void shouldRejectGettingOrdersWhenBuyerDoesNotExist() {
        Long missingUserId = 999L;

        when(userRepository.findById(missingUserId))
                .thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> orderService.getOrdersByUserId(
                        missingUserId, Pageable.unpaged())
        );

        assertEquals(
                "User not found with id: 999",
                exception.getMessage()
        );

        verify(orderRepository, never())
                .findAllByBuyer(any(), any());
    }

    @Test
    void shouldReturnOrdersOfExistingBuyer() {
        User seller = user(2L, "seller@test.pl", "Jan", "Kowalski");

        Order order = new Order();
        order.setId(101L);
        order.setBuyer(buyer);
        order.setSeller(seller);
        order.setTotalPrice(new BigDecimal("20.00"));

        Pageable pageable = PageRequest.of(0, 10);

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(buyer));

        when(orderRepository.findAllByBuyer(buyer, pageable))
                .thenReturn(new PageImpl<>(List.of(order), pageable, 1));

        stubOrderToDto();

        List<OrderDto> orders = orderService
                .getOrdersByUserId(1L, pageable)
                .getContent();

        assertEquals(1, orders.size());
        assertEquals(101L, orders.get(0).getId());
        assertEquals(2L, orders.get(0).getSellerId());
        assertEquals(
                new BigDecimal("20.00"),
                orders.get(0).getTotalPrice()
        );

        verify(orderRepository).findAllByBuyer(buyer, pageable);
    }

    @Test
    void shouldReturnOrdersOfExistingSeller() {
        User seller = user(2L, "seller@test.pl", "Jan", "Kowalski");

        Order order = new Order();
        order.setId(201L);
        order.setBuyer(buyer);
        order.setSeller(seller);
        order.setTotalPrice(new BigDecimal("37.50"));

        Pageable pageable = PageRequest.of(0, 10);

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(seller));

        when(orderRepository.findAllBySeller(seller, pageable))
                .thenReturn(new PageImpl<>(List.of(order), pageable, 1));

        stubOrderToDto();

        Page<OrderDto> result = orderService.getSellerOrders(2L, pageable);

        assertEquals(1, result.getTotalElements());
        assertEquals(201L, result.getContent().get(0).getId());
        assertEquals(2L, result.getContent().get(0).getSellerId());
        assertEquals(
                new BigDecimal("37.50"),
                result.getContent().get(0).getTotalPrice()
        );

        verify(orderRepository).findAllBySeller(seller, pageable);
    }

    @Test
    void shouldReturnItemsOfExistingOrder() {
        Order order = new Order();
        order.setId(101L);

        OrderItem item = new OrderItem();
        item.setId(501L);
        item.setOrder(order);
        item.setQuantity(2);
        item.setTotalPrice(new BigDecimal("40.00"));

        Pageable pageable = PageRequest.of(0, 10);

        when(orderRepository.findById(101L))
                .thenReturn(Optional.of(order));

        when(orderItemRepository.findAllByOrder(order, pageable))
                .thenReturn(new PageImpl<>(List.of(item), pageable, 1));

        when(orderMapper.toOrderItemDto(any(OrderItem.class))).thenAnswer(inv -> {
            OrderItem source = inv.getArgument(0);
            OrderItemDto dto = new OrderItemDto();
            dto.setId(source.getId());
            dto.setQuantity((long) source.getQuantity());
            dto.setPriceTotal(source.getTotalPrice());
            if (source.getProduct() != null) {
                dto.setProductId(source.getProduct().getId());
                if (source.getProduct().getSeller() != null) {
                    dto.setSellerId(source.getProduct().getSeller().getId());
                }
            }
            return dto;
        });

        Page<OrderItemDto> result =
                orderService.getOrderItems(101L, pageable);

        assertEquals(1, result.getTotalElements());
        assertEquals(501L, result.getContent().get(0).getId());
        assertEquals(2L, result.getContent().get(0).getQuantity());

        verify(orderRepository).findById(101L);
        verify(orderItemRepository).findAllByOrder(order, pageable);
    }

    @Test
    void shouldRejectGettingItemsWhenOrderDoesNotExist() {
        Long missingOrderId = 999L;
        Pageable pageable = Pageable.unpaged();

        when(orderRepository.findById(missingOrderId))
                .thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> orderService.getOrderItems(
                        missingOrderId, pageable)
        );

        assertEquals(
                "Order not found with id: 999",
                exception.getMessage()
        );

        verify(orderRepository).findById(missingOrderId);
        verify(orderItemRepository, never())
                .findAllByOrder(any(), any());
    }

    @Test
    void shouldRejectCreatingOrdersWhenUserDoesNotExist() {
        Long missingUserId = 999L;

        when(userRepository.findById(missingUserId))
                .thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> orderService.createOrders(missingUserId)
        );

        assertEquals(
                "User not found with id: 999",
                exception.getMessage()
        );

        verify(cartRepository, never()).findByOwner_Id(any());
        verify(orderRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void shouldRejectCreatingOrdersWhenCartDoesNotExist() {
        Long buyerId = buyer.getId();

        when(userRepository.findById(buyerId))
                .thenReturn(Optional.of(buyer));

        when(cartRepository.findByOwner_Id(buyerId))
                .thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> orderService.createOrders(buyerId)
        );

        assertEquals(
                "Cart not found for user with id: " + buyerId,
                exception.getMessage()
        );

        verify(userRepository).findById(buyerId);
        verify(cartRepository).findByOwner_Id(buyerId);
        verify(orderRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void shouldRejectGettingSellerOrdersWhenSellerDoesNotExist() {
        Long missingSellerId = 999L;
        Pageable pageable = PageRequest.of(0, 10);

        when(userRepository.findById(missingSellerId))
                .thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> orderService.getSellerOrders(missingSellerId, pageable)
        );

        assertEquals(
                "User not found with id: 999",
                exception.getMessage()
        );

        verify(userRepository).findById(missingSellerId);
        verify(orderRepository, never())
                .findAllBySeller(any(), any());
    }

    private void stubOrderToDto() {
        lenient().when(orderMapper.toDto(any(Order.class))).thenAnswer(inv -> {
            Order order = inv.getArgument(0);
            OrderDto dto = new OrderDto();
            dto.setId(order.getId());
            dto.setSellerId(order.getSeller() != null ? order.getSeller().getId() : null);
            dto.setTotalPrice(order.getTotalPrice());
            dto.setOrderDate(order.getOrderDate());
            return dto;
        });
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
