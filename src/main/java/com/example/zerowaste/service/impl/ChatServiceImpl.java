package com.example.zerowaste.service.impl;

import com.example.zerowaste.dto.chat.ConversationDto;
import com.example.zerowaste.dto.chat.MessageDto;
import com.example.zerowaste.dto.chat.MessageRequestDto;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.mapper.ChatMapper;
import com.example.zerowaste.model.Conversation;
import com.example.zerowaste.model.Message;
import com.example.zerowaste.model.Product;
import com.example.zerowaste.model.User;
import com.example.zerowaste.repository.ConversationRepository;
import com.example.zerowaste.repository.MessageRepository;
import com.example.zerowaste.repository.ProductRepository;
import com.example.zerowaste.repository.UserRepository;
import com.example.zerowaste.service.ChatService;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ChatMapper chatMapper;

    @Override
    @Transactional
    public ConversationDto startConversation(Long userId, Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Product not found with id: " + productId));

        User seller = product.getSeller();

        if (Objects.equals(userId, seller.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Cannot start a conversation with yourself");
        }

        Conversation conversation = conversationRepository
                .findByBuyerIdAndSellerIdAndProductId(userId, seller.getId(), productId)
                .orElseGet(() -> {
                    User buyer = userRepository.findById(userId)
                            .orElseThrow(() -> new EntityNotFoundException(
                                    "User not found with id: " + userId));

                    Conversation newConversation = new Conversation();
                    newConversation.setBuyer(buyer);
                    newConversation.setSeller(seller);
                    newConversation.setProduct(product);

                    return conversationRepository.save(newConversation);
                });

        return chatMapper.toDto(conversation);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ConversationDto> getConversations(Long userId, Pageable pageable) {
        return conversationRepository
                .findAllByBuyerIdOrSellerId(userId, userId, pageable)
                .map(chatMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MessageDto> getMessages(Long userId, Long conversationId, Pageable pageable) {
        findConversation(userId, conversationId);

        return messageRepository
                .findAllByConversationIdOrderBySentAtAscIdAsc(conversationId, pageable)
                .map(chatMapper::toDto);
    }

    @Override
    @Transactional
    public MessageDto sendMessage(Long userId, Long conversationId, MessageRequestDto request) {
        Conversation conversation = findConversation(userId, conversationId);

        User sender = Objects.equals(conversation.getBuyer().getId(), userId)
                ? conversation.getBuyer()
                : conversation.getSeller();

        Message message = new Message();
        message.setConversation(conversation);
        message.setSender(sender);
        message.setContent(request.getContent());

        return chatMapper.toDto(messageRepository.save(message));
    }

    private Conversation findConversation(Long userId, Long conversationId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Conversation not found with id: " + conversationId));

        if (!Objects.equals(conversation.getBuyer().getId(), userId)
                && !Objects.equals(conversation.getSeller().getId(), userId)) {
            throw new AccessDeniedException("You cannot access another user's conversation");
        }

        return conversation;
    }
}
