package com.example.zerowaste.dto.review;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SellerRatingDto {
    private Long sellerId;
    private double averageRating;
    private long reviewCount;
}
