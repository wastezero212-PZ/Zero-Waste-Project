package com.example.zerowaste.repository;

import com.example.zerowaste.model.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, Long> {

    Page<Message> findAllByConversationIdOrderBySentAtAscIdAsc(
            Long conversationId, Pageable pageable);
}
