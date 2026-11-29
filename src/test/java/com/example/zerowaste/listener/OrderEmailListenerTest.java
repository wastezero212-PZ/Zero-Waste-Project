package com.example.zerowaste.listener;

import static org.mockito.Mockito.verify;

import com.example.zerowaste.event.OrderCreatedEvent;
import com.example.zerowaste.service.EmailService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderEmailListenerTest {

    @Mock
    private EmailService emailService;

    @InjectMocks
    private OrderEmailListener listener;

    @Test
    void sendsEmailToBuyerAndSeller() {
        OrderCreatedEvent event = new OrderCreatedEvent(1L, LocalDateTime.now(),
                "b@test.pl", "B B", "s@test.pl", "S S", BigDecimal.ONE, List.of());

        listener.onOrderCreated(event);

        verify(emailService).sendOrderConfirmationToBuyer(event);
        verify(emailService).sendNewOrderNotificationToSeller(event);
    }
}
