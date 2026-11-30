package com.example.zerowaste.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.zerowaste.dto.user.UserRegistrationRequestDto;
import com.example.zerowaste.dto.user.UserResponseDto;
import com.example.zerowaste.exception.EntityNotFoundException;
import com.example.zerowaste.exception.RegistrationException;
import com.example.zerowaste.mapper.UserMapper;
import com.example.zerowaste.model.Role;
import com.example.zerowaste.model.ShoppingCart;
import com.example.zerowaste.model.User;
import com.example.zerowaste.repository.RoleRepository;
import com.example.zerowaste.repository.ShoppingCartRepository;
import com.example.zerowaste.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private RoleRepository roleRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private ShoppingCartRepository cartRepository;

    @InjectMocks
    private UserServiceImpl userService;

    private UserRegistrationRequestDto requestDto;
    private User user;
    private UserResponseDto responseDto;
    private Role userRole;

    @BeforeEach
    void setUp() {
        requestDto = new UserRegistrationRequestDto();
        requestDto.setEmail("Test@Example.com");
        requestDto.setPassword("plainPassword");
        requestDto.setRepeatPassword("plainPassword");
        requestDto.setFirstName("Jane");
        requestDto.setLastName("Doe");

        user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");

        responseDto = new UserResponseDto();
        responseDto.setId(1L);
        responseDto.setEmail("test@example.com");

        userRole = new Role();
        userRole.setName(Role.RoleName.USER);
    }

    @Test
    void save_validNewUser_createsRoleCartAndReturnsDto() {
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("plainPassword")).thenReturn("encodedPassword");
        when(userMapper.toEntity(requestDto)).thenReturn(user);
        when(roleRepository.findByName(Role.RoleName.USER))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(userRole));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toDto(user)).thenReturn(responseDto);

        UserResponseDto result = userService.save(requestDto);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("test@example.com", requestDto.getEmail());
        assertEquals("encodedPassword", requestDto.getPassword());
        assertEquals(Set.of(userRole), user.getRoles());
        verify(roleRepository).save(any(Role.class));
        verify(cartRepository).save(any(ShoppingCart.class));
    }

    @Test
    void save_duplicateEmail_throwsRegistrationException() {
        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));

        assertThrows(RegistrationException.class, () -> userService.save(requestDto));

        verify(userRepository, never()).save(any());
        verify(cartRepository, never()).save(any());
    }

    @Test
    void getById_existingId_returnsDto() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userMapper.toDto(user)).thenReturn(responseDto);

        UserResponseDto result = userService.getById(1L);

        assertEquals(1L, result.getId());
    }

    @Test
    void getById_missingId_throwsEntityNotFoundException() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> userService.getById(99L));
    }

    @Test
    void findAll_returnsMappedPage() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<User> page = new PageImpl<>(List.of(user), pageable, 1);
        when(userRepository.findAll(pageable)).thenReturn(page);
        when(userMapper.toDto(user)).thenReturn(responseDto);

        Page<UserResponseDto> result = userService.findAll(pageable);

        assertEquals(1, result.getTotalElements());
        assertEquals("test@example.com", result.getContent().get(0).getEmail());
    }

    @Test
    void updateById_validUpdate_savesAndReturnsDto() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toDto(user)).thenReturn(responseDto);

        UserResponseDto result = userService.updateById(1L, requestDto);

        assertNotNull(result);
        verify(userMapper).updateUserFromDto(requestDto, user);
        verify(userRepository).save(user);
    }

    @Test
    void deleteById_existingId_deletesUser() {
        when(userRepository.existsById(1L)).thenReturn(true);

        userService.deleteById(1L);

        verify(userRepository).deleteById(1L);
    }

    @Test
    void deleteById_missingId_throwsEntityNotFoundException() {
        when(userRepository.existsById(99L)).thenReturn(false);

        assertThrows(EntityNotFoundException.class, () -> userService.deleteById(99L));
        verify(userRepository, never()).deleteById(any());
    }

    @Test
    void createAdmin_newAdmin_createsUserAndAdminRolesAndCart() {
        Role adminRole = new Role();
        adminRole.setName(Role.RoleName.ADMIN);

        when(userRepository.findByEmail("admin@admin.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("adminPassword")).thenReturn("encodedAdmin");
        when(userMapper.toEntity(any(UserRegistrationRequestDto.class))).thenReturn(user);
        when(roleRepository.findByName(Role.RoleName.USER)).thenReturn(Optional.of(userRole));
        when(roleRepository.findByName(Role.RoleName.ADMIN)).thenReturn(Optional.of(adminRole));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toDto(user)).thenReturn(responseDto);

        UserResponseDto result = userService.createAdmin();

        assertNotNull(result);
        assertEquals(Set.of(userRole, adminRole), user.getRoles());
        verify(cartRepository).save(any(ShoppingCart.class));
    }
}
