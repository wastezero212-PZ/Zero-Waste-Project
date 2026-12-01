package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.zerowaste.dto.product.ProductDto;
import com.example.zerowaste.dto.product.ProductRequestDto;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.mapper.ProductMapper;
import com.example.zerowaste.model.Product;
import com.example.zerowaste.model.ProductCategory;
import com.example.zerowaste.model.Role;
import com.example.zerowaste.model.User;
import com.example.zerowaste.repository.ProductCategoryRepository;
import com.example.zerowaste.repository.ProductRepository;
import com.example.zerowaste.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductCategoryRepository categoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProductMapper productMapper;

    @InjectMocks
    private ProductServiceImpl productService;

    @Test
    void saveSetsSellerAndCategories() {
        User seller = user("seller@test.pl", Role.RoleName.USER);
        Product product = new Product();
        ProductCategory category = category(3L);
        ProductRequestDto request = request(Set.of(3L));
        ProductDto dto = new ProductDto();

        when(userRepository.findByEmail("seller@test.pl"))
                .thenReturn(Optional.of(seller));
        when(productMapper.toEntity(request)).thenReturn(product);
        when(categoryRepository.findById(3L))
                .thenReturn(Optional.of(category));
        when(productRepository.save(product)).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(dto);

        ProductDto result = productService.save(request, "seller@test.pl");

        assertSame(dto, result);
        assertSame(seller, product.getSeller());
        assertEquals(Set.of(category), product.getCategories());
        verify(productRepository).save(product);
    }

    @Test
    void saveWithoutCategories() {
        User seller = user("seller@test.pl", Role.RoleName.USER);
        Product product = new Product();
        ProductRequestDto request = request(null);
        ProductDto dto = new ProductDto();

        when(userRepository.findByEmail("seller@test.pl"))
                .thenReturn(Optional.of(seller));
        when(productMapper.toEntity(request)).thenReturn(product);
        when(productRepository.save(product)).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(dto);

        ProductDto result = productService.save(request, "seller@test.pl");

        assertSame(dto, result);
        assertEquals(0, product.getCategories().size());
    }

    @Test
    void saveThrowsWhenSellerMissing() {
        ProductRequestDto request = request(Set.of());

        when(userRepository.findByEmail("missing@test.pl"))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> productService.save(request, "missing@test.pl"));

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void saveThrowsWhenCategoryMissing() {
        User seller = user("seller@test.pl", Role.RoleName.USER);
        Product product = new Product();
        ProductRequestDto request = request(Set.of(9L));

        when(userRepository.findByEmail("seller@test.pl"))
                .thenReturn(Optional.of(seller));
        when(productMapper.toEntity(request)).thenReturn(product);
        when(categoryRepository.findById(9L))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> productService.save(request, "seller@test.pl"));

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void findAllReturnsProducts() {
        PageRequest pageable = PageRequest.of(0, 10);
        Product product = new Product();
        ProductDto dto = new ProductDto();

        when(productRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(product)));
        when(productMapper.toDto(product)).thenReturn(dto);

        var result = productService.findAll(pageable);

        assertEquals(1, result.getTotalElements());
        assertSame(dto, result.getContent().get(0));
    }

    @Test
    void findByCategoryReturnsProducts() {
        PageRequest pageable = PageRequest.of(0, 10);
        Product product = new Product();
        ProductDto dto = new ProductDto();

        when(productRepository.findByCategories_Id(3L, pageable))
                .thenReturn(new PageImpl<>(List.of(product)));
        when(productMapper.toDto(product)).thenReturn(dto);

        var result = productService.findByCategoryId(3L, pageable);

        assertEquals(1, result.getTotalElements());
        assertSame(dto, result.getContent().get(0));
    }

    @Test
    void findBySellerReturnsProducts() {
        PageRequest pageable = PageRequest.of(0, 10);
        Product product = new Product();
        ProductDto dto = new ProductDto();

        when(productRepository.findBySeller_Id(2L, pageable))
                .thenReturn(new PageImpl<>(List.of(product)));
        when(productMapper.toDto(product)).thenReturn(dto);

        var result = productService.findBySellerId(2L, pageable);

        assertEquals(1, result.getTotalElements());
        assertSame(dto, result.getContent().get(0));
    }

    @Test
    void getByIdReturnsProduct() {
        Product product = new Product();
        ProductDto dto = new ProductDto();

        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));
        when(productMapper.toDto(product)).thenReturn(dto);

        ProductDto result = productService.getById(1L);

        assertSame(dto, result);
    }

    @Test
    void getByIdThrowsWhenMissing() {
        when(productRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> productService.getById(1L));
    }

    @Test
    void updateOwnProduct() {
        User seller = user("seller@test.pl", Role.RoleName.USER);
        Product product = product(seller);
        ProductCategory category = category(3L);
        ProductRequestDto request = request(Set.of(3L));
        ProductDto dto = new ProductDto();

        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));
        when(userRepository.findByEmail("seller@test.pl"))
                .thenReturn(Optional.of(seller));
        when(categoryRepository.findById(3L))
                .thenReturn(Optional.of(category));
        when(productRepository.save(product)).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(dto);

        ProductDto result = productService.updateById(
                1L, request, "seller@test.pl");

        assertSame(dto, result);
        assertEquals(Set.of(category), product.getCategories());
        verify(productMapper).updateFromDto(request, product);
        verify(productRepository).save(product);
    }

    @Test
    void updateOtherUsersProductThrows() {
        User seller = user("seller@test.pl", Role.RoleName.USER);
        User other = user("other@test.pl", Role.RoleName.USER);
        Product product = product(seller);
        ProductRequestDto request = request(Set.of());

        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));
        when(userRepository.findByEmail("other@test.pl"))
                .thenReturn(Optional.of(other));

        assertThrows(AccessDeniedException.class,
                () -> productService.updateById(
                        1L, request, "other@test.pl"));

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void adminCanUpdateOtherUsersProduct() {
        User seller = user("seller@test.pl", Role.RoleName.USER);
        User admin = user("admin@test.pl", Role.RoleName.ADMIN);
        Product product = product(seller);
        ProductRequestDto request = request(Set.of());
        ProductDto dto = new ProductDto();

        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));
        when(userRepository.findByEmail("admin@test.pl"))
                .thenReturn(Optional.of(admin));
        when(productRepository.save(product)).thenReturn(product);
        when(productMapper.toDto(product)).thenReturn(dto);

        ProductDto result = productService.updateById(
                1L, request, "admin@test.pl");

        assertSame(dto, result);
        verify(productRepository).save(product);
    }

    @Test
    void deleteOwnProduct() {
        User seller = user("seller@test.pl", Role.RoleName.USER);
        Product product = product(seller);

        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));
        when(userRepository.findByEmail("seller@test.pl"))
                .thenReturn(Optional.of(seller));

        productService.deleteById(1L, "seller@test.pl");

        verify(productRepository).delete(product);
    }

    @Test
    void deleteOtherUsersProductThrows() {
        User seller = user("seller@test.pl", Role.RoleName.USER);
        User other = user("other@test.pl", Role.RoleName.USER);
        Product product = product(seller);

        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));
        when(userRepository.findByEmail("other@test.pl"))
                .thenReturn(Optional.of(other));

        assertThrows(AccessDeniedException.class,
                () -> productService.deleteById(1L, "other@test.pl"));

        verify(productRepository, never()).delete(any(Product.class));
    }

    @Test
    void adminCanDeleteOtherUsersProduct() {
        User seller = user("seller@test.pl", Role.RoleName.USER);
        User admin = user("admin@test.pl", Role.RoleName.ADMIN);
        Product product = product(seller);

        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));
        when(userRepository.findByEmail("admin@test.pl"))
                .thenReturn(Optional.of(admin));

        productService.deleteById(1L, "admin@test.pl");

        verify(productRepository).delete(product);
    }

    @Test
    void deleteThrowsWhenProductMissing() {
        when(productRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> productService.deleteById(1L, "seller@test.pl"));

        verify(productRepository, never()).delete(any(Product.class));
    }

    private User user(String email, Role.RoleName roleName) {
        User user = new User();
        user.setEmail(email);

        Role role = new Role();
        role.setName(roleName);
        user.setRoles(Set.of(role));

        return user;
    }

    private Product product(User seller) {
        Product product = new Product();
        product.setSeller(seller);
        return product;
    }

    private ProductCategory category(Long id) {
        ProductCategory category = new ProductCategory();
        category.setId(id);
        return category;
    }

    private ProductRequestDto request(Set<Long> categoryIds) {
        ProductRequestDto request = new ProductRequestDto();
        request.setCategoryIds(categoryIds);
        return request;
    }
}
