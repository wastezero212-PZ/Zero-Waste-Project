package com.example.zerowaste.mapper;

import com.example.zerowaste.config.MapperConfig;
import com.example.zerowaste.dto.shoppingcart.CartItemResponseDto;
import com.example.zerowaste.dto.shoppingcart.ShoppingCartResponseDto;
import com.example.zerowaste.model.CartItem;
import com.example.zerowaste.model.ShoppingCart;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapperConfig.class)
public interface CartMapper {
    @Mapping(source = "owner.id", target = "ownerId")
    ShoppingCartResponseDto toDto(ShoppingCart cart);

    @Mapping(source = "product.id", target = "productId")
    @Mapping(source = "product.title", target = "productTitle")
    @Mapping(source = "product.price", target = "productPrice")
    @Mapping(source = "product.quantity", target = "availableQuantity")
    @Mapping(source = "product.seller.id", target = "sellerId")
    CartItemResponseDto toItemDto(CartItem item);
}
