package com.example.zerowaste.dto.review;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReviewDto {
    private Long id;
    private Long orderId;
    private Long authorId;
    private String authorName;
    private Long sellerId;
    private int rating;
    private String comment;
    private LocalDateTime createdAt;
}
