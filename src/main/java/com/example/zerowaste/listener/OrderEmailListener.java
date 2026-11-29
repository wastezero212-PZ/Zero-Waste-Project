package com.example.zerowaste.listener;

import com.example.zerowaste.event.OrderCreatedEvent;
import com.example.zerowaste.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends order emails only after the order transaction commits, asynchronously,
 * so a slow or failing SMTP server never rolls back or delays the order.
 */
@Component
@RequiredArgsConstructor
public class OrderEmailListener {

    private final EmailService emailService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderCreated(OrderCreatedEvent event) {
        emailService.sendOrderConfirmationToBuyer(event);
        emailService.sendNewOrderNotificationToSeller(event);
    }
}
