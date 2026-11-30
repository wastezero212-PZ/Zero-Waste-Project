package com.example.zerowaste.service;

import com.example.zerowaste.model.Attachment;
import java.io.OutputStream;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

public interface AttachmentService {

    Attachment uploadProductCoverImage(MultipartFile file, Long productId);

    Attachment uploadProductImage(MultipartFile file, Long productId);

    Page<Attachment> getAllProductImagesByProductId(Pageable pageable, Long productId);

    Attachment getCoverImageAttachmentByProductId(Long id);

    void deleteAttachmentById(Long id);

    void streamAttachmentFile(Long id, OutputStream outputStream);
}
