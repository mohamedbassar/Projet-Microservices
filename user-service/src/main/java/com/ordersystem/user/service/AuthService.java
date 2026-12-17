package com.ordersystem.user.service;

import com.ordersystem.user.dto.request.LoginRequest;
import com.ordersystem.user.dto.request.RegisterRequest;
import com.ordersystem.user.dto.response.AuthResponse;
import com.ordersystem.user.dto.response.UserResponse;

public interface AuthService {
    UserResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);
}
