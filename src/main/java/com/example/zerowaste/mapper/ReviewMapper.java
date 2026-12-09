package com.example.zerowaste.mapper;

import com.example.zerowaste.config.MapperConfig;
import com.example.zerowaste.dto.review.ReviewDto;
import com.example.zerowaste.dto.review.ReviewRequestDto;
import com.example.zerowaste.model.Review;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapperConfig.class)
public interface ReviewMapper {

    @Mapping(target = "orderId", source = "order.id")
    @Mapping(target = "authorId", source = "author.id")
    @Mapping(target = "authorName", expression = "java(review.getAuthor().getFirstName() + \" \" + review.getAuthor().getLastName())")
    @Mapping(target = "sellerId", source = "seller.id")
    ReviewDto toDto(Review review);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "order", ignore = true)
    @Mapping(target = "author", ignore = true)
    @Mapping(target = "seller", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    Review toEntity(ReviewRequestDto requestDto);
}
