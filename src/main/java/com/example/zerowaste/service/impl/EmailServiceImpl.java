package com.example.zerowaste.service.impl;

import com.example.zerowaste.event.OrderCreatedEvent;
import com.example.zerowaste.service.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;
    private final boolean enabled;
    private final String from;

    public EmailServiceImpl(JavaMailSender mailSender,
                            @Value("${app.mail.enabled:false}") boolean enabled,
                            @Value("${app.mail.from:no-reply@zerowaste.local}") String from) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.from = from;
    }

    @Override
    public void sendEmail(String to, String subject, String body) {
        if (to == null || to.isBlank()) {
            log.warn("Skipping email '{}': no recipient", subject);
            return;
        }
        if (!enabled) {
            log.info("Mail disabled (app.mail.enabled=false). Would send '{}' to {}", subject, to);
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);

        try {
            mailSender.send(message);
            log.info("Sent email '{}' to {}", subject, to);
        } catch (MailException e) {
            log.error("Failed to send email '{}' to {}", subject, to, e);
        }
    }

    @Override
    public void sendOrderConfirmationToBuyer(OrderCreatedEvent event) {
        String subject = "Zero Waste - potwierdzenie zamówienia #" + event.orderId();
        String body = "Cześć " + event.buyerName() + ",\n\n"
                + "Twoje zamówienie #" + event.orderId() + " zostało złożone.\n"
                + "Sprzedawca: " + event.sellerName() + " (" + event.sellerEmail() + ")\n\n"
                + itemsSection(event)
                + "\nDziękujemy, że dajesz rzeczom drugie życie!\nZespół Zero Waste";
        sendEmail(event.buyerEmail(), subject, body);
    }

    @Override
    public void sendNewOrderNotificationToSeller(OrderCreatedEvent event) {
        String subject = "Zero Waste - nowe zamówienie #" + event.orderId();
        String body = "Cześć " + event.sellerName() + ",\n\n"
                + "Otrzymałeś nowe zamówienie #" + event.orderId() + ".\n"
                + "Kupujący: " + event.buyerName() + " (" + event.buyerEmail() + ")\n\n"
                + itemsSection(event)
                + "\nZespół Zero Waste";
        sendEmail(event.sellerEmail(), subject, body);
    }

    private String itemsSection(OrderCreatedEvent event) {
        StringBuilder sb = new StringBuilder("Produkty:\n");
        for (OrderCreatedEvent.Line line : event.items()) {
            sb.append(" - ").append(line.productTitle())
                    .append(" x").append(line.quantity())
                    .append(" = ").append(line.totalPrice()).append(" zł\n");
        }
        sb.append("Razem: ").append(event.totalPrice()).append(" zł\n");
        return sb.toString();
    }
}
