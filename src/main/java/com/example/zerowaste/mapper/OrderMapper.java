package com.example.zerowaste.mapper;

import com.example.zerowaste.config.MapperConfig;
import com.example.zerowaste.dto.order.OrderDto;
import com.example.zerowaste.dto.order.OrderItemDto;
import com.example.zerowaste.event.OrderCreatedEvent;
import com.example.zerowaste.model.CartItem;
import com.example.zerowaste.model.Order;
import com.example.zerowaste.model.OrderItem;
import com.example.zerowaste.model.User;
import java.math.BigDecimal;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapperConfig.class)
public interface OrderMapper {

    default OrderDto toDto(Order order) {

        List<OrderItemDto> list = order.getOrderItems().stream()
                .map(this::toOrderItemDto)
                .toList();

        OrderDto dto = new OrderDto();
        dto.setId(order.getId());
        dto.setSellerId(order.getSeller().getId());
        dto.setTotalPrice(order.getTotalPrice());
        dto.setOrderDate(order.getOrderDate());
        dto.setItems(list);

        return dto;
    }

    default OrderItem toEntity(CartItem cartItem) {
        OrderItem item = new OrderItem();
        item.setProduct(cartItem.getProduct());
        item.setQuantity(cartItem.getQuantity());
        item.setTotalPrice(cartItem.getProduct().getPrice().multiply(new BigDecimal(cartItem.getQuantity())));
        return item;
    }

    default OrderItemDto toOrderItemDto(OrderItem orderItem) {
        OrderItemDto dto = new OrderItemDto();
        dto.setId(orderItem.getId());
        dto.setProductId(orderItem.getProduct().getId());
        dto.setQuantity((long) orderItem.getQuantity());
        dto.setPriceTotal(orderItem.getTotalPrice());
        dto.setSellerId(orderItem.getProduct().getSeller().getId());
        return dto;
    }

    @Mapping(target = "orderId", source = "id")
    @Mapping(target = "buyerEmail", source = "buyer.email")
    @Mapping(target = "buyerName", expression = "java(fullName(order.getBuyer()))")
    @Mapping(target = "sellerEmail", source = "seller.email")
    @Mapping(target = "sellerName", expression = "java(fullName(order.getSeller()))")
    @Mapping(target = "items", source = "orderItems")
    OrderCreatedEvent toCreatedEvent(Order order);

    @Mapping(target = "productTitle", source = "product.title")
    OrderCreatedEvent.Line toCreatedEventLine(OrderItem orderItem);

    default String fullName(User user) {
        return user.getFirstName() + " " + user.getLastName();
    }
}
