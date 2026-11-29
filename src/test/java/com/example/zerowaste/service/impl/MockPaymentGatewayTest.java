package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MockPaymentGatewayTest {

    @Test
    void acceptsPaymentWhenApproved() {
        MockPaymentGateway gateway = new MockPaymentGateway(true);

        assertTrue(gateway.processPayment(new BigDecimal("100.00")));
    }

    @Test
    void rejectsPaymentWhenNotApproved() {
        MockPaymentGateway gateway = new MockPaymentGateway(false);

        assertFalse(gateway.processPayment(new BigDecimal("100.00")));
    }

    @Test
    void rejectsNegativeAmount() {
        MockPaymentGateway gateway = new MockPaymentGateway(true);

        assertFalse(gateway.processPayment(new BigDecimal("-10.00")));
    }

    @Test
    void rejectsNullAmount() {
        MockPaymentGateway gateway = new MockPaymentGateway(true);

        assertFalse(gateway.processPayment(null));
    }
}
