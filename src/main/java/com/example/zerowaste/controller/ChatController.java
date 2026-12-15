package com.example.zerowaste.controller;

import com.example.zerowaste.dto.chat.ConversationDto;
import com.example.zerowaste.dto.chat.MessageDto;
import com.example.zerowaste.dto.chat.MessageRequestDto;
import com.example.zerowaste.model.User;
import com.example.zerowaste.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Chat Controller", description = "Endpoints for managing conversations and messages")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/product/{productId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Start or open a conversation with the product seller.")
    public ConversationDto startConversation(
            @AuthenticationPrincipal User user,
            @PathVariable Long productId) {
        return chatService.startConversation(user.getId(), productId);
    }

    @GetMapping("/conversations")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get conversations of the currently logged-in user.")
    public Page<ConversationDto> getConversations(
            @AuthenticationPrincipal User user,
            Pageable pageable) {
        return chatService.getConversations(user.getId(), pageable);
    }

    @GetMapping("/conversations/{conversationId}/messages")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get messages from a conversation.")
    public Page<MessageDto> getMessages(
            @AuthenticationPrincipal User user,
            @PathVariable Long conversationId,
            Pageable pageable) {
        return chatService.getMessages(user.getId(), conversationId, pageable);
    }

    @PostMapping("/conversations/{conversationId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Send a message in a conversation.")
    public MessageDto sendMessage(
            @AuthenticationPrincipal User user,
            @PathVariable Long conversationId,
            @Valid @RequestBody MessageRequestDto request) {
        return chatService.sendMessage(user.getId(), conversationId, request);
    }
}
