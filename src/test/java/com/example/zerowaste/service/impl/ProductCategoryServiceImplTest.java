package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.zerowaste.dto.category.ProductCategoryDto;
import com.example.zerowaste.dto.category.ProductCategoryRequestDto;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.mapper.ProductCategoryMapper;
import com.example.zerowaste.model.ProductCategory;
import com.example.zerowaste.repository.ProductCategoryRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ProductCategoryServiceImplTest {

    @Mock
    private ProductCategoryRepository categoryRepository;

    @Mock
    private ProductCategoryMapper categoryMapper;

    @InjectMocks
    private ProductCategoryServiceImpl categoryService;

    @Test
    void saveNormalizesName() {
        ProductCategoryRequestDto request = request("  ELECTRONICS  ");
        ProductCategory category = category("  ELECTRONICS  ");
        ProductCategoryDto dto = new ProductCategoryDto();

        when(categoryMapper.toEntity(request)).thenReturn(category);
        when(categoryRepository.save(category)).thenReturn(category);
        when(categoryMapper.toDto(category)).thenReturn(dto);

        ProductCategoryDto result = categoryService.save(request);

        assertSame(dto, result);
        assertEquals("electronics", category.getName());
        verify(categoryRepository).existsByNameIgnoreCase("electronics");
        verify(categoryRepository).save(category);
    }

    @Test
    void saveRejectsDuplicateName() {
        ProductCategoryRequestDto request = request("Electronics");
        ProductCategory category = category("Electronics");

        when(categoryMapper.toEntity(request)).thenReturn(category);
        when(categoryRepository.existsByNameIgnoreCase("electronics"))
                .thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> categoryService.save(request));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(categoryRepository, never()).save(any(ProductCategory.class));
    }

    @Test
    void saveRejectsBlankName() {
        ProductCategoryRequestDto request = request("   ");
        ProductCategory category = category("   ");

        when(categoryMapper.toEntity(request)).thenReturn(category);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> categoryService.save(request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(categoryRepository, never()).save(any(ProductCategory.class));
    }

    @Test
    void findAllReturnsCategories() {
        PageRequest pageable = PageRequest.of(0, 10);
        ProductCategory category = category("electronics");
        ProductCategoryDto dto = new ProductCategoryDto();

        when(categoryRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(category)));
        when(categoryMapper.toDto(category)).thenReturn(dto);

        Page<ProductCategoryDto> result = categoryService.findAll(pageable);

        assertEquals(1, result.getTotalElements());
        assertSame(dto, result.getContent().get(0));
    }

    @Test
    void getByIdReturnsCategory() {
        ProductCategory category = category("electronics");
        ProductCategoryDto dto = new ProductCategoryDto();

        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(categoryMapper.toDto(category)).thenReturn(dto);

        ProductCategoryDto result = categoryService.getById(1L);

        assertSame(dto, result);
    }

    @Test
    void getByIdThrowsWhenMissing() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> categoryService.getById(1L));
    }

    @Test
    void updateNormalizesName() {
        ProductCategoryRequestDto request = request("  CLOTHING  ");
        ProductCategory category = category("electronics");
        ProductCategoryDto dto = new ProductCategoryDto();

        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));

        doAnswer(invocation -> {
            category.setName(request.getName());
            return null;
        }).when(categoryMapper).updateFromDto(request, category);

        when(categoryRepository.save(category)).thenReturn(category);
        when(categoryMapper.toDto(category)).thenReturn(dto);

        ProductCategoryDto result = categoryService.updateById(1L, request);

        assertSame(dto, result);
        assertEquals("clothing", category.getName());
        verify(categoryRepository)
                .existsByNameIgnoreCaseAndIdNot("clothing", 1L);
    }

    @Test
    void updateRejectsDuplicateName() {
        ProductCategoryRequestDto request = request("Clothing");
        ProductCategory category = category("electronics");

        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));

        doAnswer(invocation -> {
            category.setName(request.getName());
            return null;
        }).when(categoryMapper).updateFromDto(request, category);

        when(categoryRepository.existsByNameIgnoreCaseAndIdNot("clothing", 1L))
                .thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> categoryService.updateById(1L, request));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(categoryRepository, never()).save(any(ProductCategory.class));
    }

    @Test
    void deleteRemovesCategory() {
        ProductCategory category = category("electronics");

        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));

        categoryService.deleteById(1L);

        verify(categoryRepository).delete(category);
    }

    @Test
    void deleteThrowsWhenMissing() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> categoryService.deleteById(1L));

        verify(categoryRepository, never()).delete(any(ProductCategory.class));
    }

    private ProductCategoryRequestDto request(String name) {
        ProductCategoryRequestDto request = new ProductCategoryRequestDto();
        request.setName(name);
        return request;
    }

    private ProductCategory category(String name) {
        ProductCategory category = new ProductCategory();
        category.setName(name);
        return category;
    }
}
