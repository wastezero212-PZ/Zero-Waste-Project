package com.example.zerowaste.dto.chat;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ConversationDto {
    private Long id;
    private Long buyerId;
    private Long sellerId;
    private Long productId;
    private String productTitle;
    private String buyerName;
    private String sellerName;
    private LocalDateTime createdAt;
}
