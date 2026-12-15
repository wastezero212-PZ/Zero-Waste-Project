package com.example.zerowaste.service;

import com.example.zerowaste.dto.chat.ConversationDto;
import com.example.zerowaste.dto.chat.MessageDto;
import com.example.zerowaste.dto.chat.MessageRequestDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ChatService {

    ConversationDto startConversation(Long userId, Long productId);

    Page<ConversationDto> getConversations(Long userId, Pageable pageable);

    Page<MessageDto> getMessages(Long userId, Long conversationId, Pageable pageable);

    MessageDto sendMessage(Long userId, Long conversationId, MessageRequestDto request);
}
