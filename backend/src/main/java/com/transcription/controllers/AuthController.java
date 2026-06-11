package com.transcription.controllers;

import com.transcription.dto.request.LoginRequest;
import com.transcription.dto.request.RegisterRequest;
import com.transcription.models.User;
import com.transcription.services.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    // Only inject the clean AuthService now
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<User> register(@Valid @RequestBody RegisterRequest request) {
        User registeredUser = authService.register(request);
        return ResponseEntity.ok(registeredUser);
    }

    @PostMapping("/login")
    public ResponseEntity<User> login(@Valid @RequestBody LoginRequest request) {
        User authenticatedUser = authService.login(request);
        // Directly returns the User object instead of generating a JWT token string
        return ResponseEntity.ok(authenticatedUser);
    }
}
