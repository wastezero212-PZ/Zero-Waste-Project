package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.zerowaste.dto.payment.PaymentDto;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.mapper.PaymentMapper;
import com.example.zerowaste.mapper.impl.PaymentMapperImpl;
import com.example.zerowaste.model.Order;
import com.example.zerowaste.model.Payment;
import com.example.zerowaste.model.Payment.PaymentStatus;
import com.example.zerowaste.model.User;
import com.example.zerowaste.repository.OrderRepository;
import com.example.zerowaste.repository.PaymentRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private MockPaymentGateway paymentGateway;

    @Spy
    private PaymentMapper paymentMapper = new PaymentMapperImpl();

    @InjectMocks
    private PaymentServiceImpl paymentService;

    private Order order;
    private BigDecimal amount;

    @BeforeEach
    void setUp() {
        User buyer = new User();
        buyer.setEmail("buyer@test.pl");

        amount = new BigDecimal("100.00");

        order = new Order();
        order.setId(1L);
        order.setBuyer(buyer);
        order.setTotalPrice(amount);
    }

    @Test
    void paySuccessful() {
        orderExists();

        when(paymentRepository.findByOrder_Id(1L))
                .thenReturn(Optional.empty());
        when(paymentGateway.processPayment(amount)).thenReturn(true);
        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PaymentDto result = paymentService.pay(1L, "buyer@test.pl");

        assertEquals(PaymentStatus.SUCCESS, result.getStatus());
        assertEquals(amount, result.getAmount());
        assertEquals(1L, result.getOrderId());

        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    void payFailed() {
        orderExists();

        when(paymentRepository.findByOrder_Id(1L))
                .thenReturn(Optional.empty());
        when(paymentGateway.processPayment(amount)).thenReturn(false);
        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PaymentDto result = paymentService.pay(1L, "buyer@test.pl");

        assertEquals(PaymentStatus.FAILED, result.getStatus());
        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    void retryFailedPayment() {
        orderExists();

        Payment payment = existingPayment(PaymentStatus.FAILED);

        when(paymentRepository.findByOrder_Id(1L))
                .thenReturn(Optional.of(payment));
        when(paymentGateway.processPayment(amount)).thenReturn(true);
        when(paymentRepository.save(payment)).thenReturn(payment);

        PaymentDto result = paymentService.pay(1L, "buyer@test.pl");

        assertEquals(PaymentStatus.SUCCESS, result.getStatus());
        assertEquals(5L, result.getId());

        verify(paymentRepository).save(payment);
    }

    @Test
    void cannotPayTwice() {
        orderExists();

        Payment payment = existingPayment(PaymentStatus.SUCCESS);

        when(paymentRepository.findByOrder_Id(1L))
                .thenReturn(Optional.of(payment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentService.pay(1L, "buyer@test.pl"));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        verifyNoInteractions(paymentGateway);
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void cannotPayMissingOrder() {
        when(orderRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> paymentService.pay(1L, "buyer@test.pl"));

        verifyNoInteractions(paymentRepository, paymentGateway);
    }

    @Test
    void cannotPayOtherUsersOrder() {
        orderExists();

        assertThrows(AccessDeniedException.class,
                () -> paymentService.pay(1L, "other@test.pl"));

        verifyNoInteractions(paymentRepository, paymentGateway);
    }

    @Test
    void getPaymentByOrderId() {
        orderExists();

        Payment payment = existingPayment(PaymentStatus.SUCCESS);

        when(paymentRepository.findByOrder_Id(1L))
                .thenReturn(Optional.of(payment));

        PaymentDto result = paymentService.getByOrderId(
                1L, "buyer@test.pl");

        assertEquals(5L, result.getId());
        assertEquals(1L, result.getOrderId());
        assertEquals(amount, result.getAmount());
        assertEquals(PaymentStatus.SUCCESS, result.getStatus());
    }

    @Test
    void getMissingPaymentThrows() {
        orderExists();

        when(paymentRepository.findByOrder_Id(1L))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> paymentService.getByOrderId(1L, "buyer@test.pl"));
    }

    @Test
    void cannotGetOtherUsersPayment() {
        orderExists();

        assertThrows(AccessDeniedException.class,
                () -> paymentService.getByOrderId(1L, "other@test.pl"));

        verifyNoInteractions(paymentRepository);
    }

    private void orderExists() {
        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(order));
    }

    private Payment existingPayment(PaymentStatus status) {
        Payment payment = new Payment();
        payment.setId(5L);
        payment.setOrder(order);
        payment.setAmount(amount);
        payment.setStatus(status);
        return payment;
    }
}
