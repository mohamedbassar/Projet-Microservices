package com.ordersystem.user.service.impl;

import com.ordersystem.user.dto.request.LoginRequest;
import com.ordersystem.user.dto.request.RegisterRequest;
import com.ordersystem.user.entity.User;
import com.ordersystem.user.exception.EmailAlreadyRegisteredException;
import com.ordersystem.user.exception.InvalidCredentialsException;
import com.ordersystem.user.exception.InvalidPasswordException;
import com.ordersystem.user.mapper.UserMapper;
import com.ordersystem.user.repository.UserRepository;
import com.ordersystem.user.security.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTests {
    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    void registerNormalizesEmailAndStoresOnlyEncodedPassword() {
        RegisterRequest request = new RegisterRequest(" Jane ", "Doe", "Jane@Example.com", "A-strong-password");
        when(userRepository.existsByEmail("jane@example.com")).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("$2a$12$encoded-value");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(userCaptor.capture());
        assertEquals("Jane", userCaptor.getValue().getFirstName());
        assertEquals("jane@example.com", userCaptor.getValue().getEmail());
        assertEquals("$2a$12$encoded-value", userCaptor.getValue().getPassword());
    }

    @Test
    void registerRejectsAnEmailThatAlreadyExists() {
        when(userRepository.existsByEmail("jane@example.com")).thenReturn(true);

        assertThrows(EmailAlreadyRegisteredException.class, () -> authService.register(
                new RegisterRequest("Jane", "Doe", "jane@example.com", "A-strong-password")
        ));

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void registerRejectsPasswordsThatExceedBcryptByteLimit() {
        String password = "é".repeat(37);

        assertThrows(InvalidPasswordException.class, () -> authService.register(
                new RegisterRequest("Jane", "Doe", "jane@example.com", password)
        ));

        verify(passwordEncoder, never()).encode(any(String.class));
    }

    @Test
    void loginUsesNormalizedEmailAndReturnsBearerToken() {
        User user = new User("Jane", "Doe", "jane@example.com", "$2a$12$encoded-value");
        when(userRepository.findByEmail("jane@example.com")).thenReturn(java.util.Optional.of(user));
        when(passwordEncoder.matches("A-strong-password", user.getPassword())).thenReturn(true);
        when(jwtTokenService.generateToken(user)).thenReturn("signed.jwt.token");

        var response = authService.login(new LoginRequest("Jane@Example.com", "A-strong-password"));

        assertEquals("signed.jwt.token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        verify(userMapper).toResponse(user);
    }

    @Test
    void loginUsesTheSameErrorForUnknownEmailAndWrongPassword() {
        when(userRepository.findByEmail("jane@example.com")).thenReturn(java.util.Optional.empty());

        assertThrows(InvalidCredentialsException.class, () -> authService.login(
                new LoginRequest("jane@example.com", "wrong-password")
        ));
    }
}
