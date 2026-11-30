package com.example.zerowaste.service;

import com.example.zerowaste.dto.payment.PaymentDto;

public interface PaymentService {

    PaymentDto pay(Long orderId, String buyerEmail);

    PaymentDto getByOrderId(Long orderId, String buyerEmail);
}
