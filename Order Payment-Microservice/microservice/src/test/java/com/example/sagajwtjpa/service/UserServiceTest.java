package com.example.sagajwtjpa.service;

import com.example.sagajwtjpa.entity.User;
import com.example.sagajwtjpa.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    
    @Mock
    private UserRepository userRepository;
    
    @Mock
    private PasswordEncoder passwordEncoder;
    
    @InjectMocks
    private UserService userService;
    
    private User testUser;
    
    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setUsername("testuser");
        testUser.setPassword("encodedPassword");
        testUser.setEmail("test@example.com");
    }
    
    @Test
    void testRegisterUser_Success() {
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("encodedPassword");
        when(userRepository.save(any(User.class))).thenReturn(testUser);
        
        User result = userService.registerUser("testuser", "password", "test@example.com");
        
        assertNotNull(result);
        assertEquals("testuser", result.getUsername());
        verify(userRepository, times(1)).save(any(User.class));
    }
    
    @Test
    void testRegisterUser_UsernameExists() {
        when(userRepository.existsByUsername(anyString())).thenReturn(true);
        
        assertThrows(RuntimeException.class, () -> {
            userService.registerUser("testuser", "password", "test@example.com");
        });
        
        verify(userRepository, never()).save(any(User.class));
    }
    
    @Test
    void testRegisterUser_EmailExists() {
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(userRepository.existsByEmail(anyString())).thenReturn(true);
        
        assertThrows(RuntimeException.class, () -> {
            userService.registerUser("testuser", "password", "test@example.com");
        });
        
        verify(userRepository, never()).save(any(User.class));
    }
    
    @Test
    void testFindByUsername_Success() {
        when(userRepository.findByUsername(anyString())).thenReturn(Optional.of(testUser));
        
        User result = userService.findByUsername("testuser");
        
        assertNotNull(result);
        assertEquals("testuser", result.getUsername());
    }
    
    @Test
    void testFindByUsername_NotFound() {
        when(userRepository.findByUsername(anyString())).thenReturn(Optional.empty());
        
        assertThrows(RuntimeException.class, () -> {
            userService.findByUsername("nonexistent");
        });
    }
}
