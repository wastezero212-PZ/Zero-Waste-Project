
package com.example.zerowaste.controller;

import com.example.zerowaste.dto.payment.PaymentDto;
import com.example.zerowaste.model.User;
import com.example.zerowaste.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Payment Controller", description = "Endpoints for payments")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/{orderId}/pay")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Pay for an order")
    public PaymentDto pay(
            @PathVariable Long orderId,
            @AuthenticationPrincipal User user) {
        return paymentService.pay(orderId, user.getEmail());
    }

    @GetMapping("/{orderId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get payment status for an order")
    public PaymentDto getPayment(
            @PathVariable Long orderId,
            @AuthenticationPrincipal User user) {
        return paymentService.getByOrderId(orderId, user.getEmail());
    }
}
