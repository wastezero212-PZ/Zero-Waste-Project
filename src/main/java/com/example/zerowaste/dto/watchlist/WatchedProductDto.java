package com.example.zerowaste.dto.watchlist;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WatchedProductDto {
    private Long id;
    private Long productId;
    private String productTitle;
    private BigDecimal productPrice;
    private int productQuantity;
    private Long sellerId;
    private LocalDateTime createdAt;
}
