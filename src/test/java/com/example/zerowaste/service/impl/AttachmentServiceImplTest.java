package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dropbox.core.v2.files.FileMetadata;
import com.example.zerowaste.exception.CoverImageExistsException;
import com.example.zerowaste.model.Attachment;
import com.example.zerowaste.model.Product;
import com.example.zerowaste.model.ProductImage;
import com.example.zerowaste.repository.AttachmentRepository;
import com.example.zerowaste.repository.ProductImageRepository;
import com.example.zerowaste.repository.ProductRepository;
import com.example.zerowaste.service.DropboxService;
import jakarta.persistence.EntityNotFoundException;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceImplTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductImageRepository productImageRepository;
    @Mock
    private AttachmentRepository attachmentRepository;
    @Mock
    private DropboxService dropboxService;
    @Mock
    private MultipartFile multipartFile;

    @InjectMocks
    private AttachmentServiceImpl attachmentService;

    private Product product;
    private Attachment attachment;
    private FileMetadata fileMetadata;

    @BeforeEach
    void setUp() {
        product = new Product();
        product.setId(1L);

        attachment = new Attachment();
        attachment.setId(10L);
        attachment.setDropboxFileID("id:abc123");
        attachment.setFilename("eco-bag.png");
        attachment.setMimeType("image/png");

        fileMetadata = mock(FileMetadata.class);
    }

    @Test
    void uploadProductCoverImage_validRequest_uploadsAndSavesCoverImage() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(productImageRepository.findByProductId(1L)).thenReturn(Optional.empty());
        when(dropboxService.uploadFile(multipartFile)).thenReturn(fileMetadata);
        when(fileMetadata.getId()).thenReturn("id:abc123");
        when(multipartFile.getOriginalFilename()).thenReturn("eco-bag.png");
        when(multipartFile.getContentType()).thenReturn("image/png");
        when(attachmentRepository.save(any(Attachment.class))).thenReturn(attachment);

        Attachment result = attachmentService.uploadProductCoverImage(multipartFile, 1L);

        assertNotNull(result);
        assertEquals(10L, result.getId());
        verify(productImageRepository).save(any(ProductImage.class));
    }

    @Test
    void uploadProductCoverImage_existingCover_throwsCoverImageExistsException() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(productImageRepository.findByProductId(1L)).thenReturn(Optional.of(new ProductImage()));

        assertThrows(
                CoverImageExistsException.class,
                () -> attachmentService.uploadProductCoverImage(multipartFile, 1L));

        verify(dropboxService, never()).uploadFile(any());
        verify(attachmentRepository, never()).save(any());
        verify(productImageRepository, never()).save(any());
    }

    @Test
    void uploadProductCoverImage_missingProduct_throwsEntityNotFoundException() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> attachmentService.uploadProductCoverImage(multipartFile, 99L));

        verify(dropboxService, never()).uploadFile(any());
    }

    @Test
    void uploadProductImage_validRequest_uploadsAndSavesNonCoverImage() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(dropboxService.uploadFile(multipartFile)).thenReturn(fileMetadata);
        when(fileMetadata.getId()).thenReturn("id:abc123");
        when(multipartFile.getOriginalFilename()).thenReturn("eco-bag.png");
        when(multipartFile.getContentType()).thenReturn("image/png");
        when(attachmentRepository.save(any(Attachment.class))).thenReturn(attachment);

        Attachment result = attachmentService.uploadProductImage(multipartFile, 1L);

        assertNotNull(result);
        assertEquals(10L, result.getId());
        verify(productImageRepository).save(any(ProductImage.class));
    }

    @Test
    void getAllProductImagesByProductId_filtersDescriptionAndReturnsPage() {
        Pageable pageable = PageRequest.of(0, 10);

        ProductImage descImage = mock(ProductImage.class);
        when(descImage.isDescription()).thenReturn(true);
        when(descImage.getAttachmentId()).thenReturn(10L);

        ProductImage nonDescImage = mock(ProductImage.class);
        when(nonDescImage.isDescription()).thenReturn(false);

        when(productImageRepository.findAllByProductId(1L))
                .thenReturn(List.of(descImage, nonDescImage));
        when(attachmentRepository.findById(10L)).thenReturn(Optional.of(attachment));

        Page<Attachment> expectedPage = new PageImpl<>(List.of(attachment), pageable, 1);
        when(attachmentRepository.findAllByIdIn(List.of(10L), pageable)).thenReturn(expectedPage);

        Page<Attachment> result = attachmentService.getAllProductImagesByProductId(pageable, 1L);

        assertEquals(1, result.getTotalElements());
        assertEquals(10L, result.getContent().get(0).getId());
    }

    @Test
    void getCoverImageAttachmentByProductId_exists_returnsAttachment() {
        ProductImage coverImage = mock(ProductImage.class);
        when(coverImage.getAttachmentId()).thenReturn(10L);

        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(productImageRepository.findByProductIdAndIsCover(1L, true))
                .thenReturn(Optional.of(coverImage));
        when(attachmentRepository.findById(10L)).thenReturn(Optional.of(attachment));

        Attachment result = attachmentService.getCoverImageAttachmentByProductId(1L);

        assertEquals(10L, result.getId());
    }

    @Test
    void getCoverImageAttachmentByProductId_missingCover_throwsEntityNotFoundException() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(productImageRepository.findByProductIdAndIsCover(1L, true))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> attachmentService.getCoverImageAttachmentByProductId(1L));
    }

    @Test
    void streamAttachmentFile_validId_fetchesFromDropbox() {
        ProductImage coverImage = mock(ProductImage.class);
        when(coverImage.getAttachmentId()).thenReturn(10L);

        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(productImageRepository.findByProductIdAndIsCover(1L, true))
                .thenReturn(Optional.of(coverImage));
        when(attachmentRepository.findById(10L)).thenReturn(Optional.of(attachment));

        OutputStream outputStream = new ByteArrayOutputStream();
        attachmentService.streamAttachmentFile(1L, outputStream);

        verify(dropboxService).fetchFile("id:abc123", outputStream);
    }

    @Test
    void deleteAttachmentById_existingAttachment_deletesLinksDropboxAndRecord() {
        when(attachmentRepository.findById(10L)).thenReturn(Optional.of(attachment));

        attachmentService.deleteAttachmentById(10L);

        verify(productImageRepository).deleteAllByAttachmentId(10L);
        verify(dropboxService).deleteFile("id:abc123");
        verify(attachmentRepository).delete(attachment);
    }

    @Test
    void deleteAttachmentById_missingAttachment_throwsEntityNotFoundException() {
        when(attachmentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> attachmentService.deleteAttachmentById(99L));

        verify(dropboxService, never()).deleteFile(any());
        verify(attachmentRepository, never()).delete(any());
    }
}
