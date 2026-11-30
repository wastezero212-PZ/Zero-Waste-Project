package com.example.zerowaste.service.impl;

import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MockPaymentGateway {

    private final boolean approved;

    public MockPaymentGateway(
            @Value("${payment.mock.approved:true}") boolean approved) {
        this.approved = approved;
    }

    public boolean processPayment(BigDecimal amount) {
        return amount != null && amount.signum() >= 0 && approved;
    }
}
