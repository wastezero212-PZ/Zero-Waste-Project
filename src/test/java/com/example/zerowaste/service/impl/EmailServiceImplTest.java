package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.zerowaste.event.OrderCreatedEvent;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

class EmailServiceImplTest {

    private static final String FROM = "no-reply@zerowaste.test";

    private JavaMailSender mailSender;
    private EmailServiceImpl emailService;

    @BeforeEach
    void setUp() {
        mailSender = mock(JavaMailSender.class);
        emailService = emailService(true);
    }

    private EmailServiceImpl emailService(boolean enabled) {
        EmailServiceImpl service = new EmailServiceImpl(mailSender);
        ReflectionTestUtils.setField(service, "enabled", enabled);
        ReflectionTestUtils.setField(service, "from", FROM);
        return service;
    }

    @Test
    void sendEmailBuildsMessage() {
        emailService.sendEmail("a@test.pl", "Subject", "Body");

        SimpleMailMessage message = captureMessage();
        assertEquals(FROM, message.getFrom());
        assertArrayEquals(new String[]{"a@test.pl"}, message.getTo());
        assertEquals("Subject", message.getSubject());
        assertEquals("Body", message.getText());
    }

    @Test
    void sendEmailDoesNothingWhenDisabled() {
        EmailServiceImpl disabled = emailService(false);

        disabled.sendEmail("a@test.pl", "Subject", "Body");

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendEmailSkipsBlankRecipient() {
        emailService.sendEmail(" ", "Subject", "Body");
        emailService.sendEmail(null, "Subject", "Body");

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void sendEmailSwallowsMailFailure() {
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));

        assertDoesNotThrow(() -> emailService.sendEmail("a@test.pl", "Subject", "Body"));
    }

    @Test
    void orderConfirmationGoesToBuyerWithItems() {
        emailService.sendOrderConfirmationToBuyer(event());

        SimpleMailMessage message = captureMessage();
        assertArrayEquals(new String[]{"buyer@test.pl"}, message.getTo());
        assertTrue(message.getSubject().contains("#7"));
        assertTrue(message.getText().contains("Jan Kowalski"));
        assertTrue(message.getText().contains("Krzesło x2 = 20.00 zł"));
        assertTrue(message.getText().contains("Razem: 20.00 zł"));
        assertTrue(message.getText().contains("seller@test.pl"));
    }

    @Test
    void newOrderNotificationGoesToSeller() {
        emailService.sendNewOrderNotificationToSeller(event());

        SimpleMailMessage message = captureMessage();
        assertArrayEquals(new String[]{"seller@test.pl"}, message.getTo());
        assertTrue(message.getSubject().contains("nowe zamówienie #7"));
        assertTrue(message.getText().contains("Anna Nowak"));
        assertTrue(message.getText().contains("buyer@test.pl"));
    }

    private SimpleMailMessage captureMessage() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        return captor.getValue();
    }

    private static OrderCreatedEvent event() {
        return new OrderCreatedEvent(
                7L,
                LocalDateTime.of(2026, 11, 29, 12, 0),
                "buyer@test.pl",
                "Anna Nowak",
                "seller@test.pl",
                "Jan Kowalski",
                new BigDecimal("20.00"),
                List.of(new OrderCreatedEvent.Line("Krzesło", 2, new BigDecimal("20.00"))));
    }
}
