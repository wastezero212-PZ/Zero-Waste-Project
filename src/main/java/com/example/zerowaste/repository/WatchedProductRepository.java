package com.example.zerowaste.repository;

import com.example.zerowaste.model.WatchedProduct;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface WatchedProductRepository extends JpaRepository<WatchedProduct, Long> {

    Page<WatchedProduct> findAllByUser_Id(Long userId, Pageable pageable);

    Optional<WatchedProduct> findByUser_IdAndProduct_Id(Long userId, Long productId);

    boolean existsByUser_IdAndProduct_Id(Long userId, Long productId);
}
