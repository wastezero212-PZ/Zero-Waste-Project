package com.example.zerowaste.service;

import com.example.zerowaste.event.OrderCreatedEvent;

public interface EmailService {

    void sendEmail(String to, String subject, String body);

    void sendOrderConfirmationToBuyer(OrderCreatedEvent event);

    void sendNewOrderNotificationToSeller(OrderCreatedEvent event);
}
