package com.example.zerowaste.repository;

import com.example.zerowaste.model.ProductImage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {
    Optional<ProductImage> findByProductId(Long productId);

    List<ProductImage> findAllByProductId(Long productId);

    Optional<ProductImage> findByProductIdAndIsCover(Long productId, boolean isCover);

    void deleteAllByAttachmentId(Long attachmentId);
}
