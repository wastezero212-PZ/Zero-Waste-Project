package com.example.zerowaste.repository;

import com.example.zerowaste.model.Attachment;
import java.util.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, Long> {
    Page<Attachment> findAllByIdIn(Collection<Long> ids, Pageable pageable);
}
