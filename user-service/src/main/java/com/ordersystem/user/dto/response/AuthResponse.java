package com.ordersystem.user.dto.response;

public record AuthResponse(String accessToken, String tokenType, UserResponse user) {
}
