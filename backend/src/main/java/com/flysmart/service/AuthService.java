package com.flysmart.service;

import com.flysmart.dto.auth.AuthResponse;
import com.flysmart.dto.auth.LoginRequest;
import com.flysmart.dto.auth.RegisterRequest;
import com.flysmart.dto.auth.UserResponse;

/**
 * Business operations for user registration, authentication, and current profile retrieval.
 */
public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);

    UserResponse getCurrentUser(String email);
}
