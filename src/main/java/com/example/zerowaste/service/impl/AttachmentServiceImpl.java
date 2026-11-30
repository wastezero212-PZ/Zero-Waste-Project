package com.example.zerowaste.service.impl;

import com.dropbox.core.v2.files.FileMetadata;
import com.example.zerowaste.exception.CoverImageExistsException;
import com.example.zerowaste.model.Attachment;
import com.example.zerowaste.model.Product;
import com.example.zerowaste.model.ProductImage;
import com.example.zerowaste.repository.AttachmentRepository;
import com.example.zerowaste.repository.ProductImageRepository;
import com.example.zerowaste.repository.ProductRepository;
import com.example.zerowaste.service.AttachmentService;
import com.example.zerowaste.service.DropboxService;
import jakarta.persistence.EntityNotFoundException;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class AttachmentServiceImpl implements AttachmentService {

    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final AttachmentRepository attachmentRepository;
    private final DropboxService dropboxService;

    private Attachment savetoDropbox(MultipartFile file) {
        FileMetadata uploadedFile = dropboxService.uploadFile(file);

        Attachment attachment = new Attachment();
        attachment.setDropboxFileID(uploadedFile.getId());
        attachment.setFilename(file.getOriginalFilename());
        attachment.setMimeType(file.getContentType());
        attachment.setUploadDate(LocalDateTime.now());

        return attachmentRepository.save(attachment);
    }

    @Override
    @Transactional
    public Attachment uploadProductCoverImage(MultipartFile file, Long productId) {

        Product product = productRepository.findById(productId).orElseThrow(
                () -> new EntityNotFoundException("Product not found with id: " + productId)
        );

        if (productImageRepository.findByProductId(productId).isPresent()) {
            throw new CoverImageExistsException("Cover image already exists for product with id: " + productId);
        }

        Attachment saved = savetoDropbox(file);

        ProductImage productImage = new ProductImage();
        productImage.setAttachmentId(saved.getId());
        productImage.setCover(true);
        productImage.setProductId(product.getId());
        productImageRepository.save(productImage);

        return saved;
    }

    @Override
    @Transactional
    public Attachment uploadProductImage(MultipartFile file, Long productId) {

        Product product = productRepository.findById(productId).orElseThrow(
                () -> new EntityNotFoundException("Product not found with id: " + productId)
        );

        Attachment saved = savetoDropbox(file);

        ProductImage productImage = new ProductImage();
        productImage.setAttachmentId(saved.getId());
        productImage.setCover(false);
        productImage.setProductId(product.getId());
        productImageRepository.save(productImage);

        return saved;
    }

    @Override
    public Page<Attachment> getAllProductImagesByProductId(Pageable pageable, Long productId) {

        List<Long> attachmentIds = productImageRepository
                .findAllByProductId(productId)
                .stream()
                .filter(ProductImage::isDescription)
                .map(ProductImage::getAttachmentId)
                .map(attachmentRepository::findById)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .map(Attachment::getId)
                .toList();

        return attachmentRepository.findAllByIdIn(attachmentIds, pageable);
    }

    @Override
    public Attachment getCoverImageAttachmentByProductId(Long id) {

        productRepository.findById(id).orElseThrow(
                () -> new EntityNotFoundException("Product not found with id: " + id)
        );

        ProductImage productImage = productImageRepository.findByProductIdAndIsCover(id, true).orElseThrow(
                () -> new EntityNotFoundException("Cover Image not found for product with id: " + id)
        );

        return attachmentRepository.findById(productImage.getAttachmentId()).orElseThrow(
                () -> new EntityNotFoundException("Attachment not found with id: " + id));
    }

    public void streamAttachmentFile(Long id, OutputStream outputStream) {
        Attachment attachment = getCoverImageAttachmentByProductId(id);
        dropboxService.fetchFile(attachment.getDropboxFileID(), outputStream);
    }

    @Transactional
    @Override
    public void deleteAttachmentById(Long id) {

        Attachment attachment = attachmentRepository.findById(id).orElseThrow(
                () -> new EntityNotFoundException("Attachment not found with id: " + id)
        );

        productImageRepository.deleteAllByAttachmentId(attachment.getId());
        dropboxService.deleteFile(attachment.getDropboxFileID());
        attachmentRepository.delete(attachment);
    }
}
