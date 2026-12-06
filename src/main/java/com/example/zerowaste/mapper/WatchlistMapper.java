package com.example.zerowaste.mapper;

import com.example.zerowaste.config.MapperConfig;
import com.example.zerowaste.dto.watchlist.WatchedProductDto;
import com.example.zerowaste.model.WatchedProduct;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapperConfig.class)
public interface WatchlistMapper {

    @Mapping(target = "productId", source = "product.id")
    @Mapping(target = "productTitle", source = "product.title")
    @Mapping(target = "productPrice", source = "product.price")
    @Mapping(target = "productQuantity", source = "product.quantity")
    @Mapping(target = "sellerId", source = "product.seller.id")
    WatchedProductDto toDto(WatchedProduct watchedProduct);
}
