package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ChatServiceImplTest {

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ChatMapper chatMapper;

    @InjectMocks
    private ChatServiceImpl chatService;

    private User buyer;
    private User seller;
    private Product product;
    private Conversation conversation;
    private MessageRequestDto request;

    @BeforeEach
    void setUp() {
        buyer = new User();
        buyer.setId(1L);

        seller = new User();
        seller.setId(2L);

        product = new Product();
        product.setId(10L);
        product.setTitle("Laptop");
        product.setSeller(seller);

        conversation = new Conversation();
        conversation.setId(100L);
        conversation.setBuyer(buyer);
        conversation.setSeller(seller);
        conversation.setProduct(product);

        request = new MessageRequestDto();
        request.setContent("Is this product available?");
    }

    @Test
    void shouldCreateConversation() {
        ConversationDto dto = new ConversationDto();

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));
        when(conversationRepository.findByBuyerIdAndSellerIdAndProductId(1L, 2L, 10L))
                .thenReturn(Optional.empty());
        when(userRepository.findById(1L))
                .thenReturn(Optional.of(buyer));
        when(conversationRepository.save(any(Conversation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(chatMapper.toDto(any(Conversation.class)))
                .thenReturn(dto);

        assertSame(dto, chatService.startConversation(1L, 10L));

        ArgumentCaptor<Conversation> captor =
                ArgumentCaptor.forClass(Conversation.class);

        verify(conversationRepository).save(captor.capture());

        Conversation saved = captor.getValue();

        assertEquals(buyer, saved.getBuyer());
        assertEquals(seller, saved.getSeller());
        assertEquals(product, saved.getProduct());
    }

    @Test
    void shouldReturnExistingConversation() {
        ConversationDto dto = new ConversationDto();

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));
        when(conversationRepository.findByBuyerIdAndSellerIdAndProductId(1L, 2L, 10L))
                .thenReturn(Optional.of(conversation));
        when(chatMapper.toDto(conversation)).thenReturn(dto);

        assertSame(dto, chatService.startConversation(1L, 10L));

        verify(conversationRepository, never()).save(any(Conversation.class));
    }

    @Test
    void shouldRejectConversationWithYourself() {
        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> chatService.startConversation(2L, 10L));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void shouldRejectMissingProduct() {
        when(productRepository.findById(10L))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> chatService.startConversation(1L, 10L));
    }

    @Test
    void shouldRejectMissingBuyer() {
        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));
        when(conversationRepository.findByBuyerIdAndSellerIdAndProductId(1L, 2L, 10L))
                .thenReturn(Optional.empty());
        when(userRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> chatService.startConversation(1L, 10L));
    }

    @Test
    void shouldReturnUserConversations() {
        Pageable pageable = Pageable.unpaged();
        ConversationDto dto = new ConversationDto();

        when(conversationRepository.findAllByBuyerIdOrSellerId(1L, 1L, pageable))
                .thenReturn(new PageImpl<>(List.of(conversation)));
        when(chatMapper.toDto(conversation)).thenReturn(dto);

        Page<ConversationDto> result =
                chatService.getConversations(1L, pageable);

        assertEquals(1, result.getTotalElements());
        assertSame(dto, result.getContent().get(0));
    }

    @Test
    void shouldReturnConversationMessages() {
        Pageable pageable = Pageable.unpaged();
        Message message = new Message();
        MessageDto dto = new MessageDto();

        when(conversationRepository.findById(100L))
                .thenReturn(Optional.of(conversation));
        when(messageRepository.findAllByConversationIdOrderBySentAtAscIdAsc(100L, pageable))
                .thenReturn(new PageImpl<>(List.of(message)));
        when(chatMapper.toDto(message)).thenReturn(dto);

        Page<MessageDto> result =
                chatService.getMessages(1L, 100L, pageable);

        assertEquals(1, result.getTotalElements());
        assertSame(dto, result.getContent().get(0));
    }

    @Test
    void shouldSendMessageAsBuyer() {
        MessageDto dto = new MessageDto();

        when(conversationRepository.findById(100L))
                .thenReturn(Optional.of(conversation));
        when(messageRepository.save(any(Message.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(chatMapper.toDto(any(Message.class)))
                .thenReturn(dto);

        assertSame(dto, chatService.sendMessage(1L, 100L, request));

        ArgumentCaptor<Message> captor =
                ArgumentCaptor.forClass(Message.class);

        verify(messageRepository).save(captor.capture());

        assertEquals(buyer, captor.getValue().getSender());
        assertEquals(conversation, captor.getValue().getConversation());
        assertEquals(request.getContent(), captor.getValue().getContent());
    }

    @Test
    void shouldSendMessageAsSeller() {
        MessageDto dto = new MessageDto();

        when(conversationRepository.findById(100L))
                .thenReturn(Optional.of(conversation));
        when(messageRepository.save(any(Message.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(chatMapper.toDto(any(Message.class)))
                .thenReturn(dto);

        assertSame(dto, chatService.sendMessage(2L, 100L, request));

        ArgumentCaptor<Message> captor =
                ArgumentCaptor.forClass(Message.class);

        verify(messageRepository).save(captor.capture());

        assertEquals(seller, captor.getValue().getSender());
    }

    @Test
    void shouldRejectReadingAnotherUsersMessages() {
        Pageable pageable = Pageable.unpaged();

        when(conversationRepository.findById(100L))
                .thenReturn(Optional.of(conversation));

        assertThrows(AccessDeniedException.class,
                () -> chatService.getMessages(3L, 100L, pageable));

        verify(messageRepository, never())
                .findAllByConversationIdOrderBySentAtAscIdAsc(100L, pageable);
    }

    @Test
    void shouldRejectSendingMessageInAnotherUsersConversation() {
        when(conversationRepository.findById(100L))
                .thenReturn(Optional.of(conversation));

        assertThrows(AccessDeniedException.class,
                () -> chatService.sendMessage(3L, 100L, request));

        verify(messageRepository, never()).save(any(Message.class));
    }

    @Test
    void shouldRejectMissingConversation() {
        when(conversationRepository.findById(100L))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> chatService.sendMessage(1L, 100L, request));
    }
}
