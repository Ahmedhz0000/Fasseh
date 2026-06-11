package com.transcription.services;

import com.transcription.dto.request.LoginRequest;
import com.transcription.dto.request.RegisterRequest;
import com.transcription.models.User;
import com.transcription.repositories.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class AuthService {

    private final UserRepository userRepository;

    // Constructor only injects the UserRepository now
    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public User register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email address already registered");
        }

        // Saves password as plain-text for local development testing
        User user = User.builder()
                .email(request.getEmail())
                .password(request.getPassword())
                .displayName(request.getDisplayName())
                .build();

        User savedUser = userRepository.save(user);
        log.info("Registered new user: {}", savedUser.getEmail());
        return savedUser;
    }

    @Transactional(readOnly = true)
    public User login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));

        // Simple plain-text matching instead of passwordEncoder.matches()
        if (!request.getPassword().equals(user.getPassword())) {
            throw new IllegalArgumentException("Invalid email or password");
        }

        log.info("User logged in successfully: {}", user.getEmail());
        return user;
    }
}
