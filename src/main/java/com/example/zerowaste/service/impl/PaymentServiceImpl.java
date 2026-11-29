
package com.example.zerowaste.service.impl;

import com.example.zerowaste.dto.payment.PaymentDto;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.model.Order;
import com.example.zerowaste.model.Payment;
import com.example.zerowaste.model.PaymentStatus;
import com.example.zerowaste.repository.OrderRepository;
import com.example.zerowaste.repository.PaymentRepository;
import com.example.zerowaste.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final MockPaymentGateway paymentGateway;

    @Override
    @Transactional
    public PaymentDto pay(Long orderId, String buyerEmail) {
        Order order = findOrder(orderId, buyerEmail);

        Payment payment = paymentRepository.findByOrder_Id(orderId)
                .orElseGet(() -> {
                    Payment newPayment = new Payment();
                    newPayment.setOrder(order);
                    newPayment.setAmount(order.getTotalPrice());
                    return newPayment;
                });

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Payment already completed");
        }

        boolean approved = paymentGateway.processPayment(payment.getAmount());

        payment.setStatus(approved ? PaymentStatus.SUCCESS : PaymentStatus.FAILED);

        return toDto(paymentRepository.save(payment));
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentDto getByOrderId(Long orderId, String buyerEmail) {
        findOrder(orderId, buyerEmail);

        Payment payment = paymentRepository.findByOrder_Id(orderId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Payment not found for order: " + orderId));

        return toDto(payment);
    }

    private Order findOrder(Long orderId, String buyerEmail) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Order not found with id: " + orderId));

        if (buyerEmail == null
                || !order.getBuyer().getEmail().equalsIgnoreCase(buyerEmail)) {
            throw new AccessDeniedException(
                    "You cannot access another user's payment");
        }

        return order;
    }

    private PaymentDto toDto(Payment payment) {
        PaymentDto dto = new PaymentDto();
        dto.setId(payment.getId());
        dto.setOrderId(payment.getOrder().getId());
        dto.setAmount(payment.getAmount());
        dto.setStatus(payment.getStatus());
        dto.setCreatedAt(payment.getCreatedAt());
        return dto;
    }
}
