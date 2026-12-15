package com.example.zerowaste.repository;

import com.example.zerowaste.model.Conversation;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByBuyerIdAndSellerIdAndProductId(
            Long buyerId, Long sellerId, Long productId);

    Page<Conversation> findAllByBuyerIdOrSellerId(
            Long buyerId, Long sellerId, Pageable pageable);
}
