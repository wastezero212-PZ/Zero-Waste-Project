package com.example.zerowaste.dto.product;

import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductMapPinDto {
    private Long id;
    private String title;
    private BigDecimal price;
    private int quantity;
    private Double latitude;
    private Double longitude;
    private Double distanceMeters;
}
