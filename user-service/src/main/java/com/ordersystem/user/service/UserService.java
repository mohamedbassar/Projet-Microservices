package com.ordersystem.user.service;

import com.ordersystem.user.dto.response.UserResponse;

public interface UserService {
    UserResponse getUserById(Long id);
}
