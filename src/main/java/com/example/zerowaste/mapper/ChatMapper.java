package com.example.zerowaste.mapper;

import com.example.zerowaste.config.MapperConfig;
import com.example.zerowaste.dto.chat.ConversationDto;
import com.example.zerowaste.dto.chat.MessageDto;
import com.example.zerowaste.model.Conversation;
import com.example.zerowaste.model.Message;
import com.example.zerowaste.model.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapperConfig.class)
public interface ChatMapper {

    @Mapping(source = "buyer.id", target = "buyerId")
    @Mapping(source = "seller.id", target = "sellerId")
    @Mapping(source = "product.id", target = "productId")
    @Mapping(source = "product.title", target = "productTitle")
    @Mapping(target = "buyerName", expression = "java(fullName(conversation.getBuyer()))")
    @Mapping(target = "sellerName", expression = "java(fullName(conversation.getSeller()))")
    ConversationDto toDto(Conversation conversation);

    @Mapping(source = "conversation.id", target = "conversationId")
    @Mapping(source = "sender.id", target = "senderId")
    @Mapping(target = "senderName", expression = "java(fullName(message.getSender()))")
    MessageDto toDto(Message message);

    default String fullName(User user) {
        return user.getFirstName() + " " + user.getLastName();
    }
}
